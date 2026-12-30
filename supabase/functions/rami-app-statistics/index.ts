import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store",
};

const CENTRAL_AUTH_URL = "https://ymujjcdsdclptbpgckll.supabase.co";
const CENTRAL_PUBLISHABLE_KEY = "sb_publishable_rltTQCQ_SlGkj_eRecMVaQ_gu-Sw_bW";
const ALMALAKI_PUBLISHABLE_KEY = "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd";
const ALLOWED_CENTRAL_USER_IDS = new Set([
  "72867cb4-7811-49a8-a3db-56a8c474deed",
]);

function reply(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

function bearerToken(req: Request): string | null {
  const value = req.headers.get("authorization") ?? "";
  const match = value.match(/^Bearer\s+([A-Za-z0-9._~-]+)$/i);
  return match?.[1] ?? null;
}

async function isAuthorizedCentralOwner(req: Request): Promise<boolean> {
  const token = bearerToken(req);
  if (!token) return false;

  const response = await fetch(CENTRAL_AUTH_URL + "/auth/v1/user", {
    method: "GET",
    headers: {
      "apikey": CENTRAL_PUBLISHABLE_KEY,
      "Authorization": "Bearer " + token,
      "Accept": "application/json",
    },
  });
  if (!response.ok) return false;

  const user = await response.json();
  return typeof user?.id === "string" &&
    ALLOWED_CENTRAL_USER_IDS.has(user.id) &&
    user.is_anonymous !== true;
}

async function fetchPagedRows(
  baseUrl: string,
  serviceKey: string,
  table: string,
  field: string,
  filters: Record<string, string>,
): Promise<string[]> {
  const values: string[] = [];
  const pageSize = 1000;

  for (let page = 0; page < 50; page++) {
    const params = new URLSearchParams({
      select: field,
      order: field + ".asc",
      limit: String(pageSize),
      offset: String(page * pageSize),
    });
    for (const [key, value] of Object.entries(filters)) params.set(key, value);

    const response = await fetch(baseUrl + "/rest/v1/" + table + "?" + params.toString(), {
      headers: {
        "apikey": serviceKey,
        "Authorization": "Bearer " + serviceKey,
        "Accept": "application/json",
      },
    });
    if (!response.ok) {
      throw new Error("Could not read application user links from " + table + " (HTTP " + response.status + ").");
    }

    const rows = await response.json();
    if (!Array.isArray(rows)) throw new Error("Unexpected table response for " + table + ".");
    for (const row of rows) {
      const id = row?.[field];
      if (typeof id === "string" && id.length > 0) values.push(id);
    }
    if (rows.length < pageSize) return values;
  }

  throw new Error("Pagination safety limit reached for " + table + ".");
}

async function fetchAuthUsers(baseUrl: string, serviceKey: string): Promise<Record<string, unknown>[]> {
  const users: Record<string, unknown>[] = [];
  const pageSize = 1000;

  for (let page = 1; page <= 50; page++) {
    const response = await fetch(
      baseUrl + "/auth/v1/admin/users?page=" + page + "&per_page=" + pageSize,
      {
        headers: {
          "apikey": serviceKey,
          "Authorization": "Bearer " + serviceKey,
          "Accept": "application/json",
        },
      },
    );
    if (!response.ok) {
      throw new Error("Could not read registered account totals (HTTP " + response.status + ").");
    }
    const payload = await response.json();
    const batch = Array.isArray(payload?.users) ? payload.users : null;
    if (!batch) throw new Error("Unexpected authentication users response.");
    users.push(...batch);
    if (batch.length < pageSize) return users;
  }

  throw new Error("Authentication user pagination safety limit reached.");
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return reply(405, { error: "Method not allowed." });

  if (req.headers.get("apikey") !== ALMALAKI_PUBLISHABLE_KEY) {
    return reply(401, { error: "A valid application API key is required." });
  }

  try {
    if (!await isAuthorizedCentralOwner(req)) {
      return reply(403, { error: "Statistics access is restricted to the authorized RAMI developer account." });
    }

    const baseUrlRaw = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    if (!baseUrlRaw || !serviceKey) {
      console.error("Application statistics service configuration is missing.");
      return reply(503, { error: "Application statistics are temporarily unavailable." });
    }
    const baseUrl = baseUrlRaw.replace(/\/$/, "");

    const [authUsers, restaurantMembers, customerProfiles, royalTvDevices] = await Promise.all([
      fetchAuthUsers(baseUrl, serviceKey),
      fetchPagedRows(baseUrl, serviceKey, "restaurant_members", "user_id", { user_id: "not.is.null" }),
      fetchPagedRows(baseUrl, serviceKey, "customer_profiles", "user_id", { user_id: "not.is.null" }),
      fetchPagedRows(baseUrl, serviceKey, "royal_tv_devices", "auth_user_id", {
        auth_user_id: "not.is.null",
        revoked_at: "is.null",
      }),
    ]);

    const registeredUsers = authUsers.filter((user) =>
      user.deleted_at == null && user.is_anonymous !== true &&
      typeof user.id === "string"
    );
    const userById = new Map<string, Record<string, unknown>>(
      registeredUsers.map((user) => [String(user.id), user]),
    );
    const now = Date.now();
    const activeIds = new Set(
      registeredUsers
        .filter((user) => {
          const lastSignIn = typeof user.last_sign_in_at === "string"
            ? Date.parse(user.last_sign_in_at)
            : Number.NaN;
          return Number.isFinite(lastSignIn) && lastSignIn >= now - 30 * 24 * 60 * 60 * 1000;
        })
        .map((user) => String(user.id)),
    );

    const almalakiIds = new Set(
      [...restaurantMembers, ...customerProfiles].filter((id) => userById.has(id)),
    );
    const royalTvIds = new Set(royalTvDevices.filter((id) => userById.has(id)));
    const combinedIds = new Set([...almalakiIds, ...royalTvIds]);
    const overlapIds = [...almalakiIds].filter((id) => royalTvIds.has(id));

    return reply(200, {
      ok: true,
      checked_at: new Date(now).toISOString(),
      project_summary: {
        registered_users: registeredUsers.length,
        active_registered_users_30d: activeIds.size,
        anonymous_users_excluded: authUsers.filter((user) =>
          user.deleted_at == null && user.is_anonymous === true
        ).length,
        app_associated_users: combinedIds.size,
        unassigned_registered_users: Math.max(0, registeredUsers.length - combinedIds.size),
        overlap_users: overlapIds.length,
      },
      apps: {
        almalaki: {
          registered_users: almalakiIds.size,
          active_registered_users_30d: [...almalakiIds].filter((id) => activeIds.has(id)).length,
          user_source: "restaurant_members + customer_profiles (distinct user_id)",
        },
        royaltv: {
          registered_users: royalTvIds.size,
          active_registered_users_30d: [...royalTvIds].filter((id) => activeIds.has(id)).length,
          user_source: "royal_tv_devices (distinct non-revoked auth_user_id)",
        },
      },
    });
  } catch (error) {
    console.error("Application statistics request failed", String(error));
    return reply(502, { error: "Unable to load verified application account statistics." });
  }
});
