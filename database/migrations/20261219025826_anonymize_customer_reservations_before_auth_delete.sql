create or replace function private.anonymize_customer_reservations_before_auth_user_delete()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
    update public.restaurant_reservations
       set customer_user_id = null,
           customer_name = 'عميل محذوف',
           customer_phone = '00000',
           customer_note = ''
     where customer_user_id = old.id;

    return old;
end;
$function$;

revoke all on function private.anonymize_customer_reservations_before_auth_user_delete()
from public, anon, authenticated;

drop trigger if exists anonymize_customer_reservations_before_auth_user_delete
on auth.users;

create trigger anonymize_customer_reservations_before_auth_user_delete
before delete on auth.users
for each row
execute function private.anonymize_customer_reservations_before_auth_user_delete();