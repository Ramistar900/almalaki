create table if not exists public.app_remote_config (
  app_id text primary key check (app_id ~ '^[a-z0-9][a-z0-9_-]{1,48}$'),
  display_name text not null,
  maintenance_mode boolean not null default false,
  maintenance_message text not null default 'نعمل حالياً على تحسين الخدمة، سنعود قريباً.',
  force_update boolean not null default false,
  min_required_version text not null default '1.0.0',
  latest_version text not null default '1.0.0',
  primary_server_url text not null default '',
  download_url text not null default '',
  enabled boolean not null default true,
  updated_at timestamptz not null default now(),
  updated_by uuid null references auth.users(id) on delete set null,
  constraint app_remote_config_message_length check (char_length(maintenance_message) <= 500),
  constraint app_remote_config_server_url check (primary_server_url = '' or primary_server_url ~ '^https://'),
  constraint app_remote_config_download_url check (download_url = '' or download_url ~ '^https://')
);

alter table public.app_remote_config enable row level security;
revoke all on table public.app_remote_config from public, anon, authenticated;
grant select on table public.app_remote_config to anon, authenticated;
grant update (display_name, maintenance_mode, maintenance_message, force_update, min_required_version, latest_version, primary_server_url, download_url, enabled, updated_at, updated_by)
  on table public.app_remote_config to authenticated;
grant insert, delete on table public.app_remote_config to authenticated;

create policy "Public can read remote app config"
  on public.app_remote_config for select to anon, authenticated using (true);
create policy "Dashboard admins update remote app config"
  on public.app_remote_config for update to authenticated
  using (public.is_dashboard_admin()) with check (public.is_dashboard_admin());
create policy "Dashboard admins insert remote app config"
  on public.app_remote_config for insert to authenticated
  with check (public.is_dashboard_admin());
create policy "Dashboard admins delete remote app config"
  on public.app_remote_config for delete to authenticated
  using (public.is_dashboard_admin());

insert into public.app_remote_config
  (app_id, display_name, maintenance_mode, force_update, min_required_version, latest_version, enabled)
values
  ('almalaki', 'ALMALAKI', false, false, '1.0.0', '1.0.0', true),
  ('royaltv', 'ROYAL TV', false, false, '1.0.0', '1.0.0', true),
  ('sinjar', 'SINJAR', false, false, '1.0.0', '1.0.0', true),
  ('royalplus', 'ROYAL+', false, false, '1.0.0', '1.0.0', true),
  ('rami', 'RAMI DEVELOPER', false, false, '1.0.0', '1.0.0', true),
  ('raminetwork', 'RAMI NETWORK', false, false, '1.0.0', '1.0.0', true),
  ('ramistorage', 'RAMI STORAGE', false, false, '1.0.0', '1.0.0', true),
  ('royalaudio', 'ROYAL AUDIO', false, false, '1.0.0', '1.0.0', true)
on conflict (app_id) do nothing;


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
