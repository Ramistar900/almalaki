import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const DASHBOARD_ORIGIN = "https://ramistar900.github.io";

const corsHeaders = {
  "Access-Control-Allow-Origin": DASHBOARD_ORIGIN,
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Vary": "Origin",
};

function respond(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

function clean(value: unknown, max = 160): string {
  return typeof value === "string" ? value.trim().slice(0, max) : "";
}

function isUuid(value: string): boolean {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value);
}

async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest), (byte) =>
    byte.toString(16).padStart(2, "0")
  ).join("");
}

function makePassword(): string {
  return Array.from(crypto.getRandomValues(new Uint8Array(15)), (byte) =>
    byte.toString(16).padStart(2, "0")
  ).join("");
}

function ownerClient(accessToken: string) {
  return createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
    auth: { persistSession: false, autoRefreshToken: false },
    global: { headers: { Authorization: `Bearer ${accessToken}` } },
  });
}

function adminClient() {
  return createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
}

async function isRestaurantOwner(
  admin: ReturnType<typeof adminClient>,
  userId: string,
  restaurantId: string,
): Promise<boolean> {
  const { data, error } = await admin
    .from("restaurant_members")
    .select("restaurant_id")
    .eq("restaurant_id", restaurantId)
    .eq("user_id", userId)
    .eq("role", "owner")
    .eq("is_active", true)
    .maybeSingle();

  return !error && data !== null;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return respond(405, { error: "method_not_allowed" });

  if (!SUPABASE_URL || !SUPABASE_ANON_KEY || !SUPABASE_SERVICE_ROLE_KEY) {
    return respond(503, { error: "service_not_configured" });
  }

  const origin = req.headers.get("origin");
  if (origin && origin !== DASHBOARD_ORIGIN) {
    return respond(403, { error: "origin_not_allowed" });
  }

  let body: Record<string, unknown>;
  try {
    const raw = await req.text();
    if (raw.length > 8_000) return respond(413, { error: "request_too_large" });
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) throw new Error("invalid_json");
    body = parsed as Record<string, unknown>;
  } catch {
    return respond(400, { error: "invalid_request" });
  }

  let stage = "request_start";
  let action = clean(body.action, 32);
  try {
    stage = "admin_client_init";
    const admin = adminClient();

    if (action === "redeem") {
      stage = "redeem_validate";
      const activationCode = clean(body.activation_code, 64).toUpperCase().replace(/[\s-]/g, "");
      const deviceId = clean(body.device_id, 36).toLowerCase();
      const channelDeviceId = clean(body.channel_device_id, 80).toUpperCase();
      const deviceName = clean(body.device_name, 80);

      if (!/^ROYALSTORE[A-HJ-NP-Z2-9]{32}$/.test(activationCode) ||
          !isUuid(deviceId) ||
          !/^ROYAL-TV-[A-F0-9]{12}$/.test(channelDeviceId) ||
          deviceName.length < 1) {
        return respond(400, { error: "invalid_activation_request" });
      }

      // New owner-issued codes live in royal_tv_activation_codes. Older
      // permanent store codes remain accepted through the legacy registry.
      stage = "redeem_code_lookup";
      const codeHash = await sha256Hex(activationCode);
      const { data: activation, error: activationError } = await admin
        .from("royal_tv_activation_codes")
        .select("id, restaurant_id, expires_at")
        .eq("code_hash", codeHash)
        .maybeSingle();

      if (activationError) {
        return respond(503, { error: "activation_code_lookup_unavailable" });
      }

      let redeemAction: "redeem_royal_tv_activation_code" | "redeem_royal_tv_store_code";
      let licenseRestaurantId: string | null = null;

      if (activation) {
        if (activation.expires_at && new Date(activation.expires_at).getTime() <= Date.now()) {
          return respond(403, { error: "activation_code_invalid_or_used" });
        }
        redeemAction = "redeem_royal_tv_activation_code";
      } else {
        const { data: license, error: licenseError } = await admin
          .from("restaurant_license_codes")
          .select("restaurant_id, status")
          .eq("code_hash", codeHash)
          .maybeSingle();

        if (licenseError) {
          return respond(503, { error: "store_code_lookup_unavailable" });
        }
        if (!license || license.status !== "active") {
          return respond(403, { error: "activation_code_invalid_or_used" });
        }
        licenseRestaurantId = license.restaurant_id;
        redeemAction = "redeem_royal_tv_store_code";
      }

      stage = "create_device_auth_user";
      const email = `tv-${deviceId}-${crypto.randomUUID()}@royal-tv.invalid`;
      const password = makePassword();
      const { data: created, error: createError } =
        await admin.auth.admin.createUser({
          email,
          password,
          email_confirm: true,
          user_metadata: {
            royal_tv_device: true,
            royal_tv_device_id: deviceId,
          },
        });

      if (createError || !created.user) {
        console.error("[royal-tv-device-auth] device auth user creation failed", {
          stage, status: createError?.status ?? null, code: createError?.code ?? null,
          errorName: createError?.name ?? null,
        });
        return respond(503, { error: "device_registration_unavailable" });
      }

      stage = "redeem_database_rpc";
      const { data: redeemed, error: redeemError } = await admin.rpc(
        redeemAction,
        {
          p_code_hash: codeHash,
          p_device_id: deviceId,
          p_channel_device_id: channelDeviceId,
          p_device_name: deviceName,
          p_auth_user_id: created.user.id,
        },
      );

      if (redeemError || !Array.isArray(redeemed) || redeemed.length !== 1) {
        console.error("[royal-tv-device-auth] activation redemption RPC failed", {
          stage, code: redeemError?.code ?? null, message: redeemError?.message?.slice(0, 240) ?? null,
        });
        await admin.auth.admin.deleteUser(created.user.id);
        const message = redeemError?.message ?? "";
        if (message.includes("Device limit reached") ||
            message.includes("already assigned to an active TV")) {
          return respond(409, { error: "activation_code_already_assigned" });
        }
        if (message.includes("Device registration was revoked")) {
          return respond(403, { error: "device_registration_revoked" });
        }
        return respond(403, { error: "activation_code_invalid_or_used" });
      }

      if (licenseRestaurantId && redeemed[0].registered_restaurant_id !== licenseRestaurantId) {
        await admin.auth.admin.deleteUser(created.user.id);
        return respond(403, { error: "activation_code_invalid_or_used" });
      }

      stage = "create_device_session";
      const deviceAuth = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
        auth: { persistSession: false, autoRefreshToken: false },
      });
      const { data: signedIn, error: signInError } =
        await deviceAuth.auth.signInWithPassword({ email, password });

      if (signInError || !signedIn.session) {
        const revokedAt = new Date().toISOString();
        await admin.from("royal_tv_devices")
          .update({ revoked_at: revokedAt })
          .eq("device_id", deviceId)
          .is("revoked_at", null);
        await admin.from("restaurant_license_devices")
          .update({ status: "revoked", revoked_at: revokedAt })
          .eq("device_id", deviceId)
          .eq("app_id", "royaltv")
          .eq("status", "active");
        await admin.auth.admin.updateUserById(created.user.id, {
          ban_duration: "876000h",
        });
        return respond(503, { error: "device_session_creation_failed_request_new_code" });
      }

      const row = redeemed[0] as { registered_restaurant_id: string };
      return respond(200, {
        device_id: deviceId,
        restaurant_id: row.registered_restaurant_id,
        access_token: signedIn.session.access_token,
        refresh_token: signedIn.session.refresh_token,
        expires_in: signedIn.session.expires_in,
        token_type: signedIn.session.token_type,
      });
    }

    if (action === "tv_snapshot" || action === "tv_update_order_status") {
      const authorization = req.headers.get("authorization") ?? "";
      const match = authorization.match(/^Bearer\s+(.+)$/i);
      if (!match) return respond(401, { error: "device_auth_required" });
      const deviceToken = match[1].trim();
      if (!deviceToken || deviceToken.length > 8192) {
        return respond(401, { error: "device_auth_invalid" });
      }

      const { data: deviceUser, error: deviceAuthError } =
        await admin.auth.getUser(deviceToken);
      if (deviceAuthError || !deviceUser.user) {
        return respond(401, { error: "device_auth_invalid" });
      }

      const { data: registration, error: registrationError } = await admin
        .from("royal_tv_devices")
        .select("device_id, restaurant_id")
        .eq("auth_user_id", deviceUser.user.id)
        .is("revoked_at", null)
        .maybeSingle();

      if (registrationError) return respond(503, { error: "device_registration_unavailable" });
      if (!registration) return respond(403, { error: "device_registration_revoked" });

      // The Almalaki owner app revokes devices in restaurant_license_devices.
      // Check that canonical owner-managed registry before returning any data.
      const { data: ownerDevice, error: ownerDeviceError } = await admin
        .from("restaurant_license_devices")
        .select("status")
        .eq("restaurant_id", registration.restaurant_id)
        .eq("app_id", "royaltv")
        .eq("device_id", registration.device_id)
        .maybeSingle();

      if (ownerDeviceError) {
        return respond(503, { error: "owner_device_status_unavailable" });
      }
      if (ownerDevice && ownerDevice.status !== "active") {
        const revokedAt = new Date().toISOString();
        await admin.from("royal_tv_devices")
          .update({ revoked_at: revokedAt })
          .eq("device_id", registration.device_id)
          .is("revoked_at", null);
        await admin.auth.admin.updateUserById(deviceUser.user.id, {
          ban_duration: "876000h",
        });
        return respond(403, { error: "device_registration_revoked" });
      }

      const restaurantId = registration.restaurant_id;

      if (action === "tv_update_order_status") {
        const orderId = Number(body.order_id);
        const nextStatus = clean(body.status, 24);
        const allowedStatuses = new Set(["preparing", "ready", "completed", "cancelled"]);
        if (!Number.isSafeInteger(orderId) || orderId <= 0 || !allowedStatuses.has(nextStatus)) {
          return respond(400, { error: "invalid_order_update" });
        }

        const { data: currentOrder, error: currentOrderError } = await admin
          .from("orders")
          .select("id, status")
          .eq("id", orderId)
          .eq("restaurant_id", restaurantId)
          .maybeSingle();

        if (currentOrderError) return respond(503, { error: "order_status_update_unavailable" });
        if (!currentOrder) return respond(404, { error: "order_not_found_or_closed" });

        // A repeated authenticated peer command is idempotent after the
        // database update succeeds but before its LAN ACK reaches the sender.
        if (currentOrder.status === nextStatus) {
          return respond(200, { order_id: currentOrder.id, status: currentOrder.status });
        }

        const transitions: Record<string, string[]> = {
          new: ["preparing", "cancelled"],
          preparing: ["ready", "cancelled"],
          ready: ["completed", "cancelled"],
        };
        if (!(transitions[currentOrder.status] ?? []).includes(nextStatus)) {
          return respond(409, { error: "invalid_order_transition" });
        }

        const { data: updatedOrder, error: updateError } = await admin
          .from("orders")
          .update({ status: nextStatus })
          .eq("id", orderId)
          .eq("restaurant_id", restaurantId)
          .eq("status", currentOrder.status)
          .select("id, status")
          .maybeSingle();

        if (updateError) return respond(503, { error: "order_status_update_unavailable" });
        if (!updatedOrder) return respond(409, { error: "invalid_order_transition" });
        return respond(200, { order_id: updatedOrder.id, status: updatedOrder.status });
      }

      const productsPromise = (async () => {
        const allProducts: Array<{
          id: number; name: string; category: string; price: number;
          image_url: string | null; description: string | null;
          availability_status: string | null; stock_quantity: number | null;
          new_badge_until_ms: number | null; discount_enabled: boolean; discount_percent: number;
          is_featured: boolean;
        }> = [];
        for (let from = 0; ; from += 500) {
          const page = await admin.from("products")
            .select("id, name, category, price, image_url, description, availability_status, stock_quantity, new_badge_until_ms, discount_enabled, discount_percent, is_featured")
            .eq("restaurant_id", restaurantId)
            .order("id", { ascending: true })
            .range(from, from + 499);
          if (page.error) return { data: null, error: page.error };
          allProducts.push(...(page.data ?? []));
          if (!page.data || page.data.length < 500) {
            return { data: allProducts, error: null };
          }
        }
      })();

      const [restaurantResult, brandingResult, productsResult, sectionsResult, ordersResult] =
        await Promise.all([
          admin.from("restaurants")
            .select("id, name, status")
            .eq("id", restaurantId)
            .maybeSingle(),
          admin.from("restaurant_interface_settings")
            .select("news_text, active_logo_id, active_logo_name, active_logo_path, active_logo_animation, text_logo_text, text_logo_style, text_logo_font_size, theme_id, updated_at")
            .eq("restaurant_id", restaurantId)
            .maybeSingle(),
          productsPromise,
          admin.from("customer_sections")
            .select("section_key, title, category_names, enabled, sort_order")
            .eq("restaurant_id", restaurantId)
            .order("sort_order", { ascending: true }),
          admin.from("orders")
            .select("id, order_number, customer_name, customer_phone, delivery_address, fulfillment_type, total_amount, status, created_at, payment_method, payment_status")
            .eq("restaurant_id", restaurantId)
            .order("created_at", { ascending: false })
            .limit(500),
        ]);

      if (restaurantResult.error) {
        console.error("[royal-tv-device-auth] restaurant lookup failed", {
          stage: "tv_snapshot_restaurant_lookup",
          code: restaurantResult.error.code ?? null,
          message: restaurantResult.error.message?.slice(0, 200) ?? null,
        });
        return respond(503, { error: "restaurant_lookup_unavailable" });
      }
      if (!restaurantResult.data) {
        console.error("[royal-tv-device-auth] registered restaurant row missing", {
          stage: "tv_snapshot_restaurant_lookup",
        });
        return respond(403, { error: "restaurant_unavailable" });
      }
      if (clean(restaurantResult.data.status, 32).toLowerCase() !== "active") {
        console.error("[royal-tv-device-auth] registered restaurant is inactive", {
          stage: "tv_snapshot_restaurant_status",
          status: clean(restaurantResult.data.status, 32),
        });
        return respond(403, { error: "restaurant_unavailable" });
      }
      if (brandingResult.error || productsResult.error || sectionsResult.error || ordersResult.error) {
        return respond(503, { error: "store_content_unavailable" });
      }

      const orders = ordersResult.data ?? [];

      // Capture the upper identity watermark before reading the incremental
      // queue. Orders committed after this query receive a larger identity and
      // are therefore picked up by the next poll rather than skipped.
      const { data: maxOrderRow, error: maxOrderError } = await admin
        .from("orders")
        .select("id")
        .eq("restaurant_id", restaurantId)
        .order("id", { ascending: false })
        .limit(1)
        .maybeSingle();
      if (maxOrderError) return respond(503, { error: "store_order_cursor_unavailable" });
      const maxOrderId = Number(maxOrderRow?.id ?? 0);
      const requestedCursor = Number(body.last_order_id);
      const hasCursor = Number.isSafeInteger(requestedCursor) && requestedCursor >= 0;

      const newOrders: Array<{
        id: number; order_number: string; customer_name: string | null; customer_phone: string | null;
        delivery_address: string | null; fulfillment_type: string; total_amount: number; status: string; created_at: string;
        payment_method: string; payment_status: string;
      }> = [];

      if (hasCursor && maxOrderId > requestedCursor) {
        for (let from = 0; ; from += 500) {
          const page = await admin.from("orders")
            .select("id, order_number, customer_name, customer_phone, delivery_address, fulfillment_type, total_amount, status, created_at, payment_method, payment_status")
            .eq("restaurant_id", restaurantId)
            .gt("id", requestedCursor)
            .lte("id", maxOrderId)
            .order("id", { ascending: true })
            .range(from, from + 499);
          if (page.error) return respond(503, { error: "store_order_events_unavailable" });
          newOrders.push(...(page.data ?? []));
          if (!page.data || page.data.length < 500) break;
        }
      }

      const orderIds = orders.map((order) => order.id);
      let orderItems: Array<Record<string, unknown>> = [];
      if (orderIds.length > 0) {
        const rawOrderItems: Array<Record<string, unknown>> = [];
        for (let offset = 0; ; offset += 500) {
          const page = await admin
            .from("order_items")
            .select("id, order_id, product_id, product_name, unit_price, quantity, item_total")
            .eq("restaurant_id", restaurantId)
            .in("order_id", orderIds)
            .order("id", { ascending: true })
            .range(offset, offset + 499);
          if (page.error) return respond(503, { error: "store_order_items_unavailable" });
          rawOrderItems.push(...((page.data ?? []) as Array<Record<string, unknown>>));
          if (!page.data || page.data.length < 500) break;
        }

        const productIds = [...new Set(
          rawOrderItems
            .map((item) => Number(item.product_id))
            .filter((id) => Number.isSafeInteger(id) && id > 0),
        )];
        const productImageById = new Map<number, string | null>();
        for (let offset = 0; offset < productIds.length; offset += 500) {
          const page = await admin
            .from("products")
            .select("id, image_url")
            .eq("restaurant_id", restaurantId)
            .in("id", productIds.slice(offset, offset + 500));
          if (page.error) return respond(503, { error: "store_order_product_images_unavailable" });
          for (const product of page.data ?? []) {
            productImageById.set(Number(product.id), clean(product.image_url, 2048) || null);
          }
        }
        orderItems = rawOrderItems.map((item) => ({
          ...item,
          image_url: item.product_id == null
            ? null
            : productImageById.get(Number(item.product_id)) ?? null,
        }));
      }

      return respond(200, {
        restaurant: restaurantResult.data,
        branding: brandingResult.data ?? null,
        products: productsResult.data ?? [],
        sections: sectionsResult.data ?? [],
        orders,
        new_orders: newOrders,
        orders_cursor_id: maxOrderId,
        order_items: orderItems,
        synced_at: new Date().toISOString(),
      });
    }

    const authorization = req.headers.get("authorization") ?? "";
    const match = authorization.match(/^Bearer\s+(.+)$/i);
    if (!match) return respond(401, { error: "owner_auth_required" });
    const accessToken = match[1].trim();
    if (!accessToken || accessToken.length > 8192) return respond(401, { error: "owner_auth_required" });

    const owner = ownerClient(accessToken);
    const { data: userData, error: userError } = await owner.auth.getUser(accessToken);
    if (userError || !userData.user) return respond(401, { error: "owner_auth_invalid" });

    if (action === "issue_code") {
      const restaurantId = clean(body.restaurant_id, 36).toLowerCase();
      if (!isUuid(restaurantId)) return respond(400, { error: "invalid_restaurant" });

      // The issuance RPC performs the authoritative owner + active-restaurant
      // checks through private.is_restaurant_owner() using this owner's JWT.
      const { data, error } = await owner.rpc("issue_royal_tv_activation_code", {
        p_restaurant_id: restaurantId,
      });
      if (error || !Array.isArray(data) || data.length !== 1) {
        return respond(403, { error: "activation_issue_failed" });
      }
      return respond(200, {
        activation_code: data[0].activation_code,
        expires_at: data[0].expires_at,
      });
    }

    if (action === "list_devices") {
      const restaurantId = clean(body.restaurant_id, 36).toLowerCase();
      if (!isUuid(restaurantId)) return respond(400, { error: "invalid_restaurant" });

      if (!(await isRestaurantOwner(admin, userData.user.id, restaurantId))) {
        return respond(403, { error: "restaurant_owner_required" });
      }

      const { data, error } = await admin
        .from("royal_tv_devices")
        .select("device_id, channel_device_id, device_name, created_at, last_seen_at, revoked_at")
        .eq("restaurant_id", restaurantId)
        .order("created_at", { ascending: false });
      if (error) return respond(503, { error: "device_list_unavailable" });
      return respond(200, { devices: data ?? [] });
    }

    if (action === "revoke_device") {
      const deviceId = clean(body.device_id, 36).toLowerCase();
      if (!isUuid(deviceId)) return respond(400, { error: "invalid_device" });

      const { data: device, error: lookupError } = await admin
        .from("royal_tv_devices")
        .select("device_id, restaurant_id, auth_user_id, revoked_at")
        .eq("device_id", deviceId)
        .maybeSingle();
      if (lookupError || !device) return respond(404, { error: "device_not_found" });

      if (!(await isRestaurantOwner(admin, userData.user.id, device.restaurant_id))) {
        return respond(403, { error: "restaurant_owner_required" });
      }
      if (device.revoked_at) return respond(409, { error: "device_already_revoked" });

      const revokedAt = new Date().toISOString();
      const { error: revokeError } = await admin
        .from("royal_tv_devices")
        .update({ revoked_at: revokedAt })
        .eq("device_id", deviceId)
        .is("revoked_at", null);
      if (revokeError) return respond(503, { error: "device_revoke_failed" });

      // Prevent future token refreshes. An already-open Realtime socket may
      // retain its join authorization until its current JWT expires; the owner
      // publisher must re-check active registration on each fresh channel join.
      const { error: banError } = await admin.auth.admin.updateUserById(
        device.auth_user_id,
        { ban_duration: "876000h" },
      );
      if (banError) return respond(503, { error: "device_revoked_but_session_ban_pending" });

      return respond(200, { revoked: true, revoked_at: revokedAt });
    }

    return respond(400, { error: "unknown_action" });
  } catch (error) {
    // Log only the operation stage and error class; never log codes, passwords, tokens, or request bodies.
    console.error("[royal-tv-device-auth] request failed", {
      action, stage,
      errorName: error instanceof Error ? error.name : "UnknownError",
    });
    return respond(500, { error: "request_failed" });
  }
});
