-- Strict single-device owner licensing with an explicit, code-verified transfer.
-- Owner access is bound to the active Supabase session so the old device loses RLS access immediately.
-- Applied only through the repository migration workflow; this file does not alter production by itself.

alter table public.restaurant_license_devices
    add column if not exists session_id uuid;

create or replace function private.is_restaurant_member(p_restaurant_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select exists (
        select 1
          from public.restaurant_members rm
         where rm.restaurant_id = p_restaurant_id
           and rm.user_id = (select auth.uid())
           and rm.is_active = true
           and (
               rm.role <> 'owner'
               or exists (
                   select 1
                     from public.restaurant_license_devices d
                    where d.restaurant_id = rm.restaurant_id
                      and d.app_id = 'almalaki'
                      and d.status = 'active'
                      and d.session_id::text = (select auth.jwt() ->> 'session_id')
               )
           )
    );
$function$;

create or replace function private.is_restaurant_owner(p_restaurant_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select exists (
        select 1
          from public.restaurant_members rm
          join public.restaurant_license_devices d
            on d.restaurant_id = rm.restaurant_id
           and d.app_id = 'almalaki'
           and d.status = 'active'
           and d.session_id::text = (select auth.jwt() ->> 'session_id')
         where rm.restaurant_id = p_restaurant_id
           and rm.user_id = (select auth.uid())
           and rm.role = 'owner'
           and rm.is_active = true
    );
$function$;

-- Existing installations may already have two active rows from the former two-device rule.
-- Keep the most recently active installation and revoke the rest before enforcing the invariant.
with ranked_active_devices as (
    select d.id,
           row_number() over (
               partition by d.restaurant_id, d.app_id
               order by d.last_seen_at desc, d.first_seen_at desc, d.id desc
           ) as device_rank
      from public.restaurant_license_devices d
     where d.app_id = 'almalaki'
       and d.status = 'active'
)
update public.restaurant_license_devices d
   set status = 'revoked',
       revoked_at = coalesce(d.revoked_at, now()),
       last_seen_at = now()
  from ranked_active_devices ranked
 where d.id = ranked.id
   and ranked.device_rank > 1;

drop policy if exists "Users can read their own active membership" on public.restaurant_members;
create policy "Users can read their own active membership"
on public.restaurant_members
for select
to authenticated
using (
    (
        user_id = (select auth.uid())
        and is_active = true
        and (role <> 'owner' or private.is_restaurant_owner(restaurant_id))
    )
    or private.is_restaurant_owner(restaurant_id)
);

create unique index if not exists restaurant_license_devices_one_active_almalaki_idx
    on public.restaurant_license_devices (restaurant_id, app_id)
    where app_id = 'almalaki' and status = 'active';

create or replace function public.register_restaurant_license_device(
    p_user_id uuid, p_restaurant_id uuid, p_app_id text,
    p_device_id text, p_device_label text, p_code_hash text default null
)
returns table (registered_restaurant_id uuid, registered_restaurant_name text,
               registered_device_count integer, registered_device_limit integer)
language plpgsql security definer set search_path = ''
as $function$
declare
    v_limit integer;
    v_count integer;
    v_name text;
    v_existing_status text;
begin
    if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
        raise exception 'Service role required';
    end if;
    if p_app_id not in ('almalaki', 'royaltv') then raise exception 'Unsupported application'; end if;
    if p_restaurant_id is null or p_device_id is null
       or char_length(p_device_id) not between 8 and 120 then
        raise exception 'Invalid device registration';
    end if;

    if p_app_id = 'almalaki' then
        if p_user_id is null or p_code_hash is not null or not exists (
            select 1 from public.restaurant_members m
            where m.restaurant_id = p_restaurant_id and m.user_id = p_user_id
              and m.role = 'owner' and m.is_active = true
        ) then raise exception 'Active restaurant owner membership required'; end if;
        v_limit := 1;
    else
        if p_user_id is not null or p_code_hash is null or not exists (
            select 1 from public.restaurant_license_codes c
            where c.restaurant_id = p_restaurant_id
              and c.code_hash = p_code_hash and c.status = 'active'
        ) then raise exception 'Invalid or revoked store code'; end if;
        v_limit := 1;
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended(p_restaurant_id::text || ':' || p_app_id, 0)
    );

    select r.name into v_name from public.restaurants r
    where r.id = p_restaurant_id and r.status = 'active';
    if v_name is null then raise exception 'Restaurant is unavailable'; end if;

    select d.status into v_existing_status
    from public.restaurant_license_devices d
    where d.restaurant_id = p_restaurant_id
      and d.app_id = p_app_id and d.device_id = p_device_id
    for update;

    if v_existing_status = 'revoked' then
        raise exception 'Device registration was revoked; use the mandatory owner transfer flow';
    elsif v_existing_status = 'active' then
        update public.restaurant_license_devices
        set device_label = left(coalesce(nullif(btrim(p_device_label), ''), 'Android device'), 80),
            last_seen_at = now()
        where restaurant_id = p_restaurant_id and app_id = p_app_id and device_id = p_device_id;
    else
        select count(*)::integer into v_count
        from public.restaurant_license_devices d
        where d.restaurant_id = p_restaurant_id
          and d.app_id = p_app_id and d.status = 'active';
        if v_count >= v_limit then
            raise exception 'Device limit reached: mandatory transfer from the old device is required';
        end if;
        insert into public.restaurant_license_devices
            (restaurant_id, app_id, device_id, device_label, status)
        values (p_restaurant_id, p_app_id, p_device_id,
                left(coalesce(nullif(btrim(p_device_label), ''), 'Android device'), 80), 'active');
    end if;

    select count(*)::integer into v_count
    from public.restaurant_license_devices d
    where d.restaurant_id = p_restaurant_id
      and d.app_id = p_app_id and d.status = 'active';
    return query select p_restaurant_id, v_name, v_count, v_limit;
end;
$function$;

create or replace function public.register_almalaki_owner_session(
    p_user_id uuid,
    p_restaurant_id uuid,
    p_device_id text,
    p_device_label text,
    p_session_id uuid
)
returns table (registered_restaurant_id uuid, registered_restaurant_name text,
               registered_device_count integer, registered_device_limit integer)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_name text;
    v_status text;
    v_count integer;
    v_label text := left(coalesce(nullif(btrim(p_device_label), ''), 'Android device'), 80);
begin
    if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
        raise exception 'Service role required';
    end if;
    if p_user_id is null or p_restaurant_id is null or p_session_id is null
       or p_device_id is null or char_length(p_device_id) not between 8 and 120 then
        raise exception 'Invalid owner session registration';
    end if;
    if not exists (
        select 1 from public.restaurant_members m
         where m.restaurant_id = p_restaurant_id
           and m.user_id = p_user_id
           and m.role = 'owner'
           and m.is_active = true
    ) then
        raise exception 'Active restaurant owner membership required';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended(p_restaurant_id::text || ':almalaki', 0)
    );

    select r.name into v_name
      from public.restaurants r
     where r.id = p_restaurant_id and r.status = 'active';
    if v_name is null then raise exception 'Restaurant is unavailable'; end if;

    select d.status into v_status
      from public.restaurant_license_devices d
     where d.restaurant_id = p_restaurant_id
       and d.app_id = 'almalaki'
       and d.device_id = p_device_id
     for update;

    if v_status = 'revoked' then
        raise exception 'Device registration was revoked; use the mandatory owner transfer flow';
    elsif v_status = 'active' then
        update public.restaurant_license_devices
           set device_label = v_label,
               session_id = p_session_id,
               last_seen_at = now()
         where restaurant_id = p_restaurant_id
           and app_id = 'almalaki'
           and device_id = p_device_id;
    else
        select count(*)::integer into v_count
          from public.restaurant_license_devices d
         where d.restaurant_id = p_restaurant_id
           and d.app_id = 'almalaki'
           and d.status = 'active';
        if v_count >= 1 then
            raise exception 'Device limit reached: mandatory transfer from the old device is required';
        end if;
        insert into public.restaurant_license_devices
            (restaurant_id, app_id, device_id, device_label, status, session_id)
        values (p_restaurant_id, 'almalaki', p_device_id, v_label, 'active', p_session_id);
    end if;

    select count(*)::integer into v_count
      from public.restaurant_license_devices d
     where d.restaurant_id = p_restaurant_id
       and d.app_id = 'almalaki'
       and d.status = 'active';
    return query select p_restaurant_id, v_name, v_count, 1;
