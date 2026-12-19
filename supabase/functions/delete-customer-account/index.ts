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

// Deletes the signed-in customer's account. The caller is identified only by
// their own JWT; the service role key is used solely for the privileged steps.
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
    const accessToken = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
    if (!accessToken) {
      return respond(401, { error: "Missing session" });
    }

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: `Bearer ${accessToken}` } },
      auth: { persistSession: false },
    });
    const { data, error: userError } = await userClient.auth.getUser(accessToken);
    if (userError || !data.user) {
      return respond(401, { error: "Invalid session" });
    }
    const userId = data.user.id;

    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    // Reservations stay for the store, but lose the account link and personal fields.
    const reservations = await admin
      .from("restaurant_reservations")
      .update({ customer_user_id: null, customer_name: "", customer_phone: "", customer_note: "" })
      .eq("customer_user_id", userId);
    if (reservations.error) {
      return respond(500, { error: "Could not anonymize reservations" });
    }

    // Orders stay with the store for its records, but are detached from the account.
    const orders = await admin.from("orders").update({ customer_user_id: null }).eq("customer_user_id", userId);
    if (orders.error) {
      return respond(500, { error: "Could not detach orders" });
    }

    const profile = await admin.from("customer_profiles").delete().eq("user_id", userId);
    if (profile.error) {
      return respond(500, { error: "Could not delete profile" });
    }

    const devices = await admin.from("user_devices").delete().eq("user_id", userId);
    if (devices.error) {
      return respond(500, { error: "Could not delete devices" });
    }

    const deleted = await admin.auth.admin.deleteUser(userId);
    if (deleted.error) {
      return respond(500, { error: "Could not delete account" });
    }

    return respond(200, { ok: true });
  } catch (_error) {
    return respond(500, { error: "Unexpected error" });
  }
});
