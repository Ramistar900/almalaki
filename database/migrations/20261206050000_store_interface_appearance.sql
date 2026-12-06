-- Store-owner appearance settings remain tenant-scoped in the existing
-- interface settings row. Customer preferences are stored locally per account.
ALTER TABLE public.restaurant_interface_settings
    ADD COLUMN IF NOT EXISTS appearance_settings jsonb NOT NULL DEFAULT '{}'::jsonb;

ALTER TABLE public.restaurant_interface_settings
    DROP CONSTRAINT IF EXISTS restaurant_interface_appearance_object_check;

ALTER TABLE public.restaurant_interface_settings
    ADD CONSTRAINT restaurant_interface_appearance_object_check
    CHECK (jsonb_typeof(appearance_settings) = 'object');

-- Backgrounds use a dedicated tenant folder inside the existing public-read
-- image bucket. Owners may only upload/update/delete files under their own
-- restaurant UUID; root-level legacy product-image rules remain unchanged.
DROP POLICY IF EXISTS "Store owner can upload interface backgrounds" ON storage.objects;
CREATE POLICY "Store owner can upload interface backgrounds"
ON storage.objects FOR INSERT TO authenticated
WITH CHECK (
    bucket_id = 'product-images'
    AND name ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/backgrounds/[A-Za-z0-9._-]{1,140}$'
    AND private.is_restaurant_owner(split_part(name, '/', 1)::uuid)
);

DROP POLICY IF EXISTS "Store owner can update interface backgrounds" ON storage.objects;
CREATE POLICY "Store owner can update interface backgrounds"
ON storage.objects FOR UPDATE TO authenticated
USING (
    bucket_id = 'product-images'
    AND name ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/backgrounds/[A-Za-z0-9._-]{1,140}$'
    AND private.is_restaurant_owner(split_part(name, '/', 1)::uuid)
)
WITH CHECK (
    bucket_id = 'product-images'
    AND name ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/backgrounds/[A-Za-z0-9._-]{1,140}$'
    AND private.is_restaurant_owner(split_part(name, '/', 1)::uuid)
);

DROP POLICY IF EXISTS "Store owner can delete interface backgrounds" ON storage.objects;
CREATE POLICY "Store owner can delete interface backgrounds"
ON storage.objects FOR DELETE TO authenticated
USING (
    bucket_id = 'product-images'
    AND name ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/backgrounds/[A-Za-z0-9._-]{1,140}$'
    AND private.is_restaurant_owner(split_part(name, '/', 1)::uuid)
);
