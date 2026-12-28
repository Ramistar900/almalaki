-- Verify revoked Supabase Auth sessions are immediately rejected by RLS.
-- This test runs only in the isolated local Supabase database and rolls back.
begin;

insert into auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
    is_sso_user, is_anonymous
) values (
    '71111111-1111-4111-8111-111111111101',
    'authenticated', 'authenticated', 'session-guard@example.invalid', '',
    now(), '{}'::jsonb, '{}'::jsonb, now(), now(), false, false
);

insert into auth.sessions (id, user_id, created_at, updated_at)
values (
    '7aaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
    '71111111-1111-4111-8111-111111111101',
    now(), now()
);

insert into auth.sessions (id, user_id, created_at, updated_at, not_after)
values (
    '7bbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
    '71111111-1111-4111-8111-111111111101',
    now(), now(), now() - interval '1 second'
);

insert into public.admin_users (user_id)
values ('71111111-1111-4111-8111-111111111101');

insert into public.customer_profiles (user_id, full_name, phone, address, fulfillment_type)
values ('71111111-1111-4111-8111-111111111101', 'Session Guard Test', '', '', 'داخل المحل');

set local role authenticated;
select set_config('request.jwt.claim.role', 'authenticated', true);
select set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111101","role":"authenticated","session_id":"7aaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"}',
    true
);

do $valid_session$
declare
    v_count integer;
begin
    if not private.has_valid_auth_session() then
        raise exception 'A live Auth session was rejected';
    end if;
    if not public.is_dashboard_admin() then
        raise exception 'A live Auth session was denied dashboard admin authorization';
    end if;
    select count(*) into v_count from public.customer_profiles;
    if v_count <> 1 then
        raise exception 'A live session cannot read its own customer profile';
    end if;
end;
$valid_session$;

reset role;
delete from auth.sessions
 where id = '7aaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa';

set local role authenticated;
select set_config('request.jwt.claim.role', 'authenticated', true);
select set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111101","role":"authenticated","session_id":"7aaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"}',
    true
);

do $revoked_session$
declare
    v_count integer;
    v_rejected boolean := false;
begin
    if private.has_valid_auth_session() then
        raise exception 'A revoked Auth session was accepted';
    end if;
    if public.is_dashboard_admin() then
        raise exception 'A revoked Auth session retained dashboard admin authorization';
    end if;

    select count(*) into v_count from public.customer_profiles;
    if v_count <> 0 then
        raise exception 'A revoked Auth session can still read customer profile data';
    end if;

    begin
        insert into public.customer_profiles (user_id, full_name, phone, address, fulfillment_type)
        values ('71111111-1111-4111-8111-111111111101', 'Should Fail', '', '', 'داخل المحل');
    exception
        when sqlstate '42501' then
            v_rejected := true;
    end;
    if not v_rejected then
        raise exception 'A revoked Auth session was able to insert a customer profile';
    end if;

    v_rejected := false;
    begin
        perform * from public.link_customer_restaurant('INVALID-CODE');
    exception
        when sqlstate '28000' then
            v_rejected := true;
    end;
    if not v_rejected then
        raise exception 'A revoked Auth session was able to call customer restaurant-link RPC';
    end if;

    v_rejected := false;
    begin
        perform * from public.create_restaurant_reservation(
            null, '', '', now() + interval '1 day', 1, ''
        );
    exception
        when sqlstate '28000' then
            v_rejected := true;
    end;
    if not v_rejected then
        raise exception 'A revoked Auth session was able to call reservation RPC';
    end if;
end;
$revoked_session$;

select set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111101","role":"authenticated","session_id":"7bbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"}',
    true
);

do $expired_session$
begin
    if private.has_valid_auth_session() then
        raise exception 'An expired Auth session was accepted';
    end if;
    if public.is_dashboard_admin() then
        raise exception 'An expired Auth session retained dashboard admin authorization';
    end if;
end;
$expired_session$;

reset role;
rollback;
