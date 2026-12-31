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
begin
  if (select auth.uid()) is null or not public.is_dashboard_admin() then
    raise exception 'dashboard admin authorization required'
      using errcode = '42501';
  end if;

  if p_app_id is null or p_app_id !~ '^[a-z0-9][a-z0-9_-]{1,48}$' then
    raise exception 'invalid app_id' using errcode = '22023';
  end if;

  if v_mode not in ('APK_DOWNLOAD', 'OTA', 'BOTH') then
    raise exception 'update_mode must be APK_DOWNLOAD, OTA, or BOTH'
      using errcode = '22023';
  end if;

  if v_primary_url <> '' and v_primary_url !~ '^https://' then
    raise exception 'primary server URL must use HTTPS'
      using errcode = '22023';
  end if;
  if v_apk_url <> '' and v_apk_url !~ '^https://' then
    raise exception 'APK download URL must use HTTPS'
      using errcode = '22023';
  end if;
  if v_ota_url <> '' and v_ota_url !~ '^https://' then
    raise exception 'OTA bundle URL must use HTTPS'
      using errcode = '22023';
  end if;

  if v_mode in ('APK_DOWNLOAD', 'BOTH') and v_apk_url = '' then
    raise exception 'APK download URL is required for update mode %', v_mode
      using errcode = '22023';
  end if;
  if v_mode in ('OTA', 'BOTH') and v_ota_url = '' then
    raise exception 'OTA bundle URL is required for update mode %', v_mode
      using errcode = '22023';
  end if;

  if char_length(v_message) > 500 then
    raise exception 'maintenance message is too long'
      using errcode = '22023';
  end if;
  if char_length(v_notes) > 2000 then
    raise exception 'update notes are too long'
      using errcode = '22023';
  end if;
  if coalesce(btrim(p_latest_version), '') = '' then
    raise exception 'latest version is required'
      using errcode = '22023';
  end if;
  if coalesce(btrim(p_min_required_version), '') = '' then
    raise exception 'minimum required version is required'
      using errcode = '22023';
  end if;

  update public.app_remote_config
     set display_name = p_display_name,
         maintenance_mode = coalesce(p_maintenance_mode, false),
         maintenance_message = v_message,
         force_update = coalesce(p_force_update, false),
         min_required_version = btrim(p_min_required_version),
         latest_version = btrim(p_latest_version),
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
    raise exception 'unknown app_id: %', p_app_id
      using errcode = 'P0002';
  end if;
end;
$function$;

revoke all on function public.update_app_remote_config_v2(
  text,text,boolean,text,boolean,text,text,text,text,boolean,text,text,text
) from public, anon;
grant execute on function public.update_app_remote_config_v2(
  text,text,boolean,text,boolean,text,text,text,text,boolean,text,text,text
) to authenticated;
