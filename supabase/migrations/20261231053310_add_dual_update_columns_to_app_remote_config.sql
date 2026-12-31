alter table public.app_remote_config
  add column if not exists update_mode text not null default 'BOTH',
  add column if not exists ota_bundle_url text,
  add column if not exists update_notes text not null default 'تحسينات جديدة في الأداء.';

alter table public.app_remote_config
  drop constraint if exists app_remote_config_update_mode_check;

alter table public.app_remote_config
  add constraint app_remote_config_update_mode_check
  check (update_mode in ('APK_DOWNLOAD', 'OTA', 'BOTH'));

alter table public.app_remote_config
  add constraint app_remote_config_ota_bundle_url_check
  check (ota_bundle_url is null or ota_bundle_url = '' or ota_bundle_url ~ '^https://');

alter table public.app_remote_config
  add constraint app_remote_config_update_notes_length
  check (char_length(update_notes) <= 2000);
