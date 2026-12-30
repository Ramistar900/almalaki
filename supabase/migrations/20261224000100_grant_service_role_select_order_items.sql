-- Allow the trusted Edge Function service role to read order line items.
-- RLS remains enabled; this does not grant access to anon/authenticated users.
GRANT SELECT ON TABLE public.order_items TO service_role;
