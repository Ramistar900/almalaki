-- Require a currently valid Supabase Auth session for privileged admin and
-- private tenant Realtime checks. Keep the public customer interface topic
-- unchanged so anonymous customers can still receive store branding updates.

CREATE OR REPLACE FUNCTION public.is_dashboard_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND private.has_valid_auth_session()
       AND EXISTS (
            SELECT 1
              FROM public.admin_users
             WHERE user_id = (SELECT auth.uid())
       );
$function$;

CREATE OR REPLACE FUNCTION private.royal_orders_can_join_topic()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT private.has_valid_auth_session()
       AND (SELECT realtime.topic()) = 'royal-orders'
       AND EXISTS (
            SELECT 1
              FROM public.restaurant_members rm
             WHERE rm.user_id = (SELECT auth.uid())
               AND rm.role = 'owner'
               AND rm.is_active
       );
$function$;

CREATE OR REPLACE FUNCTION private.royal_tv_can_receive_topic()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT private.has_valid_auth_session()
       AND EXISTS (
            SELECT 1
              FROM public.royal_tv_devices d
              JOIN public.restaurants r ON r.id = d.restaurant_id
             WHERE d.auth_user_id = (SELECT auth.uid())
               AND d.channel_device_id =
                   pg_catalog.substr((SELECT realtime.topic()), 10)
               AND (SELECT realtime.topic()) LIKE 'royal-tv-ROYAL-TV-%'
               AND d.revoked_at IS NULL
               AND r.status = 'active'
               AND (
                   NOT EXISTS (
                       SELECT 1
                         FROM public.restaurant_license_devices ld
                        WHERE ld.restaurant_id = d.restaurant_id
                          AND ld.app_id = 'royaltv'
                          AND ld.device_id = d.device_id::text
                   )
                   OR EXISTS (
                       SELECT 1
                         FROM public.restaurant_license_devices ld
                        WHERE ld.restaurant_id = d.restaurant_id
                          AND ld.app_id = 'royaltv'
                          AND ld.device_id = d.device_id::text
                          AND ld.status = 'active'
                   )
               )
       );
$function$;
