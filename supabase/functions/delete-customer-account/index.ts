import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};

function respond(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

Deno.serve(async (req: Request): Promise<Response> => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return respond(405, { error: "Method not allowed" });
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceRoleKey) {
      return respond(500, { error: "Server configuration is incomplete" });
    }

    const authorization = req.headers.get("Authorization") ?? "";
    const accessToken = authorization.startsWith("Bearer ")
      ? authorization.slice(7)
      : "";
    if (!accessToken) {
      return respond(401, { error: "Missing session" });
    }

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: `Bearer ${accessToken}` } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data, error: userError } = await userClient.auth.getUser(accessToken);
    if (userError || !data.user) {
      return respond(401, { error: "Invalid session" });
    }

    const userId = data.user.id;
    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    // Prevent a customer deletion endpoint from deleting owners/admins or identities
    // referenced by owner-only records whose foreign keys intentionally restrict deletion.
    const protectedLookups = await Promise.all([
      admin.from("admin_users").select("user_id").eq("user_id", userId).maybeSingle(),
      admin.from("restaurant_members").select("user_id").eq("user_id", userId).limit(1),
      admin.from("owner_activation_codes").select("id")
        .or(`created_by.eq.${userId},redeemed_by.eq.${userId}`).limit(1),
      admin.from("royal_tv_devices").select("device_id")
        .or(`auth_user_id.eq.${userId},registered_by.eq.${userId}`).limit(1),
      admin.from("royal_tv_activation_codes").select("id")
        .eq("owner_user_id", userId).limit(1),
      admin.from("restaurant_interface_settings").select("restaurant_id")
        .eq("updated_by", userId).limit(1),
    ]);

    if (protectedLookups.some((result) => result.error)) {
      return respond(500, { error: "Could not verify account type" });
    }

    const hasProtectedRecord = protectedLookups.some((result) => {
      const value = result.data;
      return Array.isArray(value) ? value.length > 0 : value !== null;
    });
    if (hasProtectedRecord) {
      return respond(403, { error: "This account is not eligible for customer deletion" });
    }

    // Do not detach orders before Auth deletion: the database BEFORE DELETE trigger
    // needs the original customer_user_id to anonymize orders, sales, archives and reservations.
    // Auth deletion cascades the customer's profile, registered devices and restaurant links.
    const deleted = await admin.auth.admin.deleteUser(userId);
    if (deleted.error) {
      return respond(500, { error: "Could not delete account" });
    }

    return respond(200, { ok: true });
  } catch (_error) {
    return respond(500, { error: "Unexpected error" });
  }
});
