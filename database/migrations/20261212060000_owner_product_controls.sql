-- Owner product controls: description, availability, stock, new badge, discount.
-- The order implementation is redefined so the server enforces availability,
-- stock and discounted prices (the client cannot change them).

alter table public.products
    add column if not exists description text not null default '',
    add column if not exists availability_status text not null default 'available',
    add column if not exists stock_quantity integer,
    add column if not exists new_badge_until_ms bigint,
    add column if not exists discount_enabled boolean not null default false,
    add column if not exists discount_percent integer not null default 0;

alter table public.products
    drop constraint if exists products_availability_status_check,
    add constraint products_availability_status_check
        check (availability_status in ('available', 'limited', 'unavailable')),
    drop constraint if exists products_stock_quantity_check,
    add constraint products_stock_quantity_check
        check (stock_quantity is null or stock_quantity >= 0),
    drop constraint if exists products_discount_percent_check,
    add constraint products_discount_percent_check
        check (discount_percent between 0 and 90);

create or replace function private.create_restaurant_order_impl(
    p_code text,
    p_customer_name text,
    p_customer_phone text,
    p_delivery_address text,
    p_fulfillment_type text,
    p_items jsonb
)
returns table(order_number text, total_amount numeric, items jsonb)
language plpgsql
security definer
set search_path to ''
as $function$
declare
    v_restaurant_id uuid;
    v_order_id bigint;
    v_order_number text;
    v_total_amount numeric(12,2);
    v_item_count integer;
    v_valid_item_count integer;
