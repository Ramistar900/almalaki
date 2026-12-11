-- Isolated integration checks for the secure bank-transfer workflow.
-- This script creates only temporary test data and rolls everything back.
-- Run only against the local CI Supabase database.

BEGIN;
SET LOCAL statement_timeout = '45s';

INSERT INTO auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    phone, phone_confirmed_at, raw_app_meta_data, raw_user_meta_data,
    created_at, updated_at, is_sso_user, is_anonymous
) VALUES
(
    '71111111-1111-4111-8111-111111111101',
    'authenticated', 'authenticated', 'bank-owner-a@example.invalid', '',
    now(), '+905551110001', now(), '{}'::jsonb, '{}'::jsonb,
    now(), now(), false, false
),
(
    '71111111-1111-4111-8111-111111111102',
    'authenticated', 'authenticated', 'bank-customer-a@example.invalid', '',
    now(), '+905551110002', NULL, '{}'::jsonb, '{}'::jsonb,
    now(), now(), false, false
),
(
    '71111111-1111-4111-8111-111111111103',
    'authenticated', 'authenticated', 'bank-owner-b@example.invalid', '',
    now(), '+905551110003', now(), '{}'::jsonb, '{}'::jsonb,
    now(), now(), false, false
);

INSERT INTO public.restaurants (id, name, status) VALUES
('72222222-2222-4222-8222-222222222201', 'Bank Transfer Test Store A', 'active'),
('72222222-2222-4222-8222-222222222202', 'Bank Transfer Test Store B', 'active');

INSERT INTO public.restaurant_members (restaurant_id, user_id, role, is_active) VALUES
('72222222-2222-4222-8222-222222222201', '71111111-1111-4111-8111-111111111101', 'owner', true),
('72222222-2222-4222-8222-222222222202', '71111111-1111-4111-8111-111111111103', 'owner', true);

INSERT INTO public.restaurant_join_codes (restaurant_id, join_code) VALUES
('72222222-2222-4222-8222-222222222201', 'ROYAL-C1B2C3D4E5F6'),
('72222222-2222-4222-8222-222222222202', 'ROYAL-D1B2C3D4E5F6');

INSERT INTO public.products (id, name, category, price, restaurant_id) VALUES
(991000000000001, 'Bank Test Product', 'Test', 12.50, '72222222-2222-4222-8222-222222222201');

CREATE TEMP TABLE bank_test_order (
    order_number text,
    total_amount numeric,
    items jsonb
);
GRANT SELECT, INSERT ON bank_test_order TO authenticated;

-- The store owner can save its own account and cannot save another store's IBAN.
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '71111111-1111-4111-8111-111111111101', true);
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111101","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.role', 'authenticated', true);

SELECT public.save_restaurant_bank_account(
    '72222222-2222-4222-8222-222222222201',
    'Test Beneficiary',
    'GB82 WEST 1234 5698 7654 32'
);

DO $invalid_iban$
BEGIN
    BEGIN
        PERFORM public.save_restaurant_bank_account(
            '72222222-2222-4222-8222-222222222201',
            'Test Beneficiary',
            'GB00 WEST 1234 5698 7654 32'
        );
        RAISE EXCEPTION 'Invalid IBAN checksum was accepted';
    EXCEPTION WHEN OTHERS THEN
        IF SQLERRM = 'Invalid IBAN checksum was accepted' THEN RAISE; END IF;
    END;
END;
$invalid_iban$;

RESET ROLE;

-- Customer must be authenticated and the submitted phone must match the
-- phone on the same Supabase Auth account, even when it has NOT been SMS-confirmed.
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '71111111-1111-4111-8111-111111111102', true);
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111102","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.role', 'authenticated', true);

DO $bank_details$
DECLARE
    v_name text;
    v_iban text;
BEGIN
    SELECT beneficiary_name, iban INTO v_name, v_iban
      FROM public.get_bank_transfer_details('ROYAL-C1B2C3D4E5F6');
    IF v_name <> 'Test Beneficiary' OR v_iban <> 'GB82WEST12345698765432' THEN
        RAISE EXCEPTION 'Customer did not receive the correct store-specific IBAN';
    END IF;
END;
$bank_details$;

DO $wrong_phone$
BEGIN
    BEGIN
        INSERT INTO bank_test_order
        SELECT * FROM public.create_restaurant_order_with_payment_idempotent(
            '73333333-3333-4333-8333-333333333301',
            'ROYAL-C1B2C3D4E5F6',
            'Test Customer',
            '+905551119999',
            'Test full address',
            'داخل المحل',
            '[{"product_id":991000000000001,"quantity":1}]'::jsonb,
            'bank_transfer'
        );
        RAISE EXCEPTION 'Mismatched phone was accepted';
    EXCEPTION WHEN OTHERS THEN
        IF SQLERRM = 'Mismatched phone was accepted' THEN RAISE; END IF;
    END;
END;
$wrong_phone$;

INSERT INTO bank_test_order
SELECT * FROM public.create_restaurant_order_with_payment_idempotent(
    '73333333-3333-4333-8333-333333333302',
    'ROYAL-C1B2C3D4E5F6',
    'Test Customer',
    '+905551110002',
    'Test full address',
    'داخل المحل',
    '[{"product_id":991000000000001,"quantity":1}]'::jsonb,
    'bank_transfer'
);

