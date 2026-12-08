-- Tenant-scoped visual appearance published by the verified restaurant owner.
-- The existing row-level security policies continue to restrict writes to owners
-- and allow customers to read only active restaurant branding.
ALTER TABLE public.restaurant_interface_settings
    ADD COLUMN IF NOT EXISTS appearance_settings jsonb NOT NULL DEFAULT '{}'::jsonb;

ALTER TABLE public.restaurant_interface_settings
    DROP CONSTRAINT IF EXISTS restaurant_interface_appearance_object_check;

ALTER TABLE public.restaurant_interface_settings
    ADD CONSTRAINT restaurant_interface_appearance_object_check
    CHECK (jsonb_typeof(appearance_settings) = 'object');
