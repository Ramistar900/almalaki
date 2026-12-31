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
