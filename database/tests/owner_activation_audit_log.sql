-- Verify the audit trail is private and the owner-code change trigger is installed.
-- This test performs schema-only checks; runtime trigger behavior was separately
-- verified with a transaction that was fully rolled back.

begin;

do $test$
declare
    v_rls_enabled boolean;
    v_trigger_enabled boolean;
    v_security_definer boolean;
    v_has_search_path boolean;
begin
    if not exists (
        select 1 from information_schema.columns
         where table_schema = 'public'
           and table_name = 'owner_activation_codes'
           and column_name = 'last_modified_by'
           and data_type = 'uuid'
    ) then
        raise exception 'owner_activation_codes.last_modified_by is missing';
    end if;

    select c.relrowsecurity into v_rls_enabled
      from pg_class c
      join pg_namespace n on n.oid = c.relnamespace
     where n.nspname = 'public'
       and c.relname = 'owner_activation_audit_events';

    if v_rls_enabled is distinct from true then
        raise exception 'owner_activation_audit_events must have RLS enabled';
    end if;

    if has_table_privilege('anon', 'public.owner_activation_audit_events', 'SELECT')
       or has_table_privilege('authenticated', 'public.owner_activation_audit_events', 'SELECT') then
        raise exception 'Public roles must not read owner activation audit events';
    end if;

    if not has_table_privilege('service_role', 'public.owner_activation_audit_events', 'SELECT')
       or not has_table_privilege('service_role', 'public.owner_activation_audit_events', 'INSERT') then
        raise exception 'service_role must be able to read and write owner activation audit events';
    end if;

    select t.tgenabled = 'O' into v_trigger_enabled
      from pg_trigger t
      join pg_class c on c.oid = t.tgrelid
      join pg_namespace n on n.oid = c.relnamespace
     where n.nspname = 'public'
       and c.relname = 'owner_activation_codes'
       and t.tgname = 'owner_activation_code_audit_trigger'
       and not t.tgisinternal;

    if v_trigger_enabled is distinct from true then
        raise exception 'Owner activation audit trigger is missing or disabled';
    end if;

    select p.prosecdef, coalesce(p.proconfig @> array['search_path=""'], false)
      into v_security_definer, v_has_search_path
      from pg_proc p
      join pg_namespace n on n.oid = p.pronamespace
     where n.nspname = 'public'
       and p.proname = 'audit_owner_activation_code_change';

    if v_security_definer is distinct from true or v_has_search_path is distinct from true then
        raise exception 'Audit trigger function must be SECURITY DEFINER with an empty search_path';
    end if;
end;
$test$;

rollback;
