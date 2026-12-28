-- Product gallery: up to five images per product.
-- The first image (sort_order 0) mirrors products.image_url for backward compatibility.
-- Owners manage rows through RLS (session-bound owner check); customers read through
-- a join-code gated security definer function, never directly.

create table if not exists public.product_images (
    id uuid primary key default gen_random_uuid(),
    product_id bigint not null references public.products(id) on delete cascade,
    restaurant_id uuid not null references public.restaurants(id) on delete cascade,
    image_url text not null,
    sort_order smallint not null,
    created_at timestamptz not null default now(),
    constraint product_images_sort_range check (sort_order between 0 and 4),
    constraint product_images_unique_slot unique (product_id, sort_order),
    constraint product_images_url_not_blank check (btrim(image_url) <> '')
);

create index if not exists product_images_restaurant_idx
    on public.product_images (restaurant_id);

alter table public.product_images enable row level security;

revoke all on public.product_images from anon;
grant select, insert, delete on public.product_images to authenticated;

drop policy if exists "Owners read product images" on public.product_images;
create policy "Owners read product images"
on public.product_images
for select
to authenticated
using (private.is_restaurant_owner(restaurant_id));

drop policy if exists "Owners insert product images" on public.product_images;
create policy "Owners insert product images"
on public.product_images
for insert
to authenticated
with check (
    private.is_restaurant_owner(restaurant_id)
    and exists (
        select 1
          from public.products p
         where p.id = product_images.product_id
           and p.restaurant_id = product_images.restaurant_id
    )
);

drop policy if exists "Owners delete product images" on public.product_images;
create policy "Owners delete product images"
on public.product_images
for delete
to authenticated
using (private.is_restaurant_owner(restaurant_id));

-- Backfill: every existing single image becomes gallery slot 0.
insert into public.product_images (product_id, restaurant_id, image_url, sort_order)
select p.id, p.restaurant_id, btrim(p.image_url), 0
  from public.products p
 where coalesce(btrim(p.image_url), '') <> ''
on conflict (product_id, sort_order) do nothing;

create or replace function public.get_restaurant_product_images(p_code text)
returns table (
    product_id bigint,
    image_url text,
    sort_order smallint
)
language sql
stable
security definer
set search_path = ''
as $function$
  select pi.product_id, pi.image_url, pi.sort_order
  from public.restaurants r
  join public.restaurant_join_codes c on c.restaurant_id = r.id
  join public.product_images pi on pi.restaurant_id = r.id
  where c.join_code = upper(btrim(coalesce(p_code, '')))
    and btrim(coalesce(p_code, '')) <> ''
    and r.status = 'active'
  order by pi.product_id asc, pi.sort_order asc;
$function$;

revoke all on function public.get_restaurant_product_images(text) from public;
grant execute on function public.get_restaurant_product_images(text) to anon, authenticated;
