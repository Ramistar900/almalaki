-- Store-owner appearance settings remain tenant-scoped in the existing
-- interface settings row. Customer preferences are stored locally per account.
ALTER TABLE public.restaurant_interface_settings
    ADD COLUMN IF NOT EXISTS appearance_settings jsonb NOT NULL DEFAULT '{}'::jsonb;

ALTER TABLE public.restaurant_interface_settings
    DROP CONSTRAINT IF EXISTS restaurant_interface_appearance_object_check;

ALTER TABLE public.restaurant_interface_settings
    ADD CONSTRAINT restaurant_interface_appearance_object_check
    CHECK (jsonb_typeof(appearance_settings) = 'object');

-- The existing Restaurant owner can upload/update/delete scoped product images
-- policies already authorize only the first UUID folder owned by the caller.
-- The app stores interface backgrounds under <restaurant UUID>/backgrounds/,
-- so the same established tenant boundary applies without broadening Storage access.
