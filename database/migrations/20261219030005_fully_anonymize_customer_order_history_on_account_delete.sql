create or replace function private.anonymize_customer_reservations_before_auth_user_delete()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_order_ids bigint[];
begin
    -- Collect live and already-archived order IDs belonging to this Auth user.
    select coalesce(array_agg(order_id), '{}'::bigint[])
      into v_order_ids
      from (
          select o.id as order_id
            from public.orders o
           where o.customer_user_id = old.id
          union
          select a.original_order_id as order_id
            from public.orders_archive a
           where a.order_data ->> 'customer_user_id' = old.id::text
      ) owned_orders;

    -- Preserve operational/financial order rows while removing customer PII.
    update public.orders
       set customer_user_id = null,
           customer_name = null,
           customer_phone = null,
           delivery_address = null
     where customer_user_id = old.id;

    -- Completed-sale snapshots are retained, but their customer contact fields are erased.
    update public.sales_records
       set customer_name = null,
           customer_phone = null,
           delivery_address = null
     where order_id = any(v_order_ids);

    -- Keep archive rows and their accounting/item data, but remove direct and JSON PII.
    update public.orders_archive
       set customer_name = null,
           customer_phone = null,
           delivery_address = null,
           order_data = coalesce(order_data, '{}'::jsonb)
               - array['customer_name','customer_phone','delivery_address','customer_user_id']
     where original_order_id = any(v_order_ids)
        or order_data ->> 'customer_user_id' = old.id::text;

    -- Retain reservation time, party size, status and owner notes only.
    update public.restaurant_reservations
       set customer_user_id = null,
           customer_name = 'عميل محذوف',
           customer_phone = '00000',
           customer_note = ''
     where customer_user_id = old.id;

    return old;
end;
$function$;

revoke all on function private.anonymize_customer_reservations_before_auth_user_delete()
from public, anon, authenticated;