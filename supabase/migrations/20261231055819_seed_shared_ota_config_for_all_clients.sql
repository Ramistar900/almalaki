update public.app_shared_config
set config = jsonb_build_object(
  'schema_version', 1,
  'ota_version', 'v1.0.3',
  'release_date', '2026-12-31',
  'announcement_banner', jsonb_build_object(
    'enabled', true,
    'text', 'مرحباً بكم في التحديث الهوائي الجديد! تم تحسين سرعة القنوات وإضافة باقات جديدة.',
    'accent_color', '#E5B94C'
  ),
  'servers', jsonb_build_object(
    'primary_api_url', '',
    'backup_stream_url', '',
    'catalog_worker_url', 'https://ramitv.taimd359.workers.dev'
  ),
  'feature_flags', jsonb_build_object(
    'enable_live_tv', true,
    'enable_radio_section', true,
    'enable_vip_chat', true,
    'show_ads', false
  ),
  'dynamic_theme', jsonb_build_object(
    'primary_gold', '#E5B94C',
    'background_dark', '#0A0C10'
  )
),
updated_at = now(),
updated_by = null
where config_key = 'global';
