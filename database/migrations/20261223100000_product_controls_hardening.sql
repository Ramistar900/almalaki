-- Hardening carried over from PR #93 after the product controls work on main.
-- 1. Limited availability must have a stock quantity. NOT VALID keeps existing
--    rows from blocking the migration; new and updated rows are always checked.
-- 2. The customer menu RPC ignores empty join codes and returns an empty
--    description instead of null. Its signature and grants are unchanged.

do $constraints$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.products'::regclass
          and conname = 'products_limited_requires_stock_check'
    ) then
        alter table public.products
            add constraint products_limited_requires_stock_check
            check (availability_status <> 'limited' or stock_quantity is not null)
            not valid;
    end if;
end;
$constraints$;

create or replace function public.get_restaurant_products(p_code text)
returns table (
    id bigint,
    name text,
    category text,
    price numeric,
    image_url text,
    description text,
    availability_status text,
    stock_quantity integer,
    new_badge_until_ms bigint,
    discount_enabled boolean,
    discount_percent integer
)
language sql
stable
security definer
set search_path = ''
as $function$
  select
    p.id,
    p.name,
    p.category,
    p.price,
    p.image_url,
    coalesce(p.description, ''),
    p.availability_status,
    p.stock_quantity,
    p.new_badge_until_ms,
    p.discount_enabled,
    p.discount_percent
  from public.restaurants r
  join public.restaurant_join_codes c on c.restaurant_id = r.id
  join public.products p on p.restaurant_id = r.id
  where c.join_code = upper(btrim(coalesce(p_code, '')))
    and btrim(coalesce(p_code, '')) <> ''
    and r.status = 'active'
  order by p.id asc;
$function$;
