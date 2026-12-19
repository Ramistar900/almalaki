-- Integration regression: deleting a customer preserves store records and erases customer PII.
-- Runs inside a transaction and rolls back all synthetic Auth/app rows.
begin;

do $test$
declare
  v_user_id uuid := 'f1000000-0000-4000-8000-000000000001';
  v_restaurant_id uuid := 'f2000000-0000-4000-8000-000000000001';
  v_live_order_id bigint;
  v_archived_order_id bigint := 990000001;
  v_reservation_id bigint;
  v_guest_reservation_id bigint;
  v_row record;
begin
  insert into auth.users (
    id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at
  ) values (
    v_user_id, 'authenticated', 'authenticated',
    'account-delete-regression@example.invalid', '',
    now(), '{}'::jsonb, '{}'::jsonb, now(), now()
  );

  insert into public.restaurants (id, name, status)
  values (v_restaurant_id, 'Account deletion regression', 'active');

  insert into public.customer_profiles (
    user_id, full_name, phone, address, fulfillment_type
  ) values (
    v_user_id, 'Test Customer', '+905550001122', 'Private address', 'داخل المحل'
  );

  insert into public.customer_restaurants (user_id, restaurant_id)
  values (v_user_id, v_restaurant_id);

  insert into public.user_devices (user_id, device_id, platform)
  values (v_user_id, 'f3000000-0000-4000-8000-000000000001', 'android');

  insert into public.orders (
    order_number, customer_name, customer_phone, delivery_address,
    fulfillment_type, total_amount, status, restaurant_id, customer_user_id,
    payment_method, payment_status
  ) values (
    'DELETE-TEST-LIVE', 'Test Customer', '+905550001122', 'Private address',
    'توصيل إلى المنزل', 125.50, 'completed', v_restaurant_id, v_user_id,
    'cash', 'paid'
  ) returning id into v_live_order_id;

  insert into public.order_items (
    order_id, product_name, unit_price, quantity, item_total, restaurant_id
  ) values (
    v_live_order_id, 'Preserved product', 25.10, 5, 125.50, v_restaurant_id
  );

  -- The sales ledger FK requires every archived original_order_id to remain
  -- represented in orders. Model the pre-archive order row so the FK is valid
  -- and the deletion trigger can anonymize its linked sales snapshot.
  insert into public.orders (
    id, order_number, customer_name, customer_phone, delivery_address,
    fulfillment_type, total_amount, status, restaurant_id, customer_user_id,
    payment_method, payment_status
  ) values (
    v_archived_order_id, 'DELETE-TEST-ARCHIVE', 'Test Customer',
    '+905550001122', 'Private address', 'توصيل إلى المنزل', 80.00,
    'completed', v_restaurant_id, v_user_id, 'cash', 'paid'
  );

  insert into public.orders_archive (
    original_order_id, order_number, customer_name, customer_phone,
    delivery_address, fulfillment_type, total_amount, status,
    original_created_at, order_data, order_items, restaurant_id
  ) values (
    v_archived_order_id, 'DELETE-TEST-ARCHIVE', 'Test Customer',
    '+905550001122', 'Private address', 'توصيل إلى المنزل', 80.00,
    'archived', now(),
    jsonb_build_object(
      'id', v_archived_order_id,
      'customer_user_id', v_user_id::text,
      'customer_name', 'Test Customer',
      'customer_phone', '+905550001122',
      'delivery_address', 'Private address',
      'customer_note', 'Private note',
      'status', 'archived',
      'total_amount', 80.00
    ),
    '[{"product_name":"Archived product","quantity":2}]'::jsonb,
    v_restaurant_id
  );

  insert into public.sales_records (
    order_number, order_id, customer_name, customer_phone,
    fulfillment_type, delivery_address, total_amount, restaurant_id
  ) values
    ('DELETE-TEST-LIVE', v_live_order_id, 'Test Customer', '+905550001122',
     'توصيل إلى المنزل', 'Private address', 125.50, v_restaurant_id),
    ('DELETE-TEST-ARCHIVE', v_archived_order_id, 'Test Customer', '+905550001122',
     'توصيل إلى المنزل', 'Private address', 80.00, v_restaurant_id);

  insert into public.restaurant_reservations (
    restaurant_id, customer_user_id, customer_name, customer_phone,
    reservation_at, party_size, customer_note, status, owner_note
  ) values (
    v_restaurant_id, v_user_id, 'Test Customer', '+905550001122',
    now() + interval '1 day', 4, 'Private reservation note', 'confirmed',
    'Owner accounting note must remain'
  ) returning id into v_reservation_id;

  -- A guest reservation with no Auth link must remain untouched.
  insert into public.restaurant_reservations (
    restaurant_id, customer_user_id, customer_name, customer_phone,
    reservation_at, party_size, customer_note, status, owner_note
  ) values (
    v_restaurant_id, null, 'Guest Customer', '+905550009999',
    now() + interval '2 days', 2, 'Guest note', 'pending', 'Guest owner note'
  ) returning id into v_guest_reservation_id;

  delete from auth.users where id = v_user_id;

  if exists (select 1 from auth.users where id = v_user_id) then
    raise exception 'Auth user still exists after deletion';
  end if;
  if exists (select 1 from public.customer_profiles where user_id = v_user_id) then
    raise exception 'Customer profile was not cascaded';
  end if;
  if exists (select 1 from public.user_devices where user_id = v_user_id) then
    raise exception 'User device rows were not cascaded';
  end if;
  if exists (select 1 from public.customer_restaurants where user_id = v_user_id) then
    raise exception 'Customer restaurant links were not cascaded';
  end if;

  select * into v_row from public.orders where id = v_live_order_id;
  if not found or v_row.customer_user_id is not null
     or v_row.customer_name is not null
     or v_row.customer_phone is not null
     or v_row.delivery_address is not null
     or v_row.total_amount <> 125.50
     or v_row.status <> 'completed' then
    raise exception 'Live order was not correctly anonymized/preserved: found=%, customer_user_id=%, customer_name=%, customer_phone=%, delivery_address=%, total_amount=%, status=%',
      found, v_row.customer_user_id, v_row.customer_name, v_row.customer_phone,
      v_row.delivery_address, v_row.total_amount, v_row.status;
  end if;

  if not exists (
    select 1 from public.order_items
    where order_id = v_live_order_id and product_name = 'Preserved product'
      and quantity = 5 and item_total = 125.50
  ) then
    raise exception 'Order items were not preserved';
  end if;

  select * into v_row from public.orders_archive
   where original_order_id = v_archived_order_id;
  if not found or v_row.customer_name is not null
     or v_row.customer_phone is not null
     or v_row.delivery_address is not null
     or v_row.order_data ?| array[
       'customer_user_id','customer_name','customer_phone',
       'delivery_address','customer_note'
     ]
     or v_row.total_amount <> 80.00
     or v_row.order_items is null then
    raise exception 'Archived order was not correctly anonymized/preserved';
  end if;

  if exists (
    select 1 from public.sales_records
    where order_id in (v_live_order_id, v_archived_order_id)
      and (customer_name is not null or customer_phone is not null
           or delivery_address is not null)
  ) then
    raise exception 'Sales snapshots still contain customer PII';
  end if;
  if (select count(*) from public.sales_records
      where order_id in (v_live_order_id, v_archived_order_id)) <> 2 then
    raise exception 'Sales records were not preserved';
  end if;

  select * into v_row from public.restaurant_reservations
   where id = v_reservation_id;
  if not found or v_row.customer_user_id is not null
     or v_row.customer_name is not null
     or v_row.customer_phone is not null
     or v_row.customer_note is not null
     or v_row.party_size <> 4
     or v_row.status <> 'confirmed'
     or v_row.owner_note <> 'Owner accounting note must remain' then
    raise exception 'Reservation was not anonymized while preserving owner data';
  end if;

  select * into v_row from public.restaurant_reservations
   where id = v_guest_reservation_id;
  if not found or v_row.customer_name <> 'Guest Customer'
     or v_row.customer_phone <> '+905550009999'
     or v_row.customer_note <> 'Guest note' then
    raise exception 'Unlinked guest reservation was unexpectedly modified';
  end if;
end;
$test$;

rollback;
