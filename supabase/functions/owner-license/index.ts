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
  let bits = 0, value = 0, output = "";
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
  return "ROYAL-STORE-" + (raw.match(/.{1,4}/g) ?? []).join("-");
}

async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(normalizeCode(value)));
  return Array.from(new Uint8Array(digest)).map((byte) => byte.toString(16).padStart(2, "0")).join("");
}

function toBase64(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary);
}

function fromBase64(value: string): Uint8Array {
  return Uint8Array.from(atob(value), (char) => char.charCodeAt(0));
}

async function encryptionKey(secret: string): Promise<CryptoKey> {
  const raw = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("royal-store-code-encryption:" + secret));
  return crypto.subtle.importKey("raw", raw, { name: "AES-GCM" }, false, ["encrypt", "decrypt"]);
}

async function encryptCode(code: string, secret: string): Promise<string> {
  const key = await encryptionKey(secret);
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const encrypted = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, new TextEncoder().encode(code));
  const packed = new Uint8Array(iv.length + encrypted.byteLength);
  packed.set(iv, 0);
  packed.set(new Uint8Array(encrypted), iv.length);
  return toBase64(packed);
}

async function decryptCode(value: string, secret: string): Promise<string> {
  const packed = fromBase64(value);
  if (packed.length < 29) throw new Error("Stored store code is invalid");
  const key = await encryptionKey(secret);
  const plain = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: packed.slice(0, 12) }, key, packed.slice(12),
  );
  return new TextDecoder().decode(plain);
}

function sessionIdFromAccessToken(accessToken: string): string {
  const payloadSegment = accessToken.split(".")[1];
  if (!payloadSegment) throw new Error("Invalid owner session token");
  const base64 = payloadSegment.replace(/-/g, "+").replace(/_/g, "/");
  const payload = JSON.parse(atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, "=")));
  const sessionId = typeof payload.session_id === "string" ? payload.session_id : "";
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89abAB][0-9a-f]{3}-[0-9a-f]{12}$/i.test(sessionId)) {
    throw new Error("Owner session identifier is missing");
  }
  return sessionId;
}

function deviceFields(body: Record<string, unknown>) {
  const deviceId = typeof body.device_id === "string" ? body.device_id.trim() : "";
  const deviceLabel = typeof body.device_label === "string" ? body.device_label.trim() : "Android device";
  if (deviceId.length < 8 || deviceId.length > 120) throw new Error("Invalid device identifier");
  return { deviceId, deviceLabel: deviceLabel.slice(0, 80) || "Android device" };
}

