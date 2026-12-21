-- Repair the live ROYAL TV activation-code issuer.
-- The earlier format migration was present in the repository but absent from
-- the production migration ledger. Use a new version rather than replaying an
-- old migration version.
--
-- The suffix uses 32 symbols from a 32-character alphabet (256 bits of entropy).
-- Only the SHA-256 digest is stored; the permanent code is reusable after the
-- currently registered TV has been explicitly revoked.

create or replace function public.issue_royal_tv_activation_code(
    p_restaurant_id uuid
)
returns table (
    activation_code text,
    expires_at timestamptz
)
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := (select auth.uid());
    v_random bytea;
    v_alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    v_suffix text;
    v_code text;
    v_expires_at timestamptz := null;
begin
    if v_user_id is null then
        raise exception using errcode = '28000', message = 'Authentication required';
    end if;

    if not private.is_restaurant_owner(p_restaurant_id) then
        raise exception using errcode = '42501', message = 'Restaurant owner permission required';
    end if;

    if not exists (
        select 1
          from public.restaurants r
         where r.id = p_restaurant_id
           and r.status = 'active'
    ) then
        raise exception using errcode = '22023', message = 'Restaurant is not active';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended(v_user_id::text || ':' || p_restaurant_id::text, 0)
    );

    v_random := extensions.gen_random_bytes(32);
    select string_agg(
        pg_catalog.substr(v_alphabet, (get_byte(v_random, n) % 32) + 1, 1),
        '' order by n
    )
      into v_suffix
      from generate_series(0, 31) as n;

    v_code := 'ROYALSTORE' || v_suffix;

    insert into public.royal_tv_activation_codes (
        restaurant_id, owner_user_id, code_hash, expires_at
    )
    values (
        p_restaurant_id,
        v_user_id,
        pg_catalog.encode(
            extensions.digest(pg_catalog.convert_to(v_code, 'UTF8'), 'sha256'),
            'hex'
        ),
        v_expires_at
    );

    return query select v_code, v_expires_at;
end;
$$;

revoke all on function public.issue_royal_tv_activation_code(uuid) from public, anon;
grant execute on function public.issue_royal_tv_activation_code(uuid) to authenticated;
