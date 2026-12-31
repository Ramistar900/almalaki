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
  if coalesce(v_flags -> 'show_ads', 'false'::jsonb) = 'true'::jsonb then
    raise exception 'advertising is disabled for these apps' using errcode = '22023';
  end if;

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
