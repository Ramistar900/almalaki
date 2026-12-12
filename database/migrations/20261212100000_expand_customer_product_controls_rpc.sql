-- Product controls used by owner editing, the public customer menu and checkout.
alter table public.products
    add column if not exists availability_status text not null default 'available',
    add column if not exists stock_quantity integer,
    add column if not exists new_badge_until_ms bigint,
    add column if not exists discount_enabled boolean not null default false,
    add column if not exists discount_percent integer not null default 0;

update public.products set description = '' where description is null;
alter table public.products
    alter column description set default '',
    alter column description set not null;

do $constraints$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.products'::regclass
          and conname = 'products_availability_status_check'
    ) then
        alter table public.products
            add constraint products_availability_status_check
            check (availability_status in ('available', 'limited', 'unavailable'));
    end if;
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.products'::regclass
          and conname = 'products_stock_quantity_check'
    ) then
        alter table public.products
            add constraint products_stock_quantity_check
            check (stock_quantity is null or stock_quantity >= 0);
    end if;
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.products'::regclass
          and conname = 'products_discount_percent_check'
    ) then
        alter table public.products
            add constraint products_discount_percent_check
            check (discount_percent between 0 and 90);
    end if;
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.products'::regclass
          and conname = 'products_limited_requires_stock_check'
    ) then
        alter table public.products
            add constraint products_limited_requires_stock_check
            check (availability_status <> 'limited' or stock_quantity is not null);
    end if;
end;
$constraints$;

-- Extend the public customer menu RPC with the server-managed product controls.
-- The tenant join-code predicate remains the only public lookup path.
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
    discount_percent numeric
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

revoke all on function public.get_restaurant_products(text) from public, anon, authenticated;
grant execute on function public.get_restaurant_products(text) to anon, authenticated;
