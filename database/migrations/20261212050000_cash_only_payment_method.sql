-- The app no longer offers electronic payment; enforce the same contract in SQL.
-- Preserve existing rows. Stop instead of rewriting any historical non-cash record.
DO $cash_only_payment_method$
BEGIN
    IF EXISTS (
        SELECT 1
          FROM public.orders
         WHERE payment_method IS DISTINCT FROM 'cash'
    ) THEN
        RAISE EXCEPTION
            'Cannot enforce cash-only checkout while non-cash orders exist';
    END IF;

    ALTER TABLE public.orders
        DROP CONSTRAINT IF EXISTS orders_payment_method_check;

    ALTER TABLE public.orders
        DROP CONSTRAINT IF EXISTS orders_payment_method_cash_only_check;

    ALTER TABLE public.orders
        ADD CONSTRAINT orders_payment_method_cash_only_check
        CHECK (payment_method = 'cash');
END;
$cash_only_payment_method$;
