-- Encrypted recovery copy for newly issued, unused owner activation codes.
-- Legacy rows remain valid with NULL encrypted_code because SHA-256 cannot be reversed.
alter table public.owner_activation_codes
    add column if not exists encrypted_code text;

alter table public.owner_activation_codes
    add constraint owner_activation_codes_encrypted_code_format_check
    check (
        encrypted_code is null
        or encrypted_code ~ '^v1[.][A-Za-z0-9+/]+=*[.][A-Za-z0-9+/]+=*$'
    );

comment on column public.owner_activation_codes.encrypted_code is
    'AES-256-GCM encrypted owner activation code; decrypted only by the authorized owner-activation Edge Function.';
