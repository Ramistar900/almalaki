-- Secure per-restaurant bank transfer checkout.
-- This migration is intentionally committed to a feature branch only.
-- It is NOT applied to the production Supabase project by this change.

ALTER TABLE public.orders
    DROP CONSTRAINT IF EXISTS orders_payment_method_check,
    ADD CONSTRAINT orders_payment_method_check
        CHECK (payment_method IN ('cash', 'online', 'bank_transfer'));

ALTER TABLE public.orders
    DROP CONSTRAINT IF EXISTS orders_payment_status_check,
    ADD CONSTRAINT orders_payment_status_check
        CHECK (payment_status IN ('unpaid', 'awaiting_receipt', 'pending_review', 'paid', 'failed', 'refunded'));

CREATE TABLE IF NOT EXISTS public.restaurant_bank_accounts (
    restaurant_id uuid PRIMARY KEY REFERENCES public.restaurants(id) ON DELETE CASCADE,
    beneficiary_name text NOT NULL CHECK (char_length(btrim(beneficiary_name)) BETWEEN 2 AND 120),
    iban text NOT NULL CHECK (char_length(iban) BETWEEN 15 AND 34),
    updated_at timestamptz NOT NULL DEFAULT now(),
    updated_by uuid NOT NULL REFERENCES auth.users(id)
);

ALTER TABLE public.restaurant_bank_accounts ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.restaurant_bank_accounts FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON public.restaurant_bank_accounts TO authenticated;
CREATE POLICY "Owners manage their own bank account"
ON public.restaurant_bank_accounts
FOR ALL TO authenticated
USING (private.is_restaurant_owner(restaurant_id))
WITH CHECK (private.is_restaurant_owner(restaurant_id));

CREATE TABLE IF NOT EXISTS public.bank_transfer_receipts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id bigint NOT NULL UNIQUE REFERENCES public.orders(id) ON DELETE CASCADE,
    restaurant_id uuid NOT NULL REFERENCES public.restaurants(id) ON DELETE CASCADE,
    customer_user_id uuid NOT NULL REFERENCES auth.users(id),
    storage_path text NOT NULL UNIQUE,
    mime_type text NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp')),
    status text NOT NULL DEFAULT 'pending_review'
        CHECK (status IN ('pending_review', 'approved', 'rejected')),
    submitted_at timestamptz NOT NULL DEFAULT now(),
    reviewed_at timestamptz,
    reviewed_by uuid REFERENCES auth.users(id),
    review_note text,
    CONSTRAINT bank_transfer_receipt_path_scope CHECK (
        storage_path LIKE restaurant_id::text || '/' || order_id::text || '/' || customer_user_id::text || '/%'
    )
);

ALTER TABLE public.bank_transfer_receipts ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.bank_transfer_receipts FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.bank_transfer_receipts TO authenticated;
CREATE POLICY "Customers and owners read scoped transfer receipts"
ON public.bank_transfer_receipts
FOR SELECT TO authenticated
USING (
    customer_user_id = (SELECT auth.uid())
    OR private.is_restaurant_owner(restaurant_id)
);

