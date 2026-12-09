-- Verify permanent store-code persistence and separate app device caps.
-- This fixture runs only against the isolated schema-only Supabase database.
BEGIN;

INSERT INTO auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
    is_sso_user, is_anonymous
) VALUES (
    '11111111-1111-4111-8111-111111111131',
    'authenticated', 'authenticated', 'license-owner@example.invalid', '',
    now(), '{}'::jsonb, '{}'::jsonb, now(), now(), false, false
);

INSERT INTO public.restaurants (id, name, status) VALUES
('22222222-2222-4222-8222-222222222231', 'License Tenant A', 'active'),
('22222222-2222-4222-8222-222222222232', 'License Tenant B', 'active');

INSERT INTO public.restaurant_members (restaurant_id, user_id, role, is_active)
VALUES ('22222222-2222-4222-8222-222222222231',
        '11111111-1111-4111-8111-111111111131', 'owner', true);

SET LOCAL ROLE service_role;
SELECT set_config('request.jwt.claim.role', 'service_role', true);
SELECT set_config(
    'request.jwt.claims',
    '{"role":"service_role"}',
    true
);

DO $test_privileges$
BEGIN
    IF has_table_privilege('authenticated', 'public.restaurant_license_codes', 'SELECT')
       OR has_table_privilege('authenticated', 'public.restaurant_license_devices', 'SELECT') THEN
        RAISE EXCEPTION 'Client roles must not read license code or device tables directly';
    END IF;
    IF has_function_privilege('anon', 'public.register_restaurant_license_device(uuid,uuid,text,text,text,text)', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.ensure_restaurant_license_code(uuid,uuid,text,text,text)', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.list_restaurant_royaltv_devices(uuid,uuid)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.revoke_restaurant_royaltv_device(uuid,uuid,text)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.register_almalaki_owner_session(uuid,uuid,text,text,uuid)', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.register_almalaki_owner_session(uuid,uuid,text,text,uuid)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.transfer_owner_almalaki_device(uuid,text,text,uuid)', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.transfer_owner_almalaki_device(uuid,text,text,uuid)', 'EXECUTE') THEN
        RAISE EXCEPTION 'Untrusted client roles must not execute service-only license RPCs';
    END IF;
END;
$test_privileges$;

DO $test_license_code$
DECLARE
    first_code record;
    second_code record;
BEGIN
    SELECT * INTO first_code
    FROM public.ensure_restaurant_license_code(
        '11111111-1111-4111-8111-111111111131',
        '22222222-2222-4222-8222-222222222231',
        repeat('a', 64),
        'encrypted-license-code-ciphertext-A',
        'ROYAL-STORE-AAAA'
    );

    SELECT * INTO second_code
    FROM public.ensure_restaurant_license_code(
        '11111111-1111-4111-8111-111111111131',
        '22222222-2222-4222-8222-222222222231',
        repeat('b', 64),
        'different-ciphertext-must-not-replace',
        'ROYAL-STORE-BBBB'
    );

    IF first_code.returned_code_hash <> repeat('a', 64)
       OR second_code.returned_code_hash <> repeat('a', 64)
       OR second_code.returned_code_ciphertext <> 'encrypted-license-code-ciphertext-A' THEN
        RAISE EXCEPTION 'Permanent store code was not stable across retrievals';
    END IF;
END;
$test_license_code$;

-- Exactly one Almalaki installation is active at a time.
SELECT * FROM public.register_almalaki_owner_session(
    '11111111-1111-4111-8111-111111111131',
    '22222222-2222-4222-8222-222222222231',
    'almalaki-device-0001', 'Owner phone',
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'
);

DO $test_almalaki_transfer$
DECLARE
    v_revoked integer;
    v_old_status text;
    v_new_status text;
