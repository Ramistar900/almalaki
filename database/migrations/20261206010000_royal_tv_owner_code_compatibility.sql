-- Bridge ROYAL TV authentication to the permanent store code and device registry
-- already managed by the Almalaki owner app. This migration must run after
-- 20261205045423_restaurant_tv_license.sql and
-- 20261205051137_owner_managed_royaltv_devices.sql.

-- Redeem the permanent ROYAL-STORE code already issued by the Almalaki owner app.
-- Keep the legacy owner-managed device registry and the authenticated TV registry
-- in one database transaction so owner-side revocation controls the same TV.
create or replace function public.redeem_royal_tv_store_code(
    p_code_hash text,
    p_device_id uuid,
    p_channel_device_id text,
    p_device_name text,
    p_auth_user_id uuid
)
returns table (
    registered_device_id uuid,
    registered_restaurant_id uuid
)
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_license public.restaurant_license_codes%rowtype;
    v_owner_user_id uuid;
    v_name text := pg_catalog.btrim(coalesce(p_device_name, ''));
    v_channel_id text := pg_catalog.upper(pg_catalog.btrim(coalesce(p_channel_device_id, '')));
    v_changed integer;
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception using errcode = '42501',
            message = 'Service role required';
    end if;

    if p_code_hash is null
       or p_code_hash !~ '^[0-9a-f]{64}$'
       or p_device_id is null
       or p_auth_user_id is null
       or v_channel_id !~ '^ROYAL-TV-[A-F0-9]{12}$'
       or char_length(v_name) not between 1 and 80 then
        raise exception using errcode = '22023',
            message = 'Invalid device activation request';
    end if;

    select c.*
      into v_license
      from public.restaurant_license_codes c
     where c.code_hash = p_code_hash
       and c.status = 'active'
     for update;

    if not found then
        raise exception using errcode = '28000',
            message = 'Invalid or revoked store code';
    end if;

    select m.user_id
      into v_owner_user_id
      from public.restaurant_members m
      join public.restaurants r on r.id = m.restaurant_id
     where m.restaurant_id = v_license.restaurant_id
       and m.role = 'owner'
       and m.is_active
       and r.status = 'active'
     order by m.user_id
     limit 1;

    if v_owner_user_id is null then
        raise exception using errcode = '28000',
            message = 'Restaurant owner is unavailable';
    end if;

    -- Existing owner-license RPC enforces the one-TV-per-store limit and
    -- preserves its revoked-device tombstone behavior.
    perform public.register_restaurant_license_device(
        null,
        v_license.restaurant_id,
        'royaltv',
        p_device_id::text,
        v_name,
        p_code_hash
    );

    insert into public.royal_tv_devices (
        device_id,
        auth_user_id,
        channel_device_id,
        restaurant_id,
        device_name,
        registered_by,
        activation_code_id
    )
    values (
        p_device_id,
        p_auth_user_id,
        v_channel_id,
        v_license.restaurant_id,
        v_name,
        v_owner_user_id,
        null
    );

    return query select p_device_id, v_license.restaurant_id;
end;
$$;

revoke all on function public.redeem_royal_tv_store_code(text, uuid, text, text, uuid)
    from public, anon, authenticated;
grant execute on function public.redeem_royal_tv_store_code(text, uuid, text, text, uuid)
    to service_role;


-- The owner app's device-management screen revokes rows in the legacy
-- restaurant_license_devices registry. Honor that state on every fresh Realtime
-- channel join, while retaining compatibility for pre-bridge TV registrations.
create or replace function private.royal_tv_can_receive_topic()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
          from public.royal_tv_devices d
          join public.restaurants r on r.id = d.restaurant_id
         where d.auth_user_id = (select auth.uid())
           and d.channel_device_id =
               pg_catalog.substr((select realtime.topic()), 10)
           and (select realtime.topic()) like 'royal-tv-ROYAL-TV-%'
           and d.revoked_at is null
           and r.status = 'active'
           and (
               not exists (
                   select 1 from public.restaurant_license_devices ld
                    where ld.restaurant_id = d.restaurant_id
                      and ld.app_id = 'royaltv'
                      and ld.device_id = d.device_id::text
               )
               or exists (
                   select 1 from public.restaurant_license_devices ld
                    where ld.restaurant_id = d.restaurant_id
                      and ld.app_id = 'royaltv'
                      and ld.device_id = d.device_id::text
                      and ld.status = 'active'
               )
           )
    );
$$;

create or replace function private.royal_tv_owner_can_send_topic()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
          from public.royal_tv_devices d
          join public.restaurants r on r.id = d.restaurant_id
         where d.channel_device_id =
               pg_catalog.substr((select realtime.topic()), 10)
           and (select realtime.topic()) like 'royal-tv-ROYAL-TV-%'
           and d.revoked_at is null
           and r.status = 'active'
           and (
               not exists (
                   select 1 from public.restaurant_license_devices ld
                    where ld.restaurant_id = d.restaurant_id
                      and ld.app_id = 'royaltv'
                      and ld.device_id = d.device_id::text
               )
               or exists (
                   select 1 from public.restaurant_license_devices ld
                    where ld.restaurant_id = d.restaurant_id
                      and ld.app_id = 'royaltv'
                      and ld.device_id = d.device_id::text
                      and ld.status = 'active'
               )
           )
           and private.is_restaurant_owner(d.restaurant_id)
    );
$$;
