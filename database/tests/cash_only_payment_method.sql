-- Execute only in the isolated local Supabase integration database.
-- This regression protects the cash-only payment contract without touching production data.
-- Confirms that the database rejects the retired online payment method while
-- retaining cash invoice collection status (unpaid -> paid).
BEGIN;

DO $cash_only_payment_method_test$
DECLARE
    v_restaurant_id uuid := gen_random_uuid();
    v_order_id bigint;
    v_rejected boolean := false;
BEGIN
    INSERT INTO public.restaurants (id, name, status)
    VALUES (v_restaurant_id, 'Cash-only constraint test', 'active');

    INSERT INTO public.orders (
        restaurant_id,
        order_number,
        fulfillment_type,
        total_amount,
        payment_method,
        payment_status
    ) VALUES (
        v_restaurant_id,
        'TST-CASH-ONLY-CONSTRAINT',
        'داخل المحل',
        1.00,
        'cash',
        'unpaid'
    )
    RETURNING id INTO v_order_id;

    BEGIN
        UPDATE public.orders
           SET payment_method = 'online'
         WHERE id = v_order_id;
    EXCEPTION
        WHEN check_violation THEN
            v_rejected := true;
    END;

    IF NOT v_rejected THEN
        RAISE EXCEPTION 'Database accepted the retired online payment method';
    END IF;

    IF NOT EXISTS (
        SELECT 1
          FROM public.orders
         WHERE id = v_order_id
           AND payment_method = 'cash'
           AND payment_status = 'unpaid'
    ) THEN
        RAISE EXCEPTION 'Cash order tracking changed unexpectedly';
    END IF;

    UPDATE public.orders
       SET payment_status = 'paid'
     WHERE id = v_order_id;

    IF NOT EXISTS (
        SELECT 1
          FROM public.orders
         WHERE id = v_order_id
           AND payment_method = 'cash'
           AND payment_status = 'paid'
    ) THEN
        RAISE EXCEPTION 'Cash invoice could not be marked paid';
    END IF;
END;
$cash_only_payment_method_test$;

ROLLBACK;
