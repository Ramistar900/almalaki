import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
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

function adminClient() {
  return createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
}

type MenuType = "store" | "restaurant" | "cafe";

function parseMenuType(value: unknown): MenuType | null {
  return value === "store" || value === "restaurant" || value === "cafe"
    ? value
    : null;
}

function isHiddenCategory(category: string, hidden: unknown): boolean {
  if (!Array.isArray(hidden)) return false;
  const normalized = category.trim().toLocaleLowerCase();
  return hidden.some((item) =>
    typeof item === "string" && item.trim().toLocaleLowerCase() === normalized
  );
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return respond(405, { error: "method_not_allowed" });

  if (!SUPABASE_URL || !SUPABASE_ANON_KEY || !SUPABASE_SERVICE_ROLE_KEY) {
    return respond(503, { error: "service_not_configured" });
  }

  let body: Record<string, unknown>;
  try {
    const raw = await req.text();
    if (raw.length > 8_000) return respond(413, { error: "request_too_large" });
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
      throw new Error("invalid_json");
    }
    body = parsed as Record<string, unknown>;
  } catch {
    return respond(400, { error: "invalid_request" });
  }

  const menuType = parseMenuType(body.menu_type);
  if (!menuType) {
    return respond(400, {
      error: "menu_type_required",
      allowed_menu_types: ["store", "restaurant", "cafe"],
    });
  }

  const authorization = req.headers.get("authorization") ?? "";
  const match = authorization.match(/^Bearer\s+(.+)$/i);
  if (!match) return respond(401, { error: "device_auth_required" });
  const deviceToken = match[1].trim();
  if (!deviceToken || deviceToken.length > 8192) {
    return respond(401, { error: "device_auth_invalid" });
  }

  try {
    const admin = adminClient();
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

    if (registrationError) {
      return respond(503, { error: "device_registration_unavailable" });
    }
    if (!registration) {
      return respond(403, { error: "device_registration_revoked" });
    }

    // Re-check the owner-managed ROYAL TV device registry on every request.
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
      return respond(403, { error: "device_registration_revoked" });
    }

    const restaurantId = registration.restaurant_id;
    const [restaurantResult, settingsResult, sectionsResult] = await Promise.all([
      admin.from("restaurants")
        .select("id, name, status")
        .eq("id", restaurantId)
        .maybeSingle(),
      admin.from("restaurant_interface_settings")
        .select("appearance_settings, theme_id, text_logo_text, updated_at")
        .eq("restaurant_id", restaurantId)
        .maybeSingle(),
      admin.from("customer_sections")
        .select("section_key, title, category_names, enabled, sort_order")
        .eq("restaurant_id", restaurantId)
        .eq("enabled", true)
        .order("sort_order", { ascending: true }),
    ]);

    if (restaurantResult.error) return respond(503, { error: "restaurant_lookup_unavailable" });
    if (!restaurantResult.data ||
        clean(restaurantResult.data.status, 32).toLowerCase() !== "active") {
      return respond(403, { error: "restaurant_unavailable" });
    }
    if (settingsResult.error || sectionsResult.error) {
      return respond(503, { error: "menu_settings_unavailable" });
    }

    const appearance = settingsResult.data?.appearance_settings &&
      typeof settingsResult.data.appearance_settings === "object"
      ? settingsResult.data.appearance_settings as Record<string, unknown>
      : {};
    const hiddenCategories = appearance.hidden_categories;
    const products: Array<Record<string, unknown>> = [];

    for (let offset = 0; ; offset += 500) {
      const page = await admin.from("products")
        .select("id, name, category, price, image_url, description, availability_status, stock_quantity, new_badge_until_ms, discount_enabled, discount_percent, is_featured")
        .eq("restaurant_id", restaurantId)
        .order("id", { ascending: true })
        .range(offset, offset + 499);

      if (page.error) return respond(503, { error: "menu_products_unavailable" });
      const rows = page.data ?? [];
      for (const product of rows) {
        const category = clean(product.category, 120);
        if (isHiddenCategory(category, hiddenCategories)) continue;

        const originalPrice = Number(product.price ?? 0);
        const discountEnabled = product.discount_enabled === true;
        const discountPercent = discountEnabled
          ? Math.max(0, Math.min(90, Math.trunc(Number(product.discount_percent ?? 0))))
          : 0;
        const effectivePrice = discountPercent > 0
          ? Math.round(originalPrice * (100 - discountPercent)) / 100
          : originalPrice;
        const availability = clean(product.availability_status, 32).toLowerCase();
        const badgeUntil = Number(product.new_badge_until_ms ?? 0);

        products.push({
          id: product.id,
          name: clean(product.name, 240),
          category,
          description: clean(product.description, 2000),
          image_url: clean(product.image_url, 2048) || null,
          original_price: originalPrice,
          effective_price: effectivePrice,
          discount_enabled: discountPercent > 0,
          discount_percent: discountPercent,
          availability_status: availability || "available",
          is_available: availability !== "unavailable" &&
            !(product.stock_quantity !== null && product.stock_quantity !== undefined && Number.isFinite(Number(product.stock_quantity)) && Number(product.stock_quantity) <= 0),
          stock_quantity: product.stock_quantity,
          is_new: badgeUntil > Date.now(),
          is_featured: product.is_featured === true,
        });
      }
      if (rows.length < 500) break;
    }

    const sections = (sectionsResult.data ?? []).map((section) => ({
      section_key: section.section_key,
      title: section.title,
      category_names: Array.isArray(section.category_names) ? section.category_names : [],
      sort_order: section.sort_order,
    }));

    const categorySet = new Set<string>();
    for (const product of products) {
      const category = clean(product.category, 120);
      if (category) categorySet.add(category);
    }

    const orderedCategories: string[] = [];
    for (const section of sections) {
      for (const category of section.category_names) {
        if (typeof category === "string" && categorySet.has(category) &&
            !orderedCategories.includes(category)) {
          orderedCategories.push(category);
        }
      }
    }
    for (const category of categorySet) {
      if (!orderedCategories.includes(category)) orderedCategories.push(category);
    }

    const groups = orderedCategories.map((category) => {
      const matchingSection = sections.find((section) =>
        section.category_names.includes(category)
      );
      return {
        category,
        title: matchingSection?.title || category,
        section_key: matchingSection?.section_key || null,
        products: products.filter((product) => product.category === category),
      };
    });

    const menuTitle = clean(appearance.menu_title, 120) ||
      (menuType === "store" ? "منتجاتنا" : "قائمة الطعام");
    const menuSubtitle = clean(appearance.menu_subtitle, 240);

    return respond(200, {
      restaurant: {
        id: restaurantResult.data.id,
        name: restaurantResult.data.name,
      },
      menu_type: menuType,
      menu: {
        title: menuTitle,
        subtitle: menuSubtitle,
        currency_label: clean(appearance.currency_label, 24) || "ل.س",
        sections,
        groups,
        product_count: products.length,
      },
      products,
      theme_id: clean(settingsResult.data?.theme_id, 80) || "royal",
      branding: {
        text_logo_text: clean(settingsResult.data?.text_logo_text, 120),
      },
      synced_at: new Date().toISOString(),
    });
  } catch (error) {
    console.error("[royal-tv-menu] request failed", {
      errorName: error instanceof Error ? error.name : "UnknownError",
    });
    return respond(500, { error: "menu_request_failed" });
  }
});
