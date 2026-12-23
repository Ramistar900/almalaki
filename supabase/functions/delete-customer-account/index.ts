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
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return respond(405, { error: "Method not allowed" });

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceRoleKey) {
      console.error("delete-customer-account: missing server configuration");
      return respond(500, { error: "Server configuration is incomplete" });
    }

    const authorization = req.headers.get("Authorization") ?? "";
    const accessToken = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
    if (!accessToken) return respond(401, { error: "Missing session" });

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: `Bearer ${accessToken}` } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data, error: userError } = await userClient.auth.getUser(accessToken);
    if (userError || !data.user) {
      console.warn("delete-customer-account: invalid session", userError?.message ?? "user not found");
      return respond(401, { error: "Invalid session" });
    }

    const userId = data.user.id;
    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const lookupNames = [
      "admin_users",
      "restaurant_members",
      "owner_activation_codes",
      "royal_tv_devices",
      "royal_tv_activation_codes",
      "restaurant_interface_settings",
    ] as const;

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

    const failedLookup = protectedLookups.findIndex((result) => result.error);
    if (failedLookup !== -1) {
      const error = protectedLookups[failedLookup].error;
      console.error("delete-customer-account: protected account lookup failed", {
        lookup: lookupNames[failedLookup],
        code: error?.code ?? null,
        message: error?.message ?? "unknown database error",
      });
      return respond(500, { error: "Could not verify account type" });
    }

    const hasProtectedRecord = protectedLookups.some((result) => {
      const value = result.data;
      return Array.isArray(value) ? value.length > 0 : value !== null;
    });
    if (hasProtectedRecord) {
      return respond(403, { error: "This account is not eligible for customer deletion" });
    }

    // Keep the original customer_user_id until the BEFORE DELETE trigger anonymizes
    // orders, sales, archives and reservations. Auth deletion cascades dependent identity rows.
    const deleted = await admin.auth.admin.deleteUser(userId);
    if (deleted.error) {
      console.error("delete-customer-account: Auth deletion failed", {
        code: deleted.error.code ?? null,
        message: deleted.error.message,
      });
      return respond(500, { error: "Could not delete account" });
    }

    return respond(200, { ok: true });
  } catch (error) {
    console.error("delete-customer-account: unexpected failure",
      error instanceof Error ? error.message : String(error));
    return respond(500, { error: "Unexpected error" });
  }
});