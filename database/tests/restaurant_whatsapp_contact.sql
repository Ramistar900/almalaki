-- Verify owner-scoped WhatsApp contact writes and customer contact reads.
-- Runs only against the isolated schema-only Supabase test database.
BEGIN;

INSERT INTO auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
    is_sso_user, is_anonymous
) VALUES
(
    '11111111-1111-4111-8111-111111111121',
    'authenticated', 'authenticated', 'whatsapp-owner-a@example.invalid', '',
    pg_catalog.now(), '{}'::jsonb, '{}'::jsonb, pg_catalog.now(), pg_catalog.now(), false, false
),
(
    '11111111-1111-4111-8111-111111111122',
    'authenticated', 'authenticated', 'whatsapp-owner-b@example.invalid', '',
    pg_catalog.now(), '{}'::jsonb, '{}'::jsonb, pg_catalog.now(), pg_catalog.now(), false, false
),
(
    '11111111-1111-4111-8111-111111111123',
    'authenticated', 'authenticated', 'whatsapp-customer@example.invalid', '',
    pg_catalog.now(), '{}'::jsonb, '{}'::jsonb, pg_catalog.now(), pg_catalog.now(), false, false
);

INSERT INTO public.restaurants (id, name, status) VALUES
('22222222-2222-4222-8222-222222222221', 'WhatsApp Tenant A', 'active'),
('22222222-2222-4222-8222-222222222222', 'WhatsApp Tenant B', 'active');

INSERT INTO public.restaurant_members (restaurant_id, user_id, role, is_active) VALUES
('22222222-2222-4222-8222-222222222221', '11111111-1111-4111-8111-111111111121', 'owner', true),
('22222222-2222-4222-8222-222222222222', '11111111-1111-4111-8111-111111111122', 'owner', true);

SET LOCAL ROLE authenticated;
SELECT pg_catalog.set_config('request.jwt.claim.sub', '11111111-1111-4111-8111-111111111121', true);
SELECT pg_catalog.set_config(
    'request.jwt.claims',
    '{"sub":"11111111-1111-4111-8111-111111111121","role":"authenticated"}',
    true
);
SELECT pg_catalog.set_config('request.jwt.claim.role', 'authenticated', true);

SELECT public.set_restaurant_whatsapp_phone(
    '22222222-2222-4222-8222-222222222221',
    '+905551234567'
);

DO $test_owner$
BEGIN
    IF public.get_restaurant_whatsapp_phone(
        '22222222-2222-4222-8222-222222222221'
    ) <> '905551234567' THEN
        RAISE EXCEPTION 'Owner WhatsApp number was not saved in normalized form';
    END IF;
END;
$test_owner$;

SELECT pg_catalog.set_config('request.jwt.claim.sub', '11111111-1111-4111-8111-111111111122', true);
SELECT pg_catalog.set_config(
    'request.jwt.claims',
    '{"sub":"11111111-1111-4111-8111-111111111122","role":"authenticated"}',
    true
);

DO $test_cross_tenant$
BEGIN
    BEGIN
        PERFORM public.set_restaurant_whatsapp_phone(
            '22222222-2222-4222-8222-222222222221',
            '905559999999'
        );
        RAISE EXCEPTION 'A different owner changed another restaurant WhatsApp number';
    EXCEPTION
        WHEN insufficient_privilege THEN
            NULL;
    END;
END;
$test_cross_tenant$;

SELECT pg_catalog.set_config('request.jwt.claim.sub', '11111111-1111-4111-8111-111111111123', true);
SELECT pg_catalog.set_config(
    'request.jwt.claims',
    '{"sub":"11111111-1111-4111-8111-111111111123","role":"authenticated"}',
    true
);

DO $test_customer$
BEGIN
    IF public.get_restaurant_whatsapp_phone(
        '22222222-2222-4222-8222-222222222221'
    ) <> '905551234567' THEN
        RAISE EXCEPTION 'Customer cannot retrieve the active store contact number';
    END IF;
END;
$test_customer$;

RESET ROLE;
ROLLBACK;
