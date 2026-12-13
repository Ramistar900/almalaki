-- Owner can open or close the store for new orders.
-- Closing the store blocks new orders at the database level.

alter table public.restaurants
    add column if not exists accepts_orders boolean not null default true;

grant update (accepts_orders) on public.restaurants to authenticated;

create or replace function private.reject_orders_when_store_closed()
returns trigger
language plpgsql
security definer
set search_path to ''
as $function$
begin
    if not exists (
        select 1
          from public.restaurants r
         where r.id = new.restaurant_id
           and r.accepts_orders
    ) then
        raise exception 'Store is not accepting orders right now';
    end if;
    return new;
end;
$function$;

drop trigger if exists reject_orders_when_store_closed on public.orders;
create trigger reject_orders_when_store_closed
    before insert on public.orders
    for each row execute function private.reject_orders_when_store_closed();
