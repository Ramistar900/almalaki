-- Test-only application policies for Supabase Storage.
-- Execute this fixture by connecting directly as supabase_storage_admin,
-- the owner of storage.objects. Never change ownership of Supabase-managed tables.

BEGIN;

DROP POLICY IF EXISTS "Legacy owner can delete root product images" ON storage.objects;
CREATE POLICY "Legacy owner can delete root product images" ON storage.objects AS permissive FOR DELETE TO authenticated USING (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) = 0) AND private.is_restaurant_owner(private.legacy_restaurant_id())));

DROP POLICY IF EXISTS "Legacy owner can update root product images" ON storage.objects;
CREATE POLICY "Legacy owner can update root product images" ON storage.objects AS permissive FOR UPDATE TO authenticated USING (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) = 0) AND private.is_restaurant_owner(private.legacy_restaurant_id()))) WITH CHECK (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) = 0) AND private.is_restaurant_owner(private.legacy_restaurant_id())));

DROP POLICY IF EXISTS "Legacy owner can upload root product images" ON storage.objects;
CREATE POLICY "Legacy owner can upload root product images" ON storage.objects AS permissive FOR INSERT TO authenticated WITH CHECK (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) = 0) AND private.is_restaurant_owner(private.legacy_restaurant_id())));

DROP POLICY IF EXISTS "Public can view product images" ON storage.objects;
CREATE POLICY "Public can view product images" ON storage.objects AS permissive FOR SELECT TO public USING ((bucket_id = 'product-images'::text));

DROP POLICY IF EXISTS "Restaurant owner can delete scoped product images" ON storage.objects;
CREATE POLICY "Restaurant owner can delete scoped product images" ON storage.objects AS permissive FOR DELETE TO authenticated USING (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) > 0) AND (split_part(name, '/'::text, 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'::text) AND private.is_restaurant_owner((split_part(name, '/'::text, 1))::uuid)));

DROP POLICY IF EXISTS "Restaurant owner can update scoped product images" ON storage.objects;
CREATE POLICY "Restaurant owner can update scoped product images" ON storage.objects AS permissive FOR UPDATE TO authenticated USING (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) > 0) AND (split_part(name, '/'::text, 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'::text) AND private.is_restaurant_owner((split_part(name, '/'::text, 1))::uuid))) WITH CHECK (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) > 0) AND (split_part(name, '/'::text, 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'::text) AND private.is_restaurant_owner((split_part(name, '/'::text, 1))::uuid)));

DROP POLICY IF EXISTS "Restaurant owner can upload scoped product images" ON storage.objects;
CREATE POLICY "Restaurant owner can upload scoped product images" ON storage.objects AS permissive FOR INSERT TO authenticated WITH CHECK (((bucket_id = 'product-images'::text) AND (POSITION(('/'::text) IN (name)) > 0) AND (split_part(name, '/'::text, 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'::text) AND private.is_restaurant_owner((split_part(name, '/'::text, 1))::uuid)));

COMMIT;