BEGIN
    BEGIN
        PERFORM * FROM public.register_almalaki_owner_session(
            '11111111-1111-4111-8111-111111111131',
            '22222222-2222-4222-8222-222222222231',
            'almalaki-device-0002', 'Owner tablet',
            'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'
        );
        RAISE EXCEPTION 'A second Almalaki device was unexpectedly accepted without transfer';
    EXCEPTION
        WHEN raise_exception THEN
            IF SQLERRM = 'A second Almalaki device was unexpectedly accepted without transfer' THEN RAISE; END IF;
            IF SQLERRM NOT LIKE 'Device limit reached%' THEN RAISE; END IF;
    END;

    SELECT public.transfer_owner_almalaki_device(
        '11111111-1111-4111-8111-111111111131',
        'almalaki-device-0002',
        'Owner tablet',
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'
    ) INTO v_revoked;
    IF v_revoked <> 1 THEN RAISE EXCEPTION 'Transfer did not revoke exactly one old device'; END IF;

    SELECT status INTO v_old_status
      FROM public.restaurant_license_devices
     WHERE restaurant_id = '22222222-2222-4222-8222-222222222231'
       AND app_id = 'almalaki' AND device_id = 'almalaki-device-0001';
    SELECT status INTO v_new_status
      FROM public.restaurant_license_devices
     WHERE restaurant_id = '22222222-2222-4222-8222-222222222231'
       AND app_id = 'almalaki' AND device_id = 'almalaki-device-0002';
    IF v_old_status <> 'revoked' OR v_new_status <> 'active' THEN
        RAISE EXCEPTION 'Transfer did not atomically revoke old and activate new device';
    END IF;

    PERFORM set_config(
        'request.jwt.claims',
        '{"sub":"11111111-1111-4111-8111-111111111131","role":"authenticated","session_id":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"}',
        true
    );
    IF private.is_restaurant_owner('22222222-2222-4222-8222-222222222231')
       OR private.is_restaurant_member('22222222-2222-4222-8222-222222222231') THEN
        RAISE EXCEPTION 'The old owner session retained tenant access after transfer';
    END IF;

    PERFORM set_config(
        'request.jwt.claims',
        '{"sub":"11111111-1111-4111-8111-111111111131","role":"authenticated","session_id":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"}',
        true
    );
    IF NOT private.is_restaurant_owner('22222222-2222-4222-8222-222222222231')
       OR NOT private.is_restaurant_member('22222222-2222-4222-8222-222222222231') THEN
        RAISE EXCEPTION 'The new owner session did not receive tenant access';
    END IF;
END;
$test_almalaki_transfer$;

-- Verify the actual RLS membership policy rejects the old JWT session.
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.role', 'authenticated', true);
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"11111111-1111-4111-8111-111111111131","role":"authenticated","session_id":"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"}',
    true
);
DO $test_old_session_rls$
BEGIN
    IF EXISTS (
        SELECT 1 FROM public.restaurant_members
         WHERE restaurant_id = '22222222-2222-4222-8222-222222222231'
           AND user_id = '11111111-1111-4111-8111-111111111131'
    ) THEN
        RAISE EXCEPTION 'Old owner JWT can still read its active membership';
    END IF;
END;
$test_old_session_rls$;

SELECT set_config(
    'request.jwt.claims',
    '{"sub":"11111111-1111-4111-8111-111111111131","role":"authenticated","session_id":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"}',
    true
);
DO $test_new_session_rls$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM public.restaurant_members
         WHERE restaurant_id = '22222222-2222-4222-8222-222222222231'
           AND user_id = '11111111-1111-4111-8111-111111111131'
    ) THEN
        RAISE EXCEPTION 'New owner JWT cannot read its active membership';
    END IF;
END;
$test_new_session_rls$;

SET LOCAL ROLE service_role;
SELECT set_config('request.jwt.claim.role', 'service_role', true);
SELECT set_config('request.jwt.claims', '{"role":"service_role"}', true);

DO $test_almalaki_limit$
BEGIN
    BEGIN
        PERFORM * FROM public.register_almalaki_owner_session(
            '11111111-1111-4111-8111-111111111131',
            '22222222-2222-4222-8222-222222222231',
            'almalaki-device-0003', 'Extra device',
            'cccccccc-cccc-4ccc-8ccc-cccccccccccc'
        );
        RAISE EXCEPTION 'A third Almalaki device was unexpectedly accepted';
    EXCEPTION
        WHEN raise_exception THEN
            IF SQLERRM = 'A third Almalaki device was unexpectedly accepted' THEN RAISE; END IF;
            IF SQLERRM NOT LIKE 'Device limit reached%' THEN RAISE; END IF;
    END;
END;
$test_almalaki_limit$;

