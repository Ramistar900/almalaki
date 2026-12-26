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

function normalizeCode(value: string): string {
  return value.toUpperCase().replace(/[\s-]/g, "");
}

function base32(bytes: Uint8Array): string {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let bits = 0;
  let value = 0;
  let output = "";
  for (const byte of bytes) {
    value = (value << 8) | byte;
    bits += 8;
    while (bits >= 5) {
      output += alphabet[(value >>> (bits - 5)) & 31];
      bits -= 5;
    }
  }
  if (bits > 0) output += alphabet[(value << (5 - bits)) & 31];
  return output;
}

function formatCode(raw: string): string {
  const groups = raw.match(/.{1,4}/g) ?? [];
  return "ROYAL-OWN-" + groups.join("-");
}

function encodeBase64(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary);
}
function decodeBase64(value: string): Uint8Array {
  return Uint8Array.from(atob(value), (character) => character.charCodeAt(0));
}
async function ownerCodeVaultKey(serviceRoleKey: string): Promise<CryptoKey> {
  const material = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("almalaki:owner-activation-code-vault:v1:" + serviceRoleKey));
  return crypto.subtle.importKey("raw", material, { name: "AES-GCM" }, false, ["encrypt", "decrypt"]);
}
async function encryptOwnerCode(code: string, serviceRoleKey: string): Promise<string> {
  const iv = new ArrayBuffer(12);
  crypto.getRandomValues(new Uint8Array(iv));
  const encrypted = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, await ownerCodeVaultKey(serviceRoleKey), new TextEncoder().encode(code));
  return "v1." + encodeBase64(new Uint8Array(iv)) + "." + encodeBase64(new Uint8Array(encrypted));
}
async function decryptOwnerCode(value: string, serviceRoleKey: string): Promise<string> {
  const parts = value.split(".");
  if (parts.length !== 3 || parts[0] !== "v1") throw new Error("Unsupported encrypted owner code format");
  const ivBytes = decodeBase64(parts[1]);
  const iv = new ArrayBuffer(ivBytes.byteLength);
  new Uint8Array(iv).set(ivBytes);
  const ciphertextBytes = decodeBase64(parts[2]);
  const ciphertext = new ArrayBuffer(ciphertextBytes.byteLength);
  new Uint8Array(ciphertext).set(ciphertextBytes);
  const decrypted = await crypto.subtle.decrypt({ name: "AES-GCM", iv }, await ownerCodeVaultKey(serviceRoleKey), ciphertext);
  return new TextDecoder().decode(decrypted);
}

