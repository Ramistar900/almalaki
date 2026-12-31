-- Admin-only dual-update publishing and one shared OTA configuration for all client apps.
grant update on table public.app_remote_config to authenticated;

create table if not exists public.app_shared_config (
  config_key text primary key check (config_key = 'global'),
  config jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now(),
  updated_by uuid references auth.users(id) on delete set null
);

alter table public.app_shared_config enable row level security;

revoke insert, update, delete on public.app_shared_config from anon, authenticated;
grant select on public.app_shared_config to anon, authenticated;
grant update (config, updated_at, updated_by) on public.app_shared_config to authenticated;

drop policy if exists "Public can read shared app config" on public.app_shared_config;
create policy "Public can read shared app config"
  on public.app_shared_config for select
  to anon, authenticated
  using (true);

drop policy if exists "Dashboard admins update shared app config" on public.app_shared_config;
create policy "Dashboard admins update shared app config"
  on public.app_shared_config for update
  to authenticated
  using (public.is_dashboard_admin())
  with check (public.is_dashboard_admin());

insert into public.app_shared_config (config_key, config)
values ('global', '{"schema_version":1}'::jsonb)
on conflict (config_key) do nothing;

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
  if v_version = '' then
    raise exception 'latest version is required' using errcode = '22023';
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
  if v_mode in ('OTA', 'BOTH') and v_ota_url = '' then
    raise exception 'OTA URL is required for selected update mode' using errcode = '22023';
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

revoke all on function public.publish_app_dual_update(text,text,text,text,text,text,boolean) from public, anon;
grant execute on function public.publish_app_dual_update(text,text,text,text,text,text,boolean) to authenticated;

create or replace function public.update_shared_app_config(p_config jsonb)
returns void
language plpgsql
security invoker
set search_path = ''
as $function$
declare
  v_config jsonb;
  v_flags jsonb;
  v_banner jsonb;
  v_servers jsonb;
  v_theme jsonb;
  v_key text;
  v_value jsonb;
  v_url text;
  v_color text;
begin
  if (select auth.uid()) is null or not public.is_dashboard_admin() then
    raise exception 'dashboard admin authorization required' using errcode = '42501';
  end if;
  if p_config is null or jsonb_typeof(p_config) <> 'object' then
    raise exception 'configuration must be a JSON object' using errcode = '22023';
  end if;

  v_flags := coalesce(p_config -> 'feature_flags', p_config -> 'features_flags', '{}'::jsonb);
  if jsonb_typeof(v_flags) <> 'object' then
    raise exception 'feature_flags must be a JSON object' using errcode = '22023';
  end if;
  for v_key, v_value in select key, value from jsonb_each(v_flags) loop
    if jsonb_typeof(v_value) <> 'boolean' then
      raise exception 'feature flag % must be boolean', v_key using errcode = '22023';
    end if;
  end loop;

  v_banner := coalesce(p_config -> 'announcement_banner', '{}'::jsonb);
  if jsonb_typeof(v_banner) <> 'object' then
    raise exception 'announcement_banner must be an object' using errcode = '22023';
  end if;
  if char_length(coalesce(v_banner ->> 'text', '')) > 500 then
    raise exception 'announcement text is too long' using errcode = '22023';
  end if;
  v_color := coalesce(v_banner ->> 'accent_color', '#E5B94C');
  if v_color !~ '^#[0-9A-Fa-f]{6}$' then
    raise exception 'announcement accent_color must be #RRGGBB' using errcode = '22023';
  end if;

  v_servers := coalesce(p_config -> 'servers', '{}'::jsonb);
  if jsonb_typeof(v_servers) <> 'object' then
    raise exception 'servers must be an object' using errcode = '22023';
  end if;
  foreach v_key in array array['primary_api_url','backup_stream_url','catalog_worker_url'] loop
    v_url := btrim(coalesce(v_servers ->> v_key, ''));
    if v_url <> '' and (v_url !~ '^https://' or v_url ilike '%yourdomain%' or v_url ilike '%example.%') then
      raise exception 'server URL % must be a real HTTPS URL', v_key using errcode = '22023';
    end if;
  end loop;

  v_theme := coalesce(p_config -> 'dynamic_theme', '{}'::jsonb);
  if jsonb_typeof(v_theme) <> 'object' then
    raise exception 'dynamic_theme must be an object' using errcode = '22023';
  end if;
  foreach v_key in array array['primary_gold','background_dark'] loop
    v_color := coalesce(v_theme ->> v_key, '');
    if v_color <> '' and v_color !~ '^#[0-9A-Fa-f]{6}$' then
      raise exception 'theme color % must be #RRGGBB', v_key using errcode = '22023';
    end if;
  end loop;

  v_config := (p_config - 'features_flags') || jsonb_build_object('feature_flags', v_flags);
  update public.app_shared_config
     set config = v_config,
         updated_at = now(),
         updated_by = (select auth.uid())
   where config_key = 'global';

  if not found then
    raise exception 'global shared config row is missing' using errcode = 'P0002';
  end if;
end;
$function$;

revoke all on function public.update_shared_app_config(jsonb) from public, anon;
grant execute on function public.update_shared_app_config(jsonb) to authenticated;
