-- Verify the additive owner-code vault schema; all synthetic work is rolled back.
begin;

do $test$
declare
    v_nullable text;
begin
    select is_nullable into v_nullable
      from information_schema.columns
     where table_schema = 'public'
       and table_name = 'owner_activation_codes'
       and column_name = 'encrypted_code';

    if v_nullable is distinct from 'YES' then
        raise exception 'owner_activation_codes.encrypted_code must exist and remain nullable for legacy rows';
    end if;

    if not exists (
        select 1
          from pg_constraint
         where conrelid = 'public.owner_activation_codes'::regclass
           and conname = 'owner_activation_codes_encrypted_code_format_check'
    ) then
        raise exception 'Encrypted owner-code format constraint is missing';
    end if;
end;
$test$;

rollback;