async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest(
    "SHA-256",
    new TextEncoder().encode(normalizeCode(value)),
  );
  return Array.from(new Uint8Array(digest))
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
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
      return respond(503, { error: "Owner activation service is not configured" });
    }

    const authorization = req.headers.get("Authorization") ?? "";
    const match = authorization.match(/^Bearer\s+(.+)$/i);
    if (!match) return respond(401, { error: "Authentication required" });
    const accessToken = match[1];

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: `Bearer ${accessToken}` } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: userData, error: userError } =
      await userClient.auth.getUser(accessToken);
    if (userError || !userData.user) {
      return respond(401, { error: "Invalid or expired session" });
    }

    let body: {
      action?: string;
      note?: string;
      owner_name?: string;
      id?: string;
      status?: string;
      code?: string;
      restaurant_name?: string;
    };
    try {
      const parsedBody = await req.json();
      if (!parsedBody || typeof parsedBody !== "object" || Array.isArray(parsedBody)) {
        return respond(400, { error: "Invalid JSON body" });
      }
      body = parsedBody as typeof body;
    } catch {
      return respond(400, { error: "Invalid JSON body" });
    }

    const action = body.action;
    if (!["issue", "list", "set_status", "delete", "redeem"].includes(action ?? "")) {
      return respond(400, { error: "Unsupported action" });
    }

    if (action === "redeem") {
      const code = typeof body.code === "string" ? body.code.trim() : "";
      const restaurantName = typeof body.restaurant_name === "string"
        ? body.restaurant_name.trim()
        : "";
      if (code.length < 20 || code.length > 100) {
        return respond(400, { error: "Invalid or inactive owner activation code" });
      }
      if (restaurantName.length < 2 || restaurantName.length > 100) {
        return respond(400, { error: "Restaurant name must be between 2 and 100 characters" });
      }
      const adminClient = createClient(supabaseUrl, serviceRoleKey, {
        auth: { persistSession: false, autoRefreshToken: false },
      });
      const { data, error } = await adminClient.rpc("redeem_owner_activation_code", {
        p_user_id: userData.user.id,
        p_code_hash: await sha256Hex(code),
        p_restaurant_name: restaurantName,
      });
      if (error) {
        const message = error.message.includes("already has an active owner")
          ? "This account already has an active owner membership"
          : error.message.includes("Invalid or inactive")
          ? "Invalid or inactive owner activation code"
          : "Could not activate this owner account";
        return respond(400, { error: message });
      }
      const row = Array.isArray(data) ? data[0] : data;
      return respond(200, {
        ok: true,
        restaurant_id: row?.created_restaurant_id,
        restaurant_name: row?.created_restaurant_name,
      });
    }

    const { data: isAdmin, error: adminError } =
      await userClient.rpc("is_dashboard_admin");
    if (adminError || isAdmin !== true) {
      return respond(403, { error: "Developer administrator access required" });
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    if (action === "issue") {
      const randomBytes = crypto.getRandomValues(new Uint8Array(20));
      const rawCode = base32(randomBytes);
      const code = formatCode(rawCode);
      const codeHash = await sha256Hex(code);
      const ownerName = typeof body.owner_name === "string"
        ? body.owner_name.trim()
        : typeof body.note === "string" ? body.note.trim() : "";
      if (ownerName.length < 2 || ownerName.length > 120) {
        return respond(400, { error: "Owner name must be between 2 and 120 characters" });
      }
      const { data, error } = await adminClient
        .from("owner_activation_codes")
        .insert({
          code_hash: codeHash,
          encrypted_code: await encryptOwnerCode(code, serviceRoleKey),
          code_prefix: code.slice(0, 14),
          status: "active",
          created_by: userData.user.id,
          note: ownerName,
        })
        .select("id, code_prefix, status, created_at, note")
        .single();
      if (error || !data) {
        return respond(500, { error: "Could not issue an owner activation code" });
      }
      // The plaintext is returned to the authenticated developer; the database stores only its hash and AES-GCM ciphertext.
      return respond(200, { ok: true, code, activation: data });
    }

    if (action === "list") {
      const { data, error } = await adminClient
        .from("owner_activation_codes")
        .select("id, code_prefix, encrypted_code, status, created_at, updated_at, expires_at, redeemed_at, redeemed_by, restaurant_id, note")
        .order("created_at", { ascending: false })
        .limit(100);
      if (error) return respond(500, { error: "Could not load owner activation codes" });

      // Resolve the actual account that redeemed each code. This is display-only;
      // authorization continues to rely exclusively on is_dashboard_admin().
      const activations = await Promise.all((data ?? []).map(async (activation) => {
        const { encrypted_code, ...safeActivation } = activation;
        let code: string | null = null;
        if (["active", "paused"].includes(activation.status) && encrypted_code) {
          try { code = await decryptOwnerCode(encrypted_code, serviceRoleKey); } catch { code = null; }
        }
        if (!activation.redeemed_by) {
          return { ...safeActivation, code, redeemed_owner_name: null };
        }
        const { data: redeemedUserData, error: redeemedUserError } =
          await adminClient.auth.admin.getUserById(activation.redeemed_by);
        if (redeemedUserError || !redeemedUserData.user) {
          return { ...safeActivation, code, redeemed_owner_name: "تعذر جلب بيانات الحساب" };
        }
        const metadata = redeemedUserData.user.user_metadata ?? {};
        const metadataName = [
          metadata.full_name,
          metadata.name,
          metadata.display_name,
          metadata.fullName,
        ].find((value) => typeof value === "string" && value.trim().length > 0);
        return {
          ...safeActivation,
          code,
          redeemed_owner_name: metadataName?.trim() || redeemedUserData.user.email || "اسم غير متاح",
        };
      }));

      const { data: auditEvents, error: auditError } = await adminClient
        .from("owner_activation_audit_events")
        .select("id, activation_id, actor_user_id, action, previous_status, new_status, code_prefix, note, created_at")
        .order("created_at", { ascending: false })
        .limit(100);

      return respond(200, {
        ok: true,
        activations,
        audit_events: auditEvents ?? [],
        audit_warning: auditError ? "تعذر تحميل سجل التدقيق حالياً." : null,
      });
    }

    if (action === "delete") {
      const deleteId = typeof body.id === "string" ? body.id.trim() : "";
      if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(deleteId)) return respond(400, { error: "Invalid activation record" });
      const { data: prepared, error: prepareError } = await adminClient.from("owner_activation_codes")
        .update({ last_modified_by: userData.user.id })
        .eq("id", deleteId)
        .in("status", ["active", "paused", "revoked"])
        .select("id")
        .maybeSingle();
      if (prepareError) return respond(500, { error: "Could not prepare unused activation code deletion" });
      if (!prepared) return respond(409, { error: "Used or unavailable activation codes cannot be deleted" });

      const { data: deleted, error: deleteError } = await adminClient.from("owner_activation_codes")
        .delete().eq("id", deleteId).in("status", ["active", "paused", "revoked"]).select("id").maybeSingle();
      if (deleteError) return respond(500, { error: "Could not delete unused activation code" });
      if (!deleted) return respond(409, { error: "Used or unavailable activation codes cannot be deleted" });
      return respond(200, { ok: true, deleted_id: deleted.id });
    }

    const id = typeof body.id === "string" ? body.id.trim() : "";
    const nextStatus = typeof body.status === "string" ? body.status : "";
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)) {
      return respond(400, { error: "Invalid activation record" });
    }
    if (!["active", "paused", "revoked"].includes(nextStatus ?? "")) {
      return respond(400, { error: "Invalid activation status" });
    }
    const { data, error } = await adminClient
      .from("owner_activation_codes")
      .update({ status: nextStatus, updated_at: new Date().toISOString(), last_modified_by: userData.user.id })
      .eq("id", id)
      .in("status", ["active", "paused"])
      .select("id, code_prefix, status, updated_at")
      .maybeSingle();
    if (error) return respond(500, { error: "Could not update activation status" });
    if (!data) {
      return respond(409, { error: "This code is already redeemed, revoked, or unavailable" });
    }
    return respond(200, { ok: true, activation: data });
  } catch {
    return respond(500, { error: "Unexpected owner activation service error" });
  }
});