DO $order_state$
DECLARE
    v_order_number text;
    v_status text;
BEGIN
    SELECT order_number INTO v_order_number FROM bank_test_order LIMIT 1;
    SELECT payment_status INTO v_status
      FROM public.orders
     WHERE order_number = v_order_number;
    IF v_status <> 'awaiting_receipt' THEN
        RAISE EXCEPTION 'New bank transfer order must await receipt, got %', v_status;
    END IF;
END;
$order_state$;

RESET ROLE;

-- Direct owner edits cannot mark the transfer paid.
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '71111111-1111-4111-8111-111111111101', true);
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111101","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.role', 'authenticated', true);

DO $direct_update$
DECLARE
    v_order_number text;
BEGIN
    SELECT order_number INTO v_order_number FROM bank_test_order LIMIT 1;
    BEGIN
        UPDATE public.orders SET payment_status = 'paid'
         WHERE order_number = v_order_number;
        RAISE EXCEPTION 'Direct payment status tampering was accepted';
    EXCEPTION WHEN OTHERS THEN
        IF SQLERRM = 'Direct payment status tampering was accepted' THEN RAISE; END IF;
        IF position('Payment status can only be changed' in SQLERRM) = 0 THEN RAISE; END IF;
    END;
    BEGIN
        UPDATE public.orders SET status = 'completed'
         WHERE order_number = v_order_number;
        RAISE EXCEPTION 'Unpaid bank transfer order was completed';
    EXCEPTION WHEN OTHERS THEN
        IF SQLERRM = 'Unpaid bank transfer order was completed' THEN RAISE; END IF;
        IF position('cannot be completed before payment is verified' in SQLERRM) = 0 THEN RAISE; END IF;
    END;
END;
$direct_update$;

RESET ROLE;

-- Simulate a receipt registered by the trusted receipt RPC, then verify that
-- only the owning store can approve it and the audit record is written.
DO $seed_receipt$
DECLARE
    v_order record;
BEGIN
    SELECT o.id, o.restaurant_id, o.customer_user_id, o.order_number
      INTO v_order
      FROM public.orders o
      JOIN bank_test_order t ON t.order_number = o.order_number
     LIMIT 1;

    INSERT INTO public.bank_transfer_receipts (
        order_id, restaurant_id, customer_user_id, storage_path, mime_type, status
    ) VALUES (
        v_order.id, v_order.restaurant_id, v_order.customer_user_id,
        v_order.restaurant_id::text || '/' || v_order.id::text || '/' ||
        v_order.customer_user_id::text || '/test-receipt.png',
        'image/png', 'pending_review'
    );

    PERFORM set_config('royal.bank_transfer_review', 'on', true);
    UPDATE public.orders SET payment_status = 'pending_review' WHERE id = v_order.id;
END;
$seed_receipt$;

SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '71111111-1111-4111-8111-111111111103', true);
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111103","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.role', 'authenticated', true);

DO $cross_tenant_review$
DECLARE
    v_order_id bigint;
BEGIN
    SELECT o.id INTO v_order_id
      FROM public.orders o
      JOIN bank_test_order t ON t.order_number = o.order_number
     LIMIT 1;
    BEGIN
        PERFORM public.review_bank_transfer_receipt(v_order_id, true, 'unauthorized');
        RAISE EXCEPTION 'Another store owner reviewed this receipt';
    EXCEPTION WHEN OTHERS THEN
        IF SQLERRM = 'Another store owner reviewed this receipt' THEN RAISE; END IF;
        IF position('Receipt not found' in SQLERRM) = 0 THEN RAISE; END IF;
    END;
END;
$cross_tenant_review$;

RESET ROLE;
SET LOCAL ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '71111111-1111-4111-8111-111111111101', true);
SELECT set_config(
    'request.jwt.claims',
    '{"sub":"71111111-1111-4111-8111-111111111101","role":"authenticated"}',
    true
);
SELECT set_config('request.jwt.claim.role', 'authenticated', true);
SELECT public.review_bank_transfer_receipt(
    (SELECT o.id FROM public.orders o JOIN bank_test_order t ON t.order_number = o.order_number LIMIT 1),
    true,
    'verified by test owner'
);

RESET ROLE;

DO $approved$
DECLARE
    v_status text;
    v_audit_count integer;
BEGIN
    SELECT o.payment_status INTO v_status
      FROM public.orders o
      JOIN bank_test_order t ON t.order_number = o.order_number
     LIMIT 1;
    IF v_status <> 'paid' THEN
        RAISE EXCEPTION 'Owner review did not mark payment paid';
    END IF;
    SELECT count(*) INTO v_audit_count
      FROM public.bank_transfer_audit a
      JOIN public.orders o ON o.id = a.order_id
      JOIN bank_test_order t ON t.order_number = o.order_number
     WHERE a.action = 'receipt_approved';
    IF v_audit_count <> 1 THEN
        RAISE EXCEPTION 'Expected exactly one payment approval audit row';
    END IF;
END;
$approved$;

ROLLBACK;
