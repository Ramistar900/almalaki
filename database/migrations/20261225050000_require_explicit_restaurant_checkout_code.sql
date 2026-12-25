-- Fail closed for tenant-aware checkout RPCs when a store code is missing.
-- The legacy direct-table compatibility path remains separate and unchanged.
CREATE OR REPLACE FUNCTION public.create_restaurant_order(
    p_code text,
    p_customer_name text,
    p_customer_phone text,
    p_delivery_address text,
    p_fulfillment_type text,
    p_items jsonb
)
RETURNS TABLE(order_number text, total_amount numeric, items jsonb)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF pg_catalog.nullif(pg_catalog.btrim(coalesce(p_code, '')), '') IS NULL THEN
        RAISE EXCEPTION 'Invalid or inactive restaurant code';
    END IF;

    PERFORM pg_catalog.set_config('royal.atomic_checkout', 'on', true);

    RETURN QUERY
    SELECT *
      FROM private.create_restaurant_order_impl(
          p_code,
          p_customer_name,
          p_customer_phone,
          p_delivery_address,
          p_fulfillment_type,
          p_items
      );
END;
$function$;

CREATE OR REPLACE FUNCTION public.create_restaurant_order_with_payment(
    p_code text,
    p_customer_name text,
    p_customer_phone text,
    p_delivery_address text,
    p_fulfillment_type text,
    p_items jsonb,
    p_payment_method text
)
RETURNS TABLE(order_number text, total_amount numeric, items jsonb)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_result record;
BEGIN
    IF pg_catalog.nullif(pg_catalog.btrim(coalesce(p_code, '')), '') IS NULL THEN
        RAISE EXCEPTION 'Invalid or inactive restaurant code';
    END IF;

    IF p_payment_method IS DISTINCT FROM 'cash' THEN
        RAISE EXCEPTION 'Online payment is not enabled yet';
    END IF;

    PERFORM pg_catalog.set_config('royal.atomic_checkout', 'on', true);

    FOR v_result IN
        SELECT *
          FROM private.create_restaurant_order_impl(
              p_code,
              p_customer_name,
              p_customer_phone,
              p_delivery_address,
              p_fulfillment_type,
              p_items
          )
    LOOP
        UPDATE public.orders
           SET payment_method = 'cash',
               payment_status = 'unpaid'
         WHERE public.orders.order_number = v_result.order_number;

        order_number := v_result.order_number;
        total_amount := v_result.total_amount;
        items := v_result.items;
        RETURN NEXT;
    END LOOP;
END;
$function$;
