-- Regression test: redeeming an owner activation creates the permanent tenant
-- join code atomically, and a failed second redemption does not consume another code.
begin;

insert into auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at
) values (
    '11111111-1111-4111-8111-111111111191',
    'authenticated',
    'authenticated',
    'owner-join-code-regression@example.invalid',
    '',
    now(),
    '{"provider":"email","providers":["email"]}'::jsonb,
    '{"full_name":"Owner Join Code Regression"}'::jsonb,
    now(),
    now()
);

insert into public.owner_activation_codes (
    id, code_hash, code_prefix, status, created_by, note
) values
(
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1',
    repeat('a', 64),
    'TEST-OWNER-CODE',
    'active',
    '11111111-1111-4111-8111-111111111191',
    'Owner join-code regression'
),
(
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2',
    repeat('b', 64),
    'TEST-OWNER-CODE-2',
    'active',
    '11111111-1111-4111-8111-111111111191',
    'Owner duplicate-redemption regression'
);

set local role service_role;
select pg_catalog.set_config('request.jwt.claim.role', 'service_role', true);

select * from public.redeem_owner_activation_code(
    '11111111-1111-4111-8111-111111111191',
    repeat('a', 64),
    'مطعم اختبار رمز الربط'
);

do $assert_owner_join_code$
declare
    v_restaurant_id uuid;
    v_join_code text;
    v_rejected boolean := false;
    v_remaining_active integer;
begin
    select restaurant_id into v_restaurant_id
      from public.owner_activation_codes
     where id = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1'
       and status = 'redeemed';

    if v_restaurant_id is null then
        raise exception 'Owner activation did not persist the restaurant ID';
    end if;

    select join_code into v_join_code
      from public.restaurant_join_codes
     where restaurant_id = v_restaurant_id;

    if v_join_code is null or v_join_code !~ '^ROYAL-[A-F0-9]{12}$' then
        raise exception 'Owner activation did not create a valid permanent join code';
    end if;

    if not exists (
        select 1 from public.restaurant_members
         where restaurant_id = v_restaurant_id
           and user_id = '11111111-1111-4111-8111-111111111191'
           and role = 'owner'
           and is_active = true
    ) then
        raise exception 'Owner membership was not created';
    end if;

    begin
        perform * from public.redeem_owner_activation_code(
            '11111111-1111-4111-8111-111111111191',
            repeat('b', 64),
            'مطعم ثان غير مسموح'
        );
    exception when others then
        if sqlerrm like '%already has an active owner%' then
            v_rejected := true;
        else
            raise;
        end if;
    end;

    if not v_rejected then
        raise exception 'Second owner activation for the same account was accepted';
    end if;

    select count(*) into v_remaining_active
      from public.owner_activation_codes
     where id = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2'
       and status = 'active';

    if v_remaining_active <> 1 then
        raise exception 'Rejected second activation consumed its activation code';
    end if;
end;
$assert_owner_join_code$;

reset role;
rollback;
