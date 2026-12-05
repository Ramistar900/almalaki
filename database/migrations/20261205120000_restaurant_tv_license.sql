-- Permanent restaurant license code and per-product installation limits.
-- Pending repository migration; test only in isolated CI.



create table if not exists public.restaurant_license_codes (
    restaurant_id uuid primary key references public.restaurants(id) on delete cascade,
    code_hash text not null unique check (code_hash ~ '^[0-9a-f]{64}$'),
    code_ciphertext text not null,
    code_prefix text not null,
    status text not null default 'active' check (status in ('active', 'revoked')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.restaurant_license_devices (
    id uuid primary key default gen_random_uuid(),
    restaurant_id uuid not null references public.restaurants(id) on delete cascade,
    app_id text not null check (app_id in ('almalaki', 'royaltv')),
    device_id text not null check (char_length(device_id) between 8 and 120),
    device_label text not null default 'Android device'
        check (char_length(device_label) between 1 and 80),
    first_seen_at timestamptz not null default now(),
    last_seen_at timestamptz not null default now(),
    constraint restaurant_license_devices_unique
        unique (restaurant_id, app_id, device_id)
);

create index if not exists restaurant_license_devices_count_idx
    on public.restaurant_license_devices (restaurant_id, app_id);

alter table public.restaurant_license_codes enable row level security;
alter table public.restaurant_license_devices enable row level security;
revoke all on table public.restaurant_license_codes from public, anon, authenticated;
revoke all on table public.restaurant_license_devices from public, anon, authenticated;
grant all on table public.restaurant_license_codes to service_role;
grant all on table public.restaurant_license_devices to service_role;

create or replace function public.ensure_restaurant_license_code(
    p_user_id uuid, p_restaurant_id uuid, p_code_hash text,
    p_code_ciphertext text, p_code_prefix text
)
returns table (returned_code_hash text, returned_code_ciphertext text,
               returned_code_prefix text, returned_status text)
language plpgsql security definer set search_path = ''
as $function$
declare v_code public.restaurant_license_codes%rowtype;
begin
    if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
        raise exception 'Service role required';
    end if;
    if p_user_id is null or p_restaurant_id is null then
        raise exception 'Owner and restaurant are required';
    end if;
    if not exists (
        select 1 from public.restaurant_members m
        join public.restaurants r on r.id = m.restaurant_id
        where m.user_id = p_user_id and m.restaurant_id = p_restaurant_id
          and m.role = 'owner' and m.is_active = true and r.status = 'active'
    ) then raise exception 'Active restaurant owner membership required'; end if;

    perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtext(p_restaurant_id::text)::bigint);
    select c.* into v_code from public.restaurant_license_codes c
    where c.restaurant_id = p_restaurant_id for update;

    if not found then
        if p_code_hash is null or p_code_hash !~ '^[0-9a-f]{64}$'
           or p_code_ciphertext is null or char_length(p_code_ciphertext) < 20
           or p_code_prefix is null or char_length(p_code_prefix) > 24 then
            raise exception 'A valid new license code is required';
        end if;
        insert into public.restaurant_license_codes
            (restaurant_id, code_hash, code_ciphertext, code_prefix, status)
        values (p_restaurant_id, p_code_hash, p_code_ciphertext, p_code_prefix, 'active')
        returning * into v_code;
    end if;
    return query select v_code.code_hash, v_code.code_ciphertext,
                        v_code.code_prefix, v_code.status;
end;
$function$;

create or replace function public.register_restaurant_license_device(
    p_user_id uuid, p_restaurant_id uuid, p_app_id text,
    p_device_id text, p_device_label text, p_code_hash text default null
)
returns table (registered_restaurant_id uuid, registered_restaurant_name text,
               registered_device_count integer, registered_device_limit integer)
language plpgsql security definer set search_path = ''
as $function$
declare v_limit integer; v_count integer; v_name text;
begin
    if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then raise exception 'Service role required'; end if;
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
        v_limit := 2;
    else
        if p_user_id is not null or p_code_hash is null or not exists (
            select 1 from public.restaurant_license_codes c
            where c.restaurant_id = p_restaurant_id
              and c.code_hash = p_code_hash and c.status = 'active'
        ) then raise exception 'Invalid or revoked store code'; end if;
        v_limit := 1;
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtext(p_restaurant_id::text || ':' || p_app_id)::bigint
    );
    select r.name into v_name from public.restaurants r
    where r.id = p_restaurant_id and r.status = 'active';
    if v_name is null then raise exception 'Restaurant is unavailable'; end if;

    if exists (
        select 1 from public.restaurant_license_devices d
        where d.restaurant_id = p_restaurant_id and d.app_id = p_app_id
          and d.device_id = p_device_id
    ) then
        update public.restaurant_license_devices
        set device_label = left(coalesce(nullif(btrim(p_device_label), ''), 'Android device'), 80),
            last_seen_at = now()
        where restaurant_id = p_restaurant_id and app_id = p_app_id and device_id = p_device_id;
    else
        select count(*)::integer into v_count from public.restaurant_license_devices d
        where d.restaurant_id = p_restaurant_id and d.app_id = p_app_id;
        if v_count >= v_limit then raise exception 'Device limit reached for this application'; end if;
        insert into public.restaurant_license_devices
            (restaurant_id, app_id, device_id, device_label)
        values (p_restaurant_id, p_app_id, p_device_id,
                left(coalesce(nullif(btrim(p_device_label), ''), 'Android device'), 80));
    end if;

    select count(*)::integer into v_count from public.restaurant_license_devices d
    where d.restaurant_id = p_restaurant_id and d.app_id = p_app_id;
    return query select p_restaurant_id, v_name, v_count, v_limit;
end;
$function$;

revoke all on function public.ensure_restaurant_license_code(uuid, uuid, text, text, text)
    from public, anon, authenticated;
revoke all on function public.register_restaurant_license_device(uuid, uuid, text, text, text, text)
    from public, anon, authenticated;
grant execute on function public.ensure_restaurant_license_code(uuid, uuid, text, text, text)
    to service_role;
grant execute on function public.register_restaurant_license_device(uuid, uuid, text, text, text, text)
    to service_role;
