-- A reservation remains operational after its customer account is deleted.
-- NULL is used for erased personal fields; NULL is permitted only after detachment.
alter table public.restaurant_reservations
  alter column customer_name drop not null,
  alter column customer_phone drop not null,
  alter column customer_note drop not null;

alter table public.restaurant_reservations
  drop constraint if exists restaurant_reservations_customer_name_check,
  drop constraint if exists restaurant_reservations_customer_phone_check;

alter table public.restaurant_reservations
  add constraint restaurant_reservations_customer_name_check
    check (
      customer_name is null
      or char_length(btrim(customer_name)) between 2 and 100
    ),
  add constraint restaurant_reservations_customer_name_null_only_when_detached
    check (customer_name is not null or customer_user_id is null),
  add constraint restaurant_reservations_customer_phone_check
    check (
      customer_phone is null
      or char_length(btrim(customer_phone)) between 5 and 30
    ),
  add constraint restaurant_reservations_customer_phone_null_only_when_detached
    check (customer_phone is not null or customer_user_id is null),
  add constraint restaurant_reservations_customer_note_null_only_when_detached
    check (customer_note is not null or customer_user_id is null);

create or replace function private.anonymize_customer_reservations_before_auth_user_delete()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_order_ids bigint[];
begin
    -- Capture both live orders and archived orders before deleting the Auth identity.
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

    -- Keep the store's order/accounting history, but erase customer-identifying fields.
    update public.orders
       set customer_user_id = null,
           customer_name = null,
           customer_phone = null,
           delivery_address = null
     where customer_user_id = old.id;

    update public.sales_records
       set customer_name = null,
           customer_phone = null,
           delivery_address = null
     where order_id = any(v_order_ids);

    update public.orders_archive
       set customer_name = null,
           customer_phone = null,
           delivery_address = null,
           order_data = coalesce(order_data, '{}'::jsonb)
             - array[
                 'customer_name',
                 'customer_phone',
                 'delivery_address',
                 'customer_user_id',
                 'customer_note'
               ]
     where original_order_id = any(v_order_ids)
        or order_data ->> 'customer_user_id' = old.id::text;

    -- Preserve the reservation record and owner notes; remove customer identity/contact/note.
    update public.restaurant_reservations
       set customer_user_id = null,
           customer_name = null,
           customer_phone = null,
           customer_note = null
     where customer_user_id = old.id;

    return old;
end;
$function$;

revoke all on function private.anonymize_customer_reservations_before_auth_user_delete()
from public, anon, authenticated;