-- Customers load products through this function, so it must return the
-- product fields the owner edits: description, availability, stock, new badge
-- and discount. The order function enforces the same rules on the server.

drop function if exists public.get_restaurant_products(text);

create function public.get_restaurant_products(p_code text)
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
    select p.id, p.name, p.category, p.price, p.image_url,
           p.description, p.availability_status, p.stock_quantity,
           p.new_badge_until_ms, p.discount_enabled, p.discount_percent
    from public.restaurants r
    join public.restaurant_join_codes c on c.restaurant_id = r.id
    join public.products p on p.restaurant_id = r.id
    where c.join_code = upper(btrim(coalesce(p_code, '')))
      and r.status = 'active'
    order by p.id asc;
$function$;

revoke all on function public.get_restaurant_products(text) from public, anon, authenticated;
grant execute on function public.get_restaurant_products(text) to anon, authenticated;
