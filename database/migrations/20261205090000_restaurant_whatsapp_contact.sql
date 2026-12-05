-- Owner-managed WhatsApp contact number for each restaurant.
-- The number is intentionally exposed only through a narrow authenticated RPC.
alter table public.restaurants
    add column if not exists whatsapp_phone text;

alter table public.restaurants
    drop constraint if exists restaurants_whatsapp_phone_format_check;

alter table public.restaurants
    add constraint restaurants_whatsapp_phone_format_check
    check (
        whatsapp_phone is null
        or whatsapp_phone ~ '^[1-9][0-9]{7,14}$'
    );

grant update (whatsapp_phone) on public.restaurants to authenticated;

create or replace function public.set_restaurant_whatsapp_phone(
    p_restaurant_id uuid,
    p_phone text
)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_phone text := nullif(regexp_replace(coalesce(p_phone, ''), '[^0-9]', '', 'g'), '');
begin
    if (select auth.uid()) is null then
        raise exception using errcode = '28000', message = 'Authentication required';
    end if;

    if not private.is_restaurant_owner(p_restaurant_id) then
        raise exception using errcode = '42501', message = 'Selected restaurant is not owned by this account';
    end if;

    if v_phone is not null and (
        length(v_phone) < 8
        or length(v_phone) > 15
        or v_phone !~ '^[1-9][0-9]+$'
    ) then
        raise exception using errcode = '22023', message = 'WhatsApp number must use international digits';
    end if;

    update public.restaurants
       set whatsapp_phone = v_phone
     where id = p_restaurant_id;
end;
$function$;

create or replace function public.get_restaurant_whatsapp_phone(
    p_restaurant_id uuid
)
returns text
language sql
stable
security definer
set search_path = ''
as $function$
    select r.whatsapp_phone
      from public.restaurants r
     where r.id = p_restaurant_id
       and r.status = 'active'
       and exists (
           select 1
             from public.customer_restaurants cr
            where cr.user_id = (select auth.uid())
              and cr.restaurant_id = r.id
       )
     limit 1;
$function$;

revoke all on function public.set_restaurant_whatsapp_phone(uuid, text)
    from public, anon, authenticated;
grant execute on function public.set_restaurant_whatsapp_phone(uuid, text)
    to authenticated;

revoke all on function public.get_restaurant_whatsapp_phone(uuid)
    from public, anon, authenticated;
grant execute on function public.get_restaurant_whatsapp_phone(uuid)
    to authenticated;
