alter table public.owner_activation_codes
  add column if not exists last_modified_by uuid;

create table if not exists public.owner_activation_audit_events (
  id uuid primary key default gen_random_uuid(),
  activation_id uuid not null,
  actor_user_id uuid,
  action text not null check (action in ('issued', 'status_changed', 'deleted')),
  previous_status text,
  new_status text,
  code_prefix text,
  note text,
  created_at timestamptz not null default now()
);

create index if not exists owner_activation_audit_events_created_at_idx
  on public.owner_activation_audit_events (created_at desc);

create index if not exists owner_activation_audit_events_activation_id_idx
  on public.owner_activation_audit_events (activation_id);

alter table public.owner_activation_audit_events enable row level security;
revoke all on table public.owner_activation_audit_events from public, anon, authenticated;
grant select, insert on table public.owner_activation_audit_events to service_role;

create or replace function public.audit_owner_activation_code_change()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_actor uuid;
begin
  if tg_op = 'INSERT' then
    insert into public.owner_activation_audit_events (
      activation_id, actor_user_id, action, previous_status, new_status, code_prefix, note
    ) values (
      new.id, new.created_by, 'issued', null, new.status, new.code_prefix, new.note
    );
    return new;
  elsif tg_op = 'UPDATE' then
    if old.status is distinct from new.status then
      v_actor := coalesce(new.last_modified_by, new.created_by);
      insert into public.owner_activation_audit_events (
        activation_id, actor_user_id, action, previous_status, new_status, code_prefix, note
      ) values (
        new.id, v_actor, 'status_changed', old.status, new.status, new.code_prefix, new.note
      );
    end if;
    return new;
  else
    v_actor := coalesce(old.last_modified_by, old.created_by);
    insert into public.owner_activation_audit_events (
      activation_id, actor_user_id, action, previous_status, new_status, code_prefix, note
    ) values (
      old.id, v_actor, 'deleted', old.status, null, old.code_prefix, old.note
    );
    return old;
  end if;
end;
$$;

revoke all on function public.audit_owner_activation_code_change() from public, anon, authenticated;

drop trigger if exists owner_activation_code_audit_trigger on public.owner_activation_codes;
create trigger owner_activation_code_audit_trigger
after insert or update of status or delete
on public.owner_activation_codes
for each row execute function public.audit_owner_activation_code_change();