alter table public.app_remote_config
  add column if not exists update_mode text not null default 'BOTH',
  add column if not exists ota_bundle_url text,
  add column if not exists update_notes text default 'تحسينات جديدة في الأداء.';