-- Royal TV has its own independent one-device allowance.
SELECT * FROM public.register_restaurant_license_device(
    null,
    '22222222-2222-4222-8222-222222222231',
    'royaltv', 'royaltv-device-0001', 'Living room TV', repeat('a', 64)
);

DO $test_royaltv_limit$
BEGIN
    BEGIN
        PERFORM * FROM public.register_restaurant_license_device(
            null,
            '22222222-2222-4222-8222-222222222231',
            'royaltv', 'royaltv-device-0002', 'Second TV', repeat('a', 64)
        );
        RAISE EXCEPTION 'Second Royal TV device was unexpectedly accepted';
    EXCEPTION
        WHEN raise_exception THEN
            IF SQLERRM = 'Second Royal TV device was unexpectedly accepted' THEN RAISE; END IF;
            IF SQLERRM NOT LIKE 'Device limit reached%' THEN RAISE; END IF;
    END;
END;
$test_royaltv_limit$;

-- Owner can list and revoke only the Royal TV installation for their own tenant.
DO $test_owner_device_management$
DECLARE
    v_devices integer;
    v_revoked boolean;
BEGIN
    SELECT count(*) INTO v_devices
    FROM public.list_restaurant_royaltv_devices(
        '11111111-1111-4111-8111-111111111131',
        '22222222-2222-4222-8222-222222222231'
    );
    IF v_devices <> 1 THEN RAISE EXCEPTION 'Owner device list did not return exactly one TV'; END IF;

    SELECT public.revoke_restaurant_royaltv_device(
        '11111111-1111-4111-8111-111111111131',
        '22222222-2222-4222-8222-222222222231',
        'royaltv-device-0001'
    ) INTO v_revoked;
    IF v_revoked IS NOT TRUE THEN RAISE EXCEPTION 'Owner could not revoke their own TV'; END IF;

    BEGIN
        PERFORM * FROM public.register_restaurant_license_device(
            null, '22222222-2222-4222-8222-222222222231',
            'royaltv', 'royaltv-device-0001', 'Old TV', repeat('a', 64)
        );
        RAISE EXCEPTION 'Revoked TV unexpectedly reclaimed its registration';
    EXCEPTION
        WHEN raise_exception THEN
            IF SQLERRM = 'Revoked TV unexpectedly reclaimed its registration' THEN RAISE; END IF;
            IF SQLERRM NOT LIKE 'Device registration was revoked%' THEN RAISE; END IF;
    END;

    -- A replacement TV can use the now-free active slot.
    PERFORM * FROM public.register_restaurant_license_device(
        null, '22222222-2222-4222-8222-222222222231',
        'royaltv', 'royaltv-device-0002', 'Replacement TV', repeat('a', 64)
    );
    SELECT count(*) INTO v_devices
    FROM public.list_restaurant_royaltv_devices(
        '11111111-1111-4111-8111-111111111131',
        '22222222-2222-4222-8222-222222222231'
    );
    IF v_devices <> 2 THEN RAISE EXCEPTION 'Revoked device history or replacement device missing'; END IF;

    BEGIN
        PERFORM * FROM public.list_restaurant_royaltv_devices(
            '11111111-1111-4111-8111-111111111131',
            '22222222-2222-4222-8222-222222222232'
        );
        RAISE EXCEPTION 'Owner read another tenant device list';
    EXCEPTION
        WHEN raise_exception THEN
            IF SQLERRM = 'Owner read another tenant device list' THEN RAISE; END IF;
            IF SQLERRM NOT LIKE 'Active restaurant owner membership required%' THEN RAISE; END IF;
    END;
END;
$test_owner_device_management$;

-- A valid code cannot register a device against another restaurant.
DO $test_cross_tenant$
BEGIN
    BEGIN
        PERFORM * FROM public.register_restaurant_license_device(
            null,
            '22222222-2222-4222-8222-222222222232',
            'royaltv', 'royaltv-device-other', 'Other tenant TV', repeat('a', 64)
        );
        RAISE EXCEPTION 'A store code registered a device for another tenant';
    EXCEPTION
        WHEN raise_exception THEN
            IF SQLERRM = 'A store code registered a device for another tenant' THEN RAISE; END IF;
            IF SQLERRM NOT LIKE 'Invalid or revoked store code%' THEN RAISE; END IF;
    END;
END;
$test_cross_tenant$;

RESET ROLE;
ROLLBACK;
