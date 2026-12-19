alter table public.restaurant_reservations
  alter column customer_user_id drop not null;

alter table public.restaurant_reservations
  drop constraint if exists restaurant_reservations_customer_user_id_fkey;

alter table public.restaurant_reservations
  add constraint restaurant_reservations_customer_user_id_fkey
  foreign key (customer_user_id)
  references auth.users(id)
  on delete set null;