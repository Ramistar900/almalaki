-- Reservations remain for the store after a customer deletes their account.
-- The account link and personal fields are removed before the auth user is
-- deleted (see supabase/functions/delete-customer-account). The ON DELETE SET NULL
-- below is a safety net: the check constraints only allow an unlinked row when
-- its personal fields are already empty, so a direct auth deletion that skips the
-- anonymization step fails instead of leaving personal data behind.

alter table public.restaurant_reservations
    alter column customer_user_id drop not null;

alter table public.restaurant_reservations
    drop constraint if exists restaurant_reservations_customer_user_id_fkey;

alter table public.restaurant_reservations
    add constraint restaurant_reservations_customer_user_id_fkey
    foreign key (customer_user_id) references auth.users(id) on delete set null;

alter table public.restaurant_reservations
    drop constraint if exists restaurant_reservations_customer_name_check;

alter table public.restaurant_reservations
    add constraint restaurant_reservations_customer_name_check
    check (
        (customer_user_id is null and customer_name = '')
        or char_length(btrim(customer_name)) between 2 and 100
    );

alter table public.restaurant_reservations
    drop constraint if exists restaurant_reservations_customer_phone_check;

alter table public.restaurant_reservations
    add constraint restaurant_reservations_customer_phone_check
    check (
        (customer_user_id is null and customer_phone = '')
        or char_length(btrim(customer_phone)) between 5 and 30
    );
