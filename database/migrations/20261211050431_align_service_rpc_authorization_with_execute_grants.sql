-- Supabase secret API keys are authorized by PostgREST's database role grants.
-- request.jwt.claim.role is not guaranteed to be populated for server-side secret-key
-- requests, even when the request is executing with service_role privileges.
-- Keep these RPCs service-only through EXECUTE grants and remove the redundant,
-- incompatible JWT-claim guard. The Edge Functions still authenticate the user
-- and authorize the requested owner/tenant action before invoking these RPCs.

do $repair_service_rpc_guards$
declare
  v record;
  v_definition text;
  v_old text := E'    if coalesce(current_setting(''request.jwt.claim.role'', true), '''') <> ''service_role'' then\n        raise exception ''Service role required'';\n    end if;\n';
begin
  for v in
    select p.oid, p.proname
      from pg_proc p
      join pg_namespace n on n.oid=p.pronamespace
     where n.nspname='public'
       and p.prokind='f'
       and has_function_privilege('anon',p.oid,'EXECUTE') = false
       and has_function_privilege('authenticated',p.oid,'EXECUTE') = false
       and has_function_privilege('service_role',p.oid,'EXECUTE') = true
       and pg_get_functiondef(p.oid) like '%request.jwt.claim.role%'
       and pg_get_functiondef(p.oid) like '%Service role required%'
  loop
    v_definition := pg_get_functiondef(v.oid);
    if position(v_old in v_definition)=0 then
      raise exception 'Unexpected service-role guard layout in %', v.proname;
    end if;
    execute replace(v_definition, v_old, '');
  end loop;
end;
$repair_service_rpc_guards$;
