create or replace function public.update_app_remote_config(
  p_app_id text,
  p_display_name text,
  p_maintenance_mode boolean,
  p_maintenance_message text,
  p_force_update boolean,
  p_min_required_version text,
  p_latest_version text,
  p_primary_server_url text,
  p_download_url text,
  p_enabled boolean
)
returns void
language plpgsql
security invoker
set search_path = ''
as $function$
begin
  if not public.is_dashboard_admin() then
    raise exception 'dashboard admin authorization required' using errcode = '42501';
  end if;
  if p_primary_server_url <> '' and p_primary_server_url !~ '^https://' then
    raise exception 'primary server URL must use HTTPS' using errcode = '22023';
  end if;
  if p_download_url <> '' and p_download_url !~ '^https://' then
    raise exception 'download URL must use HTTPS' using errcode = '22023';
  end if;
  if char_length(coalesce(p_maintenance_message, '')) > 500 then
    raise exception 'maintenance message is too long' using errcode = '22023';
  end if;
  update public.app_remote_config
     set display_name = p_display_name,
         maintenance_mode = p_maintenance_mode,
         maintenance_message = coalesce(p_maintenance_message, ''),
         force_update = p_force_update,
         min_required_version = p_min_required_version,
         latest_version = p_latest_version,
         primary_server_url = coalesce(p_primary_server_url, ''),
         download_url = coalesce(p_download_url, ''),
         enabled = p_enabled,
         updated_at = now(),
         updated_by = auth.uid()
   where app_id = p_app_id;
  if not found then
    raise exception 'unknown app_id: %', p_app_id using errcode = 'P0002';
  end if;
end;
$function$;

revoke all on function public.update_app_remote_config(text,text,boolean,text,boolean,text,text,text,text,boolean) from public, anon;
grant execute on function public.update_app_remote_config(text,text,boolean,text,boolean,text,text,text,text,boolean) to authenticated;
