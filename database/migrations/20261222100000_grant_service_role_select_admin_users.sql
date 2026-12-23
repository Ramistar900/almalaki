-- The customer deletion Edge Function uses service_role to verify protected identities.
-- Keep this limited to SELECT on admin_users; do not expose the table to client roles.
GRANT SELECT ON TABLE public.admin_users TO service_role;