CREATE TABLE IF NOT EXISTS public.bank_transfer_audit (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id bigint NOT NULL REFERENCES public.orders(id) ON DELETE CASCADE,
    restaurant_id uuid NOT NULL REFERENCES public.restaurants(id) ON DELETE CASCADE,
    actor_user_id uuid NOT NULL REFERENCES auth.users(id),
    action text NOT NULL CHECK (action IN ('receipt_submitted', 'receipt_approved', 'receipt_rejected')),
    note text,
    created_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE public.bank_transfer_audit ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.bank_transfer_audit FROM PUBLIC, anon, authenticated;

INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('bank-transfer-receipts', 'bank-transfer-receipts', false, 5242880,
        ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE
SET public = false,
    file_size_limit = 5242880,
    allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp'];

DROP POLICY IF EXISTS "Customers upload their own bank transfer receipts" ON storage.objects;
CREATE POLICY "Customers upload their own bank transfer receipts"
ON storage.objects FOR INSERT TO authenticated
WITH CHECK (
    bucket_id = 'bank-transfer-receipts'
    AND split_part(name, '/', 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
    AND split_part(name, '/', 2) ~ '^[0-9]+$'
    AND split_part(name, '/', 3) = (SELECT auth.uid())::text
    AND EXISTS (
        SELECT 1
        FROM public.orders o
        WHERE o.restaurant_id::text = split_part(name, '/', 1)
          AND o.id = CASE WHEN split_part(name, '/', 2) ~ '^[0-9]+$'
                          THEN split_part(name, '/', 2)::bigint ELSE -1 END
          AND o.customer_user_id = (SELECT auth.uid())
          AND o.payment_method = 'bank_transfer'
          AND o.payment_status IN ('awaiting_receipt', 'failed')
    )
);

DROP POLICY IF EXISTS "Customers and owners read scoped bank transfer receipts" ON storage.objects;
CREATE POLICY "Customers and owners read scoped bank transfer receipts"
ON storage.objects FOR SELECT TO authenticated
USING (
    bucket_id = 'bank-transfer-receipts'
    AND split_part(name, '/', 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
    AND split_part(name, '/', 2) ~ '^[0-9]+$'
    AND EXISTS (
        SELECT 1
        FROM public.orders o
        WHERE o.restaurant_id::text = split_part(name, '/', 1)
          AND o.id = CASE WHEN split_part(name, '/', 2) ~ '^[0-9]+$'
                          THEN split_part(name, '/', 2)::bigint ELSE -1 END
          AND (
              o.customer_user_id = (SELECT auth.uid())
              OR private.is_restaurant_owner(o.restaurant_id)
          )
    )
);

CREATE OR REPLACE FUNCTION public.get_bank_transfer_details(p_code text)
RETURNS TABLE (beneficiary_name text, iban text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
    IF (SELECT auth.uid()) IS NULL THEN
        RAISE EXCEPTION 'Sign in is required to view bank transfer details';
    END IF;

    RETURN QUERY
    SELECT b.beneficiary_name, b.iban
    FROM public.restaurant_join_codes c
    JOIN public.restaurants r ON r.id = c.restaurant_id AND r.status = 'active'
    JOIN public.restaurant_bank_accounts b ON b.restaurant_id = r.id
    WHERE c.join_code = upper(btrim(p_code))
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'This store has not configured a bank transfer account';
    END IF;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_bank_transfer_details(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_bank_transfer_details(text) TO authenticated;

CREATE OR REPLACE FUNCTION public.save_restaurant_bank_account(
    p_restaurant_id uuid,
    p_beneficiary_name text,
    p_iban text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_iban text := upper(regexp_replace(coalesce(p_iban, ''), '[[:space:]]', '', 'g'));
    v_remainder text;
    v_mod integer := 0;
    v_digit text;
    v_char text;
    v_index integer;
    v_number text;
BEGIN
    IF (SELECT auth.uid()) IS NULL
       OR NOT private.is_restaurant_owner(p_restaurant_id) THEN
        RAISE EXCEPTION 'Only this store owner can update its bank account';
    END IF;

    IF char_length(btrim(coalesce(p_beneficiary_name, ''))) NOT BETWEEN 2 AND 120 THEN
        RAISE EXCEPTION 'Enter the bank account beneficiary name';
    END IF;

    IF v_iban !~ '^[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}$' THEN
        RAISE EXCEPTION 'IBAN format is invalid';
    END IF;

    -- ISO 13616 MOD-97 checksum validation without assuming a particular bank.
    v_remainder := substr(v_iban, 5) || substr(v_iban, 1, 4);
    FOR v_index IN 1..char_length(v_remainder) LOOP
        v_char := substr(v_remainder, v_index, 1);
        IF v_char BETWEEN '0' AND '9' THEN
            v_number := v_char;
        ELSE
            v_number := (ascii(v_char) - 55)::text;
        END IF;
        FOR v_digit IN SELECT substr(v_number, digits.pos, 1) FROM generate_series(1, char_length(v_number)) AS digits(pos) LOOP
            v_mod := (v_mod * 10 + v_digit::integer) % 97;
        END LOOP;
    END LOOP;
    IF v_mod <> 1 THEN
        RAISE EXCEPTION 'IBAN checksum is invalid';
    END IF;

    INSERT INTO public.restaurant_bank_accounts
        (restaurant_id, beneficiary_name, iban, updated_by, updated_at)
    VALUES
        (p_restaurant_id, btrim(p_beneficiary_name), v_iban, (SELECT auth.uid()), now())
    ON CONFLICT (restaurant_id) DO UPDATE
       SET beneficiary_name = EXCLUDED.beneficiary_name,
           iban = EXCLUDED.iban,
           updated_by = EXCLUDED.updated_by,
           updated_at = now();
END;
$function$;
REVOKE ALL ON FUNCTION public.save_restaurant_bank_account(uuid, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.save_restaurant_bank_account(uuid, text, text) TO authenticated;

-- Lock payment state against direct REST edits. Only the reviewed RPC below
-- may change bank-transfer payment state.
CREATE OR REPLACE FUNCTION private.guard_bank_transfer_payment_state()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $function$
BEGIN
    IF (OLD.payment_method IS DISTINCT FROM NEW.payment_method
        OR OLD.payment_status IS DISTINCT FROM NEW.payment_status)
       AND current_setting('royal.bank_transfer_review', true) IS DISTINCT FROM 'on'
       AND NOT (
           current_setting('royal.atomic_checkout', true) = 'on'
           AND NEW.payment_method = 'cash'
           AND NEW.payment_status = 'unpaid'
       )
       THEN
        RAISE EXCEPTION 'Payment status can only be changed through the secure payment workflow';
    END IF;
    IF NEW.payment_method = 'bank_transfer'
       AND NEW.status = 'completed'
       AND NEW.payment_status IS DISTINCT FROM 'paid' THEN
        RAISE EXCEPTION 'A bank-transfer order cannot be completed before payment is verified';
    END IF;
    RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS guard_bank_transfer_payment_state ON public.orders;
CREATE TRIGGER guard_bank_transfer_payment_state
BEFORE UPDATE OF payment_method, payment_status, status ON public.orders
FOR EACH ROW EXECUTE FUNCTION private.guard_bank_transfer_payment_state();

-- Replace the current idempotent checkout RPC while preserving cash checkout.
CREATE OR REPLACE FUNCTION public.create_restaurant_order_with_payment_idempotent(
    p_idempotency_key uuid,
    p_code text,
    p_customer_name text,
    p_customer_phone text,
    p_delivery_address text,
    p_fulfillment_type text,
    p_items jsonb,
    p_payment_method text
)
RETURNS TABLE (order_number text, total_amount numeric, items jsonb)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_request_hash text;
    v_existing_hash text;
    v_order_number text;
    v_total_amount numeric(12,2);
    v_items jsonb;
    v_restaurant_id uuid;
    v_verified_phone text;
BEGIN
    IF p_idempotency_key IS NULL THEN RAISE EXCEPTION 'Idempotency key is required'; END IF;
    IF p_payment_method NOT IN ('cash', 'bank_transfer') THEN
        RAISE EXCEPTION 'Unsupported payment method';
    END IF;
    IF char_length(btrim(coalesce(p_code, ''))) NOT BETWEEN 1 AND 128 THEN
        RAISE EXCEPTION 'Invalid restaurant code';
    END IF;
    IF char_length(btrim(coalesce(p_customer_name, ''))) NOT BETWEEN 1 AND 120 THEN
        RAISE EXCEPTION 'Invalid customer name';
    END IF;
    IF char_length(btrim(coalesce(p_customer_phone, ''))) NOT BETWEEN 7 AND 40 THEN
        RAISE EXCEPTION 'A valid phone number is required';
    END IF;
    IF char_length(btrim(coalesce(p_delivery_address, ''))) > 500 THEN
        RAISE EXCEPTION 'Invalid address';
    END IF;
    IF p_fulfillment_type NOT IN ('داخل المحل', 'توصيل إلى المنزل') THEN
        RAISE EXCEPTION 'Invalid fulfillment type';
    END IF;
    IF p_payment_method = 'bank_transfer' THEN
        IF (SELECT auth.uid()) IS NULL THEN RAISE EXCEPTION 'Sign in is required for bank transfer'; END IF;
        SELECT regexp_replace(coalesce(u.phone, ''), '[^0-9]', '', 'g')
          INTO v_verified_phone
          FROM auth.users u
         WHERE u.id = (SELECT auth.uid())
           AND u.phone_confirmed_at IS NOT NULL;
        IF v_verified_phone IS NULL OR v_verified_phone = '' THEN
            RAISE EXCEPTION 'Verify your phone number on your account before bank transfer';
        END IF;
        IF v_verified_phone IS DISTINCT FROM regexp_replace(coalesce(p_customer_phone, ''), '[^0-9]', '', 'g') THEN
            RAISE EXCEPTION 'The phone number must match the verified phone on your account';
        END IF;
        IF nullif(btrim(coalesce(p_delivery_address, '')), '') IS NULL THEN
            RAISE EXCEPTION 'A complete address is required for bank transfer';
        END IF;
        SELECT r.id INTO v_restaurant_id
        FROM public.restaurant_join_codes c
        JOIN public.restaurants r ON r.id = c.restaurant_id AND r.status = 'active'
        JOIN public.restaurant_bank_accounts b ON b.restaurant_id = r.id
        WHERE c.join_code = upper(btrim(p_code))
        LIMIT 1;
        IF v_restaurant_id IS NULL THEN
            RAISE EXCEPTION 'The store has not configured a valid bank transfer account';
        END IF;
    ELSIF p_fulfillment_type = 'توصيل إلى المنزل'
       AND nullif(btrim(coalesce(p_delivery_address, '')), '') IS NULL THEN
        RAISE EXCEPTION 'Delivery address is required';
    END IF;
    IF jsonb_typeof(p_items) IS DISTINCT FROM 'array'
       OR jsonb_array_length(p_items) < 1 OR jsonb_array_length(p_items) > 100 THEN
        RAISE EXCEPTION 'Order items must be an array of 1 to 100 items';
    END IF;

    v_request_hash := md5(jsonb_build_object(
        'customer_user_id', coalesce((SELECT auth.uid())::text, 'anonymous'),
        'code', upper(btrim(p_code)),
        'customer_name', btrim(p_customer_name),
        'customer_phone', btrim(coalesce(p_customer_phone, '')),
        'delivery_address', btrim(coalesce(p_delivery_address, '')),
        'fulfillment_type', p_fulfillment_type,
        'payment_method', p_payment_method,
        'items', p_items
    )::text);

    PERFORM pg_advisory_xact_lock(hashtextextended(p_idempotency_key::text, 0));
    SELECT c.request_hash, c.order_number, c.total_amount, c.items
      INTO v_existing_hash, v_order_number, v_total_amount, v_items
      FROM private.checkout_idempotency c
     WHERE c.idempotency_key = p_idempotency_key;
    IF FOUND THEN
        IF v_existing_hash IS DISTINCT FROM v_request_hash THEN
            RAISE EXCEPTION 'Idempotency key was already used for a different checkout';
        END IF;
        RETURN QUERY SELECT v_order_number, v_total_amount, v_items;
        RETURN;
    END IF;

    PERFORM set_config('royal.atomic_checkout', 'on', true);
    SELECT x.order_number, x.total_amount, x.items
      INTO v_order_number, v_total_amount, v_items
      FROM private.create_restaurant_order_impl(
          p_code, p_customer_name, p_customer_phone,
          p_delivery_address, p_fulfillment_type, p_items
      ) x;
    IF v_order_number IS NULL OR v_total_amount IS NULL OR v_items IS NULL THEN
        RAISE EXCEPTION 'Checkout did not return a complete order';
    END IF;

    PERFORM set_config('royal.bank_transfer_review', 'on', true);
    UPDATE public.orders
       SET payment_method = p_payment_method,
           payment_status = CASE WHEN p_payment_method = 'bank_transfer'
                                 THEN 'awaiting_receipt' ELSE 'unpaid' END
     WHERE order_number = v_order_number;
    IF NOT FOUND THEN RAISE EXCEPTION 'Created order could not be finalized'; END IF;

    INSERT INTO private.checkout_idempotency
        (idempotency_key, request_hash, order_number, total_amount, items)
    VALUES (p_idempotency_key, v_request_hash, v_order_number, v_total_amount, v_items);
    RETURN QUERY SELECT v_order_number, v_total_amount, v_items;
END;
$function$;
REVOKE ALL ON FUNCTION public.create_restaurant_order_with_payment_idempotent(
    uuid, text, text, text, text, text, jsonb, text
) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_restaurant_order_with_payment_idempotent(
    uuid, text, text, text, text, text, jsonb, text
) TO anon, authenticated;

CREATE OR REPLACE FUNCTION public.register_bank_transfer_receipt(
    p_order_number text,
    p_storage_path text,
    p_mime_type text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_order public.orders%ROWTYPE;
    v_expected_prefix text;
BEGIN
    IF (SELECT auth.uid()) IS NULL THEN RAISE EXCEPTION 'Sign in is required'; END IF;
    IF p_mime_type NOT IN ('image/jpeg', 'image/png', 'image/webp') THEN
        RAISE EXCEPTION 'Only JPEG, PNG or WebP receipt images are accepted';
    END IF;
    SELECT * INTO v_order FROM public.orders
    WHERE order_number = p_order_number
      AND customer_user_id = (SELECT auth.uid())
      AND payment_method = 'bank_transfer'
    FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Order not found for this customer'; END IF;
    IF v_order.payment_status NOT IN ('awaiting_receipt', 'failed') THEN
        RAISE EXCEPTION 'A receipt is already submitted or payment is already reviewed';
    END IF;
    v_expected_prefix := v_order.restaurant_id::text || '/' ||
                         v_order.id::text || '/' || (SELECT auth.uid())::text || '/';
    IF p_storage_path NOT LIKE v_expected_prefix || '%' OR
       position('..' in p_storage_path) > 0 THEN
        RAISE EXCEPTION 'Receipt path does not match this order';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM storage.objects so
        WHERE so.bucket_id = 'bank-transfer-receipts'
          AND so.name = p_storage_path
          AND so.owner_id = (SELECT auth.uid())::text
    ) THEN
        RAISE EXCEPTION 'Receipt upload was not found in private storage';
    END IF;

    INSERT INTO public.bank_transfer_receipts
        (order_id, restaurant_id, customer_user_id, storage_path, mime_type, status)
    VALUES
        (v_order.id, v_order.restaurant_id, (SELECT auth.uid()), p_storage_path, p_mime_type, 'pending_review')
    ON CONFLICT (order_id) DO UPDATE
       SET storage_path = EXCLUDED.storage_path,
           mime_type = EXCLUDED.mime_type,
           status = 'pending_review',
           submitted_at = now(),
           reviewed_at = NULL,
           reviewed_by = NULL,
           review_note = NULL
     WHERE public.bank_transfer_receipts.status = 'rejected';

    PERFORM set_config('royal.bank_transfer_review', 'on', true);
    UPDATE public.orders SET payment_status = 'pending_review' WHERE id = v_order.id;
    INSERT INTO public.bank_transfer_audit(order_id, restaurant_id, actor_user_id, action)
    VALUES (v_order.id, v_order.restaurant_id, (SELECT auth.uid()), 'receipt_submitted');
END;
$function$;
REVOKE ALL ON FUNCTION public.register_bank_transfer_receipt(text, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.register_bank_transfer_receipt(text, text, text) TO authenticated;

CREATE OR REPLACE FUNCTION public.review_bank_transfer_receipt(
    p_order_id bigint,
    p_approve boolean,
    p_note text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_receipt public.bank_transfer_receipts%ROWTYPE;
BEGIN
    SELECT * INTO v_receipt
    FROM public.bank_transfer_receipts
    WHERE order_id = p_order_id
    FOR UPDATE;
    IF NOT FOUND OR NOT private.is_restaurant_owner(v_receipt.restaurant_id) THEN
        RAISE EXCEPTION 'Receipt not found for a store owned by this account';
    END IF;
    IF v_receipt.status <> 'pending_review' THEN
        RAISE EXCEPTION 'This receipt has already been reviewed';
    END IF;
    PERFORM set_config('royal.bank_transfer_review', 'on', true);
    UPDATE public.bank_transfer_receipts
       SET status = CASE WHEN p_approve THEN 'approved' ELSE 'rejected' END,
           reviewed_at = now(),
           reviewed_by = (SELECT auth.uid()),
           review_note = left(coalesce(p_note, ''), 500)
     WHERE id = v_receipt.id;
    UPDATE public.orders
       SET payment_status = CASE WHEN p_approve THEN 'paid' ELSE 'failed' END
     WHERE id = p_order_id AND restaurant_id = v_receipt.restaurant_id;
    INSERT INTO public.bank_transfer_audit(order_id, restaurant_id, actor_user_id, action, note)
    VALUES (
        p_order_id, v_receipt.restaurant_id, (SELECT auth.uid()),
        CASE WHEN p_approve THEN 'receipt_approved' ELSE 'receipt_rejected' END,
        left(coalesce(p_note, ''), 500)
    );
END;
$function$;
REVOKE ALL ON FUNCTION public.review_bank_transfer_receipt(bigint, boolean, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.review_bank_transfer_receipt(bigint, boolean, text) TO authenticated;
