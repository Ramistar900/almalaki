create or replace function public.update_app_remote_config_v2(
  p_app_id text,
  p_display_name text,
  p_maintenance_mode boolean,
  p_maintenance_message text,
  p_force_update boolean,
  p_min_required_version text,
  p_latest_version text,
  p_primary_server_url text,
  p_download_url text,
  p_enabled boolean,
  p_update_mode text,
  p_ota_bundle_url text,
  p_update_notes text
)
returns void
language plpgsql
set search_path = ''
as $function$
declare
  v_mode text := upper(btrim(coalesce(p_update_mode, '')));
  v_primary_url text := btrim(coalesce(p_primary_server_url, ''));
  v_apk_url text := btrim(coalesce(p_download_url, ''));
  v_ota_url text := btrim(coalesce(p_ota_bundle_url, ''));
  v_notes text := coalesce(p_update_notes, '');
  v_message text := coalesce(p_maintenance_message, '');
  v_latest text := btrim(coalesce(p_latest_version, ''));
  v_minimum text := btrim(coalesce(p_min_required_version, ''));
begin
  if (select auth.uid()) is null or not public.is_dashboard_admin() then
    raise exception 'dashboard admin authorization required' using errcode = '42501';
  end if;
  if p_app_id is null or p_app_id !~ '^[a-z0-9][a-z0-9_-]{1,48}$' then
    raise exception 'invalid app_id' using errcode = '22023';
  end if;
  if v_mode not in ('APK_DOWNLOAD', 'OTA', 'BOTH') then
    raise exception 'update_mode must be APK_DOWNLOAD, OTA, or BOTH' using errcode = '22023';
  end if;
  if v_primary_url <> '' and v_primary_url !~ '^https://' then
    raise exception 'primary server URL must use HTTPS' using errcode = '22023';
  end if;
  if v_apk_url <> '' and v_apk_url !~ '^https://' then
    raise exception 'APK download URL must use HTTPS' using errcode = '22023';
  end if;
  if v_ota_url <> '' and v_ota_url !~ '^https://' then
    raise exception 'OTA bundle URL must use HTTPS' using errcode = '22023';
  end if;
  if v_mode in ('APK_DOWNLOAD', 'BOTH') and v_apk_url = '' then
    raise exception 'APK download URL is required for update mode %', v_mode using errcode = '22023';
  end if;
  if char_length(v_message) > 500 or char_length(v_notes) > 2000 then
    raise exception 'message or update notes exceed allowed length' using errcode = '22023';
  end if;
  if v_latest = '' or v_latest !~ '^v?[0-9]+(\.[0-9]+){0,3}([+-][A-Za-z0-9.-]+)?$' then
    raise exception 'latest version must be numeric, for example v1.0.3' using errcode = '22023';
  end if;
  if v_minimum = '' or v_minimum !~ '^v?[0-9]+(\.[0-9]+){0,3}([+-][A-Za-z0-9.-]+)?$' then
    raise exception 'minimum required version must be numeric' using errcode = '22023';
  end if;

  update public.app_remote_config
     set display_name = p_display_name,
         maintenance_mode = coalesce(p_maintenance_mode, false),
         maintenance_message = v_message,
         force_update = coalesce(p_force_update, false),
         min_required_version = v_minimum,
         latest_version = v_latest,
         primary_server_url = v_primary_url,
         download_url = v_apk_url,
         enabled = coalesce(p_enabled, true),
         update_mode = v_mode,
         ota_bundle_url = nullif(v_ota_url, ''),
         update_notes = v_notes,
         updated_at = now(),
         updated_by = (select auth.uid())
   where app_id = p_app_id;

  if not found then
    raise exception 'unknown app_id: %', p_app_id using errcode = 'P0002';
  end if;
end;
$function$;

create or replace function public.publish_app_dual_update(
  p_app_id text,
  p_latest_version text,
  p_update_mode text,
  p_download_url text,
  p_ota_bundle_url text,
  p_update_notes text,
  p_force_update boolean
)
returns void
language plpgsql
security invoker
set search_path = ''
as $function$
declare
  v_mode text := upper(btrim(coalesce(p_update_mode, '')));
  v_apk_url text := btrim(coalesce(p_download_url, ''));
  v_ota_url text := btrim(coalesce(p_ota_bundle_url, ''));
  v_version text := btrim(coalesce(p_latest_version, ''));
  v_notes text := coalesce(p_update_notes, '');
  v_force boolean := coalesce(p_force_update, false);
