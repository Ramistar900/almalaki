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

-- The test customer is linked only to Tenant A.
INSERT INTO public.customer_restaurants (user_id, restaurant_id) VALUES
('11111111-1111-4111-8111-111111111123', '22222222-2222-4222-8222-222222222221');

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

-- Tenant B's owner stores a number; an unrelated customer must not read it.
SELECT public.set_restaurant_whatsapp_phone(
    '22222222-2222-4222-8222-222222222222',
    '905559999999'
);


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
        RAISE EXCEPTION 'Linked customer cannot retrieve the active store contact number';
    END IF;

    IF public.get_restaurant_whatsapp_phone(
        '22222222-2222-4222-8222-222222222222'
    ) IS NOT NULL THEN
        RAISE EXCEPTION 'Customer retrieved a WhatsApp number from an unlinked restaurant';
    END IF;
END;
$test_customer$;

RESET ROLE;
ROLLBACK;