begin
    if p_fulfillment_type not in ('داخل المحل', 'توصيل إلى المنزل') then
        raise exception 'Invalid fulfillment type';
    end if;

    if p_fulfillment_type = 'توصيل إلى المنزل'
       and nullif(btrim(coalesce(p_delivery_address, '')), '') is null then
        raise exception 'Delivery address is required';
    end if;

    if jsonb_typeof(p_items) is distinct from 'array'
       or jsonb_array_length(p_items) < 1
       or jsonb_array_length(p_items) > 100 then
        raise exception 'Order must contain between 1 and 100 items';
    end if;

    if nullif(btrim(coalesce(p_code, '')), '') is null then
        v_restaurant_id := private.legacy_restaurant_id();

        if v_restaurant_id is null
           or not exists (
               select 1
               from public.restaurants r
               where r.id = v_restaurant_id
                 and r.status = 'active'
           ) then
            raise exception 'Default restaurant is unavailable';
        end if;
    else
        select r.id
          into v_restaurant_id
          from public.restaurants r
          join public.restaurant_join_codes c on c.restaurant_id = r.id
         where c.join_code = upper(btrim(p_code))
           and r.status = 'active'
         limit 1
         for share of r;

        if v_restaurant_id is null then
            raise exception 'Invalid or inactive restaurant code';
        end if;
    end if;

    if exists (
        select 1
          from jsonb_array_elements(p_items) as x(value)
         where jsonb_typeof(x.value) <> 'object'
            or not (x.value ? 'product_id')
            or not (x.value ? 'quantity')
            or coalesce((x.value->>'product_id')::bigint, 0) <= 0
            or coalesce((x.value->>'quantity')::integer, 0) <= 0
            or coalesce((x.value->>'quantity')::integer, 0) > 1000
    ) then
        raise exception 'Invalid product ID or quantity';
    end if;

    if exists (
        select 1
          from jsonb_array_elements(p_items) as x(value)
         group by (x.value->>'product_id')::bigint
        having count(*) > 1
    ) then
        raise exception 'Duplicate product IDs are not allowed';
    end if;

    select count(*) into v_item_count
      from jsonb_array_elements(p_items);

    select count(*)
      into v_valid_item_count
      from jsonb_array_elements(p_items) as x(value)
      join public.products p
        on p.id = (x.value->>'product_id')::bigint
       and p.restaurant_id = v_restaurant_id;

    if v_valid_item_count <> v_item_count then
        raise exception 'One or more products do not belong to this restaurant';
    end if;

    -- Lock the products so stock checks and decrements cannot race.
    perform p.id
      from public.products p
      join jsonb_array_elements(p_items) as x(value)
        on p.id = (x.value->>'product_id')::bigint
     where p.restaurant_id = v_restaurant_id
     for update of p;

    if exists (
        select 1
          from jsonb_array_elements(p_items) as x(value)
          join public.products p
            on p.id = (x.value->>'product_id')::bigint
           and p.restaurant_id = v_restaurant_id
         where p.availability_status = 'unavailable'
            or (p.stock_quantity is not null
                and p.stock_quantity < (x.value->>'quantity')::integer)
    ) then
        raise exception 'One or more products are unavailable or out of stock';
    end if;

    select coalesce(sum(
               case when p.discount_enabled
                    then round(p.price * (100 - p.discount_percent) / 100.0, 2)
                    else p.price
               end * (x.value->>'quantity')::integer), 0)
      into v_total_amount
      from jsonb_array_elements(p_items) as x(value)
      join public.products p
        on p.id = (x.value->>'product_id')::bigint
       and p.restaurant_id = v_restaurant_id;

    if v_total_amount <= 0 then
        raise exception 'Order total must be positive';
    end if;

    v_order_number :=
        'RC-' ||
        to_char(clock_timestamp(), 'YYYYMMDDHH24MISSMS') ||
        '-' ||
        upper(substr(replace(gen_random_uuid()::text, '-', ''), 1, 6));

    insert into public.orders (
        restaurant_id,
        customer_user_id,
        order_number,
        customer_name,
        customer_phone,
        delivery_address,
        fulfillment_type,
        total_amount,
        status
    )
    values (
        v_restaurant_id,
        (select auth.uid()),
        v_order_number,
        nullif(btrim(coalesce(p_customer_name, '')), ''),
        nullif(btrim(coalesce(p_customer_phone, '')), ''),
        nullif(btrim(coalesce(p_delivery_address, '')), ''),
        p_fulfillment_type,
        v_total_amount,
        'new'
    )
    returning id into v_order_id;

    insert into public.order_items (
        order_id, restaurant_id, product_id, product_name,
        unit_price, quantity, item_total
    )
    select
        v_order_id, v_restaurant_id, p.id, p.name,
        unit.price,
        (x.value->>'quantity')::integer,
        unit.price * (x.value->>'quantity')::integer
    from jsonb_array_elements(p_items) as x(value)
    join public.products p
      on p.id = (x.value->>'product_id')::bigint
     and p.restaurant_id = v_restaurant_id
    cross join lateral (
        select case when p.discount_enabled
                    then round(p.price * (100 - p.discount_percent) / 100.0, 2)
                    else p.price
               end as price
    ) unit
    order by p.id;

    update public.products p
       set stock_quantity = p.stock_quantity - (x.value->>'quantity')::integer,
           availability_status = case
               when p.stock_quantity - (x.value->>'quantity')::integer <= 0
                   then 'unavailable'
               else p.availability_status
           end
      from jsonb_array_elements(p_items) as x(value)
     where p.id = (x.value->>'product_id')::bigint
       and p.restaurant_id = v_restaurant_id
       and p.stock_quantity is not null;

    return query
    select
        v_order_number,
        v_total_amount,
        coalesce(
            (
                select jsonb_agg(
                    jsonb_build_object(
                        'name', oi.product_name,
                        'quantity', oi.quantity,
                        'unit_price', oi.unit_price,
                        'item_total', oi.item_total
                    ) order by oi.id
                )
                from public.order_items oi
                where oi.order_id = v_order_id
                  and oi.restaurant_id = v_restaurant_id
            ),
            '[]'::jsonb
        );
end;
$function$;