end;
$function$;

revoke all on function public.register_almalaki_owner_session(uuid, uuid, text, text, uuid)
    from public, anon, authenticated;
grant execute on function public.register_almalaki_owner_session(uuid, uuid, text, text, uuid)
    to service_role;

-- Called only by the owner-license Edge Function after it verifies:
-- 1) the authenticated email/password session, and
-- 2) the original developer-issued owner code belongs to this exact user.
-- All old active Almalaki installations are revoked and the new installation
-- is registered in the same transaction. A failed insert rolls back revocation.
create or replace function public.transfer_owner_almalaki_device(
    p_user_id uuid,
    p_new_device_id text,
    p_device_label text,
    p_session_id uuid
)
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_restaurant_ids uuid[];
    v_restaurant_id uuid;
    v_revoked_count integer;
    v_device_label text := left(coalesce(nullif(btrim(p_device_label), ''), 'Android app'), 80);
begin
    if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
        raise exception 'Service role required';
    end if;
    if p_user_id is null
       or p_new_device_id is null
       or char_length(p_new_device_id) not between 8 and 120
       or p_session_id is null then
        raise exception 'Invalid owner device transfer';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended(p_user_id::text || ':almalaki-owner-transfer', 0)
    );

    select array_agg(m.restaurant_id order by m.restaurant_id)
      into v_restaurant_ids
      from public.restaurant_members m
      join public.restaurants r on r.id = m.restaurant_id
     where m.user_id = p_user_id
       and m.role = 'owner'
       and m.is_active = true
       and r.status = 'active';

    if coalesce(array_length(v_restaurant_ids, 1), 0) = 0 then
        raise exception 'No active owner membership is linked to this account';
    end if;

    -- Use the same per-restaurant locks as register_restaurant_license_device
    -- so a normal login cannot race this transfer and create a second active row.
    foreach v_restaurant_id in array v_restaurant_ids loop
        perform pg_catalog.pg_advisory_xact_lock(
            pg_catalog.hashtextextended(v_restaurant_id::text || ':almalaki', 0)
        );
    end loop;

    if exists (
        select 1
          from public.restaurant_license_devices d
         where d.restaurant_id = any(v_restaurant_ids)
           and d.app_id = 'almalaki'
           and d.device_id = p_new_device_id
    ) then
        raise exception 'This installation was previously registered; use a fresh installation identity';
    end if;

    update public.restaurant_license_devices d
       set status = 'revoked',
           revoked_at = now(),
           last_seen_at = now()
     where d.restaurant_id = any(v_restaurant_ids)
       and d.app_id = 'almalaki'
       and d.status = 'active';

    get diagnostics v_revoked_count = row_count;
    if v_revoked_count = 0 then
        raise exception 'No active old owner device was found to disable';
    end if;

    insert into public.restaurant_license_devices
        (restaurant_id, app_id, device_id, device_label, status, session_id)
    select unnest(v_restaurant_ids), 'almalaki', p_new_device_id, v_device_label, 'active', p_session_id;

    return v_revoked_count;
end;
$function$;

revoke all on function public.transfer_owner_almalaki_device(uuid, text, text, uuid)
    from public, anon, authenticated;
grant execute on function public.transfer_owner_almalaki_device(uuid, text, text, uuid)
    to service_role;