begin
  if (select auth.uid()) is null or not public.is_dashboard_admin() then
    raise exception 'dashboard admin authorization required' using errcode = '42501';
  end if;
  if p_app_id is null or p_app_id !~ '^[a-z0-9][a-z0-9_-]{1,48}$' then
    raise exception 'invalid app_id' using errcode = '22023';
  end if;
  if v_version = '' or v_version !~ '^v?[0-9]+(\.[0-9]+){0,3}([+-][A-Za-z0-9.-]+)?$' then
    raise exception 'latest version must be numeric, for example v1.0.3' using errcode = '22023';
  end if;
  if v_mode not in ('APK_DOWNLOAD', 'OTA', 'BOTH') then
    raise exception 'update_mode must be APK_DOWNLOAD, OTA, or BOTH' using errcode = '22023';
  end if;
  if v_apk_url <> '' and v_apk_url !~ '^https://' then
    raise exception 'APK URL must use HTTPS' using errcode = '22023';
  end if;
  if v_ota_url <> '' and v_ota_url !~ '^https://' then
    raise exception 'OTA URL must use HTTPS' using errcode = '22023';
  end if;
  if v_mode in ('APK_DOWNLOAD', 'BOTH') and v_apk_url = '' then
    raise exception 'APK URL is required for selected update mode' using errcode = '22023';
  end if;
  if char_length(v_notes) > 2000 then
    raise exception 'update notes are too long' using errcode = '22023';
  end if;

  update public.app_remote_config
     set latest_version = v_version,
         min_required_version = case when v_force then v_version else min_required_version end,
         force_update = v_force,
         update_mode = v_mode,
         download_url = nullif(v_apk_url, ''),
         ota_bundle_url = nullif(v_ota_url, ''),
         update_notes = v_notes,
         updated_at = now(),
         updated_by = (select auth.uid())
   where app_id = p_app_id;

  if not found then
    raise exception 'unknown app_id: %', p_app_id using errcode = 'P0002';
  end if;
end;
$function$;

create or replace function public.publish_apps_dual_update(
  p_app_ids text[],
  p_latest_version text,
  p_update_mode text,
  p_download_url text,
  p_ota_bundle_url text,
  p_update_notes text,
  p_force_update boolean
)
returns integer
language plpgsql
security invoker
set search_path = ''
as $function$
declare
  v_mode text := upper(btrim(coalesce(p_update_mode, '')));
  v_apk_url text := btrim(coalesce(p_download_url, ''));
  v_ota_url text := btrim(coalesce(p_ota_bundle_url, ''));
  v_version text := btrim(coalesce(p_latest_version, ''));
  v_notes text := coalesce(p_update_notes, '');
  v_force boolean := coalesce(p_force_update, false);
  v_updated integer;
begin
  if (select auth.uid()) is null or not public.is_dashboard_admin() then
    raise exception 'dashboard admin authorization required' using errcode = '42501';
  end if;
  if p_app_ids is null or cardinality(p_app_ids) < 1 or cardinality(p_app_ids) > 8 then
    raise exception 'one to eight target app IDs are required' using errcode = '22023';
  end if;
  if exists (
    select 1 from unnest(p_app_ids) as target(app_id)
    where target.app_id !~ '^[a-z0-9][a-z0-9_-]{1,48}$'
  ) then
    raise exception 'invalid target app ID' using errcode = '22023';
  end if;
  if cardinality(p_app_ids) <> (
    select count(distinct target.app_id) from unnest(p_app_ids) as target(app_id)
  ) then
    raise exception 'duplicate target app IDs are not allowed' using errcode = '22023';
  end if;
  if v_version = '' or v_version !~ '^v?[0-9]+(\.[0-9]+){0,3}([+-][A-Za-z0-9.-]+)?$' then
    raise exception 'latest version must be numeric, for example v1.0.3' using errcode = '22023';
  end if;
  if v_mode not in ('APK_DOWNLOAD', 'OTA', 'BOTH') then
    raise exception 'update_mode must be APK_DOWNLOAD, OTA, or BOTH' using errcode = '22023';
  end if;
  if v_apk_url <> '' and v_apk_url !~ '^https://' then
    raise exception 'APK URL must use HTTPS' using errcode = '22023';
  end if;
  if v_ota_url <> '' and v_ota_url !~ '^https://' then
    raise exception 'OTA URL must use HTTPS' using errcode = '22023';
  end if;
  if v_mode in ('APK_DOWNLOAD', 'BOTH') and v_apk_url = '' then
    raise exception 'APK URL is required for selected update mode' using errcode = '22023';
  end if;
  if char_length(v_notes) > 2000 then
    raise exception 'update notes are too long' using errcode = '22023';
  end if;
  if exists (
    select 1 from unnest(p_app_ids) as target(app_id)
    where not exists (select 1 from public.app_remote_config c where c.app_id = target.app_id)
  ) then
    raise exception 'one or more target app IDs are not registered' using errcode = 'P0002';
  end if;

  update public.app_remote_config
     set latest_version = v_version,
         min_required_version = case when v_force then v_version else min_required_version end,
         force_update = v_force,
         update_mode = v_mode,
         download_url = nullif(v_apk_url, ''),
         ota_bundle_url = nullif(v_ota_url, ''),
         update_notes = v_notes,
         updated_at = now(),
         updated_by = (select auth.uid())
   where app_id = any(p_app_ids);

  get diagnostics v_updated = row_count;
  if v_updated <> cardinality(p_app_ids) then
    raise exception 'not all target apps were updated' using errcode = 'P0002';
  end if;
  return v_updated;
end;
$function$;

revoke all on function public.update_app_remote_config_v2(text,text,boolean,text,boolean,text,text,text,text,boolean,text,text,text) from public, anon;
grant execute on function public.update_app_remote_config_v2(text,text,boolean,text,boolean,text,text,text,text,boolean,text,text,text) to authenticated;
revoke all on function public.publish_app_dual_update(text,text,text,text,text,text,boolean) from public, anon;
grant execute on function public.publish_app_dual_update(text,text,text,text,text,text,boolean) to authenticated;
revoke all on function public.publish_apps_dual_update(text[],text,text,text,text,text,boolean) from public, anon;
grant execute on function public.publish_apps_dual_update(text[],text,text,text,text,text,boolean) to authenticated;