Deno.serve(async (req: Request): Promise<Response> => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return respond(405, { error: "Method not allowed" });

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceRoleKey) {
      return respond(503, { error: "Store license service is not configured" });
    }

    let body: Record<string, unknown>;
    try {
      const parsed = await req.json();
      if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) return respond(400, { error: "Invalid JSON body" });
      body = parsed as Record<string, unknown>;
    } catch {
      return respond(400, { error: "Invalid JSON body" });
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const action = typeof body.action === "string" ? body.action : "";

    if (action === "activate_royaltv" || action === "tv_orders" || action === "tv_validate" || action === "tv_sync") {
      const code = typeof body.code === "string" ? body.code.trim() : "";
      const fields = deviceFields(body);
      if (code.length < 20 || code.length > 100) {
        return respond(400, { error_code: "invalid_store_code", error: "أدخل رمز متجر صحيحاً." });
      }
      const codeHash = await sha256Hex(code);
      const { data: license, error: licenseError } = await adminClient
        .from("restaurant_license_codes").select("restaurant_id, status")
        .eq("code_hash", codeHash).maybeSingle();
      if (licenseError) {
        return respond(500, { error_code: "license_lookup_failed", error: "تعذر التحقق من رمز المتجر حالياً." });
      }
      if (!license) {
        return respond(403, { error_code: "invalid_store_code", error: "رمز المتجر غير صحيح." });
      }
      if (license.status !== "active") {
        return respond(403, { error_code: "store_code_inactive", error: "رمز المتجر موقوف." });
      }

      const { data: registration, error: registrationError } = await adminClient.rpc(
        "register_restaurant_license_device",
        {
          p_user_id: null,
          p_restaurant_id: license.restaurant_id,
          p_app_id: "royaltv",
          p_device_id: fields.deviceId,
          p_device_label: fields.deviceLabel,
          p_code_hash: codeHash,
        },
      );
      if (registrationError) {
        if (registrationError.message.includes("Device registration was revoked")) {
          return respond(403, {
            error_code: "device_revoked",
            error: "تم إلغاء ربط هذا التلفاز من المالك. أدخل الرمز على تلفاز بديل بعد إلغاء الجهاز القديم.",
          });
        }
        if (registrationError.message.includes("Device limit reached")) {
          return respond(403, {
            error_code: "device_limit_reached",
            error: "تم استخدام جهاز ROYAL TV المسموح لهذا المتجر. ألغِ ربط الجهاز القديم أولاً لربط تلفاز بديل.",
          });
        }
        return respond(500, {
          error_code: "device_registration_failed",
          error: "تعذر تسجيل جهاز ROYAL TV. حاول مرة أخرى.",
        });
      }
      const registrationRow = Array.isArray(registration) ? registration[0] : registration;
      if (action === "tv_sync") {
        const [{ data: restaurant, error: restaurantError }, { data: products, error: productsError }, { data: interfaceSettings, error: settingsError }] = await Promise.all([
          adminClient.from("restaurants").select("id, name, status").eq("id", license.restaurant_id).eq("status", "active").maybeSingle(),
          adminClient.from("products").select("*").eq("restaurant_id", license.restaurant_id).order("id", { ascending: true }),
          adminClient.from("restaurant_interface_settings").select("*").eq("restaurant_id", license.restaurant_id).maybeSingle(),
        ]);
        if (restaurantError || productsError || settingsError || !restaurant) {
          return respond(500, { error: "تعذر مزامنة هوية المتجر ومحتواه وإعداداته." });
        }
        return respond(200, {
          ok: true,
          restaurant,
          products: products ?? [],
          interface_settings: interfaceSettings ?? null,
          synced_at: new Date().toISOString(),
        });
      }

      if (action !== "tv_orders") {
        return respond(200, {
          ok: true,
          restaurant_id: registrationRow?.registered_restaurant_id,
          restaurant_name: registrationRow?.registered_restaurant_name,
          device_count: registrationRow?.registered_device_count,
          device_limit: registrationRow?.registered_device_limit,
        });
      }

      const { data: orders, error: ordersError } = await adminClient
        .from("orders")
        .select("id, order_number, customer_name, customer_phone, delivery_address, fulfillment_type, total_amount, status, created_at, order_items!order_items_order_restaurant_fkey(id, product_name, quantity, unit_price, item_total)")
        .eq("restaurant_id", license.restaurant_id)
        .is("archived_at", null)
        .order("id", { ascending: false })
        .limit(30);
      if (ordersError) return respond(500, { error: "تعذر تحميل طلبات المتجر." });
      return respond(200, { ok: true, restaurant_id: license.restaurant_id, orders: orders ?? [] });
    }

    const authorization = req.headers.get("Authorization") ?? "";
    const bearer = authorization.match(/^Bearer\s+(.+)$/i);
    if (!bearer) return respond(401, { error: "Authentication required" });
    const accessToken = bearer[1];
    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: "Bearer " + accessToken } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: userData, error: userError } = await userClient.auth.getUser(accessToken);
    if (userError || !userData.user) return respond(401, { error: "Invalid or expired session" });

    let sessionId: string;
    try {
      sessionId = sessionIdFromAccessToken(accessToken);
    } catch {
      return respond(401, { error: "Invalid owner session" });
    }

    // The transfer and initial registration actions are allowed to establish the
    // new active session. Every other owner-license action requires this exact
    // JWT session to be the currently registered Almalaki installation.
    if (!["owner_transfer_devices", "owner_transfer_device", "owner_recover_same_device_devices", "owner_recover_same_device", "register_almalaki_device"].includes(action)) {
      const { data: activeSessionDevice, error: activeSessionError } = await adminClient
        .from("restaurant_license_devices")
        .select("id")
        .eq("app_id", "almalaki")
        .eq("status", "active")
        .eq("session_id", sessionId)
        .limit(1)
        .maybeSingle();
      if (activeSessionError || !activeSessionDevice) {
        return respond(403, { error: "تم تعطيل جلسة هذا الجهاز. سجّل الدخول من جهاز المالك النشط." });
      }
    }

    if (action === "owner_transfer_devices" || action === "owner_transfer_device" || action === "owner_recover_same_device_devices" || action === "owner_recover_same_device") {
      const code = typeof body.code === "string" ? body.code.trim() : "";
      const fields = action === "owner_transfer_device" || action === "owner_recover_same_device" ? deviceFields(body) : null;
      if (code.length < 20 || code.length > 100) {
        return respond(400, { error: "أدخل رمز تفعيل المالك الأصلي الصادر من المطوّر." });
      }
      const codeHash = await sha256Hex(code);
      const { data: activation, error: activationError } = await adminClient
        .from("owner_activation_codes")
        .select("id, status, redeemed_by, restaurant_id")
        .eq("code_hash", codeHash)
        .maybeSingle();
      if (activationError) return respond(500, { error: "تعذر التحقق من رمز المالك حالياً." });
      if (!activation || activation.status !== "redeemed" || activation.redeemed_by !== userData.user.id) {
        return respond(403, { error: "رمز المالك غير صحيح أو لا يخص حساب Gmail هذا." });
      }

      const { data: memberships, error: membershipsError } = await adminClient
        .from("restaurant_members")
        .select("restaurant_id")
        .eq("user_id", userData.user.id)
        .eq("role", "owner")
        .eq("is_active", true);
      if (membershipsError || !memberships?.length) {
        return respond(403, { error: "لا يوجد متجر مالك نشط مرتبط بهذا الحساب." });
      }
      const restaurantIds = memberships.map((item) => item.restaurant_id);
      const { data: devices, error: devicesError } = await adminClient
        .from("restaurant_license_devices")
        .select("device_id, device_label, last_seen_at, restaurant_id")
        .in("restaurant_id", restaurantIds)
        .eq("app_id", "almalaki")
        .eq("status", "active")
        .order("last_seen_at", { ascending: false });
      if (devicesError) return respond(500, { error: "تعذر تحميل الجهاز القديم." });

      if (action === "owner_transfer_devices" || action === "owner_recover_same_device_devices") {
        if (!devices?.length) {
          return respond(409, { error: "لا يوجد جهاز قديم نشط لتعطيله. استخدم تسجيل الدخول العادي إذا كان هذا أول جهاز." });
        }
        const uniqueDevices = (devices ?? []).filter((device, index, all) =>
          all.findIndex((candidate) => candidate.device_id === device.device_id) === index
        );
        return respond(200, {
          ok: true,
          devices: uniqueDevices.map((device) => ({
            device_id: device.device_id,
            device_label: device.device_label,
            last_seen_at: device.last_seen_at,
          })),
        });
      }

      if (!devices?.length) {
        return respond(409, { error: "لا يوجد جهاز قديم نشط لتعطيله. لم يتم تفعيل الجهاز الجديد." });
      }
      const { data: revokedCount, error: transferError } = await adminClient.rpc(
        "transfer_owner_almalaki_device",
        {
          p_user_id: userData.user.id,
          p_new_device_id: fields!.deviceId,
          p_device_label: fields!.deviceLabel,
          p_session_id: sessionId,
        },
      );
      if (transferError || typeof revokedCount !== "number" || revokedCount < 1) {
        return respond(409, {
          error: "تعذر تعطيل الجهاز القديم وتفعيل الجديد. لم يتغير الترخيص؛ حاول مجدداً.",
        });
      }
      return respond(200, { ok: true, transferred: true, revoked_device_count: revokedCount });
    }

    if (action === "list_royaltv_devices" || action === "revoke_royaltv_device") {
      const restaurantId = typeof body.restaurant_id === "string" ? body.restaurant_id.trim() : "";
      if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(restaurantId)) {
        return respond(400, { error: "Invalid restaurant" });
      }
      if (action === "list_royaltv_devices") {
        const { data, error } = await adminClient.rpc("list_restaurant_royaltv_devices", {
          p_user_id: userData.user.id,
          p_restaurant_id: restaurantId,
        });
        if (error) return respond(403, { error: "تعذر تحميل أجهزة ROYAL TV لهذا المتجر." });
        return respond(200, { ok: true, devices: data ?? [] });
      }
      const deviceId = typeof body.device_id === "string" ? body.device_id.trim() : "";
      if (deviceId.length < 8 || deviceId.length > 120) return respond(400, { error: "Invalid device identifier" });
      const { data, error } = await adminClient.rpc("revoke_restaurant_royaltv_device", {
        p_user_id: userData.user.id,
        p_restaurant_id: restaurantId,
        p_device_id: deviceId,
      });
      if (error || data !== true) return respond(404, { error: "الجهاز غير مرتبط بهذا المتجر أو سبق إلغاء ربطه." });
      return respond(200, { ok: true, revoked: true });
    }

    if (action === "register_almalaki_device") {
      const fields = deviceFields(body);
      const { data: memberships, error: membershipsError } = await adminClient
        .from("restaurant_members").select("restaurant_id")
        .eq("user_id", userData.user.id).eq("role", "owner").eq("is_active", true);
      if (membershipsError || !memberships?.length) return respond(403, { error: "لا يوجد متجر مالك مرتبط بهذا الحساب." });
      const registered = [];
      for (const membership of memberships) {
        const { data, error } = await adminClient.rpc("register_almalaki_owner_session", {
          p_user_id: userData.user.id,
          p_restaurant_id: membership.restaurant_id,
          p_device_id: fields.deviceId,
          p_device_label: fields.deviceLabel,
          p_session_id: sessionId,
        });
        if (error) {
          const message = error.message.includes("mandatory transfer") || error.message.includes("Device limit reached")
            ? "هذا الحساب مفعّل على جهاز آخر. استخدم «نقل حسابي إلى جهاز جديد» وعطّل الجهاز القديم أولاً."
            : "تعذر تسجيل جهاز تطبيق الملكي لهذا المتجر.";
          return respond(403, { error: message });
        }
        registered.push(Array.isArray(data) ? data[0] : data);
      }
      return respond(200, { ok: true, registered });
    }

    if (action === "get_code") {
      const restaurantId = typeof body.restaurant_id === "string" ? body.restaurant_id.trim() : "";
      if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(restaurantId)) {
        return respond(400, { error: "Invalid restaurant" });
      }
      const code = formatCode(base32(crypto.getRandomValues(new Uint8Array(20))));
      const codeHash = await sha256Hex(code);
      const ciphertext = await encryptCode(code, serviceRoleKey);
      const { data, error } = await adminClient.rpc("ensure_restaurant_license_code", {
        p_user_id: userData.user.id,
        p_restaurant_id: restaurantId,
        p_code_hash: codeHash,
        p_code_ciphertext: ciphertext,
        p_code_prefix: code.slice(0, 20),
      });
      if (error) return respond(403, { error: "تعذر تحميل رمز المتجر. تأكد من صلاحية مالك المتجر." });
      const row = Array.isArray(data) ? data[0] : data;
      if (!row || row.returned_status !== "active") return respond(403, { error: "رمز المتجر موقوف. تواصل مع المطوّر." });
      const storedCode = await decryptCode(row.returned_code_ciphertext, serviceRoleKey);
      return respond(200, { ok: true, code: storedCode, code_prefix: row.returned_code_prefix });
    }

    return respond(400, { error: "Unsupported action" });
  } catch (error) {
    return respond(500, { error: error instanceof Error ? error.message : "Unexpected store license service error" });
  }
});
