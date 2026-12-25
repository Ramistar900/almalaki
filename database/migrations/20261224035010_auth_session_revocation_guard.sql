-- Enforce that authenticated JWTs still belong to a live Supabase Auth session.
-- This closes the gap where a revoked/deleted account's signed access token remains
-- cryptographically valid until exp. Public anonymous store browsing is unchanged.

create or replace function private.has_valid_auth_session()
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select
        (select auth.uid()) is not null
        and nullif((select auth.jwt() ->> 'session_id'), '') is not null
        and exists (
            select 1
              from auth.sessions s
             where s.id::text = (select auth.jwt() ->> 'session_id')
               and s.user_id = (select auth.uid())
               and (s.not_after is null or s.not_after > now())
        );
$function$;

revoke all on function private.has_valid_auth_session() from public, anon;
grant execute on function private.has_valid_auth_session() to authenticated;

-- Preserve the existing one-active-owner-device rule and add the Auth session
-- revocation check as a separate prerequisite.
create or replace function private.is_restaurant_member(p_restaurant_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select private.has_valid_auth_session()
       and exists (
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
    select private.has_valid_auth_session()
       and exists (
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

-- Restrictive policies are ANDed with each table's existing tenant/ownership
-- policies. They do not replace the current policies or broaden row access.
-- The anon role is deliberately not included, preserving public store browsing.
do $policies$
declare
    v_table text;
begin
    foreach v_table in array array[
        'app_remote_settings',
        'customer_profiles',
        'customer_restaurants',
        'customer_sections',
        'order_items',
        'orders',
        'orders_archive',
        'products',
        'restaurant_interface_settings',
        'restaurant_join_codes',
        'restaurant_members',
        'restaurant_reservations',
        'restaurants',
        'sales_history',
        'sales_record_items',
        'sales_records',
        'user_devices'
    ] loop
        execute format(
            'drop policy if exists %I on public.%I',
            'Require active Auth session',
            v_table
        );
        execute format(
            'create policy %I on public.%I as restrictive for all to authenticated using ((select private.has_valid_auth_session())) with check ((select private.has_valid_auth_session()))',
            'Require active Auth session',
            v_table
        );
    end loop;
end;
$policies$;

-- SECURITY DEFINER RPCs bypass table RLS, so customer account RPCs must perform
-- the same session check explicitly before reading or mutating account data.
create or replace function public.get_customer_restaurants()
returns table(restaurant_id uuid, restaurant_name text, join_code text)
language sql
stable
security definer
set search_path = ''
as $function$
    select r.id, r.name, c.join_code
      from public.customer_restaurants cr
      join public.restaurants r on r.id = cr.restaurant_id
      join public.restaurant_join_codes c on c.restaurant_id = r.id
     where cr.user_id = (select auth.uid())
       and r.status = 'active'
       and private.has_valid_auth_session()
     order by cr.linked_at asc;
$function$;

create or replace function public.link_customer_restaurant(p_code text)
returns table(restaurant_id uuid, restaurant_name text, join_code text)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := (select auth.uid());
    v_restaurant_id uuid;
    v_restaurant_name text;
    v_join_code text;
begin
    if v_user_id is null or not private.has_valid_auth_session() then
        raise exception using errcode = '28000', message = 'Authentication session is missing or revoked';
    end if;

    select r.id, r.name, c.join_code
      into v_restaurant_id, v_restaurant_name, v_join_code
      from public.restaurants r
      join public.restaurant_join_codes c on c.restaurant_id = r.id
     where c.join_code = pg_catalog.upper(pg_catalog.btrim(coalesce(p_code, '')))
       and r.status = 'active'
     limit 1;

    if v_restaurant_id is null then
        raise exception using errcode = '22023', message = 'Invalid or inactive restaurant code';
    end if;

    insert into public.customer_restaurants as customer_link (user_id, restaurant_id)
    values (v_user_id, v_restaurant_id)
    on conflict on constraint customer_restaurants_pkey do nothing;

    return query select v_restaurant_id, v_restaurant_name, v_join_code;
end;
$function$;

create or replace function public.create_restaurant_reservation(
    p_restaurant_id uuid,
    p_customer_name text,
    p_customer_phone text,
    p_reservation_at timestamptz,
    p_party_size integer,
    p_customer_note text default ''
)
returns table(reservation_id bigint, reservation_status text)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_reservation_id bigint;
begin
    if v_user_id is null or not private.has_valid_auth_session() then
        raise exception using errcode = '28000', message = 'يجب تسجيل الدخول بجلسة صالحة قبل إرسال طلب الحجز.';
    end if;
    if p_restaurant_id is null or not exists (
        select 1
          from public.restaurants r
          join public.customer_restaurants cr on cr.restaurant_id = r.id
         where r.id = p_restaurant_id
           and r.status = 'active'
           and cr.user_id = v_user_id
    ) then
        raise exception 'هذا المطعم غير مرتبط بحسابك أو غير نشط.';
    end if;
    if p_reservation_at is null or p_reservation_at <= now() then
        raise exception 'اختر موعداً مستقبلياً للحجز.';
    end if;
    if p_party_size is null or p_party_size not between 1 and 20 then
        raise exception 'عدد الأشخاص يجب أن يكون بين 1 و20.';
    end if;
    if char_length(btrim(coalesce(p_customer_name, ''))) not between 2 and 100 then
        raise exception 'أدخل اسماً صحيحاً.';
    end if;
    if char_length(btrim(coalesce(p_customer_phone, ''))) not between 5 and 30 then
        raise exception 'أدخل رقم هاتف صحيحاً.';
    end if;
    if char_length(coalesce(p_customer_note, '')) > 500 then
        raise exception 'الملاحظة طويلة جداً.';
    end if;

    insert into public.restaurant_reservations (
        restaurant_id, customer_user_id, customer_name, customer_phone,
        reservation_at, party_size, customer_note
    ) values (
        p_restaurant_id, v_user_id, btrim(p_customer_name), btrim(p_customer_phone),
        p_reservation_at, p_party_size, btrim(coalesce(p_customer_note, ''))
    )
    returning id into v_reservation_id;

    return query select v_reservation_id, 'pending'::text;
end;
$function$;
