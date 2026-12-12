#!/usr/bin/env bash
set -euo pipefail

# supabase status -o env emits shell-style quoted assignments. Values written
# through GITHUB_ENV may retain those quotes, so normalize them before curl/psql.
unquote_env_value() {
  local name="$1"
  local value="${!name}"
  if [[ "${value:0:1}" == '"' && "${value: -1}" == '"' ]]; then
    value="${value:1:${#value}-2}"
  fi
  printf -v "$name" '%s' "$value"
  export "$name"
}

for name in API_URL DB_URL ANON_KEY SERVICE_ROLE_KEY; do
  if [[ -n "${!name:-}" ]]; then
    unquote_env_value "$name"
  fi
done

: "${API_URL:?Supabase API_URL missing; run supabase status -o env}"
: "${DB_URL:?Supabase DB_URL missing; run supabase status -o env}"
: "${ANON_KEY:?Supabase ANON_KEY missing; run supabase status -o env}"
: "${SERVICE_ROLE_KEY:?Supabase SERVICE_ROLE_KEY missing; run supabase status -o env}"

tmp_dir="$(mktemp -d)"
png_file="$tmp_dir/pixel.png"
body_file="$tmp_dir/response.json"
owner_a_id=""
owner_b_id=""
owner_a_token=""
owner_b_token=""
restaurant_a="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
restaurant_b="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"

cleanup() {
  local paths='["'"${restaurant_a}"'/owner-a.png","'"${restaurant_b}"'/owner-b.png","'"${restaurant_b}"'/cross-tenant.png","'"${restaurant_a}"'/backgrounds/owner-a-background.png","'"${restaurant_a}"'/backgrounds/cross-tenant.png","'"${restaurant_b}"'/backgrounds/owner-b-background.png","legacy-root.png"]'
  curl -sS -X DELETE "$API_URL/storage/v1/object/product-images" \
    -H "apikey: $SERVICE_ROLE_KEY" \
    -H "Authorization: Bearer $SERVICE_ROLE_KEY" \
    -H "Content-Type: application/json" \
    -d "{\"prefixes\":$paths}" >/dev/null 2>&1 || true

  if [[ -n "$owner_a_id" ]]; then
    curl -sS -X DELETE "$API_URL/auth/v1/admin/users/$owner_a_id" \
      -H "apikey: $SERVICE_ROLE_KEY" \
      -H "Authorization: Bearer $SERVICE_ROLE_KEY" >/dev/null 2>&1 || true
  fi
  if [[ -n "$owner_b_id" ]]; then
    curl -sS -X DELETE "$API_URL/auth/v1/admin/users/$owner_b_id" \
      -H "apikey: $SERVICE_ROLE_KEY" \
      -H "Authorization: Bearer $SERVICE_ROLE_KEY" >/dev/null 2>&1 || true
  fi

  PGHOST=127.0.0.1 PGPORT=55432 PGUSER=postgres PGPASSWORD=postgres PGDATABASE=postgres psql -v ON_ERROR_STOP=1 -c \
    "DELETE FROM public.restaurants WHERE id IN ('$restaurant_a'::uuid, '$restaurant_b'::uuid);" \
    >/dev/null 2>&1 || true
  rm -rf "$tmp_dir"
}
trap cleanup EXIT

# A tiny valid PNG used only for local Storage API authorization checks.
printf '%s' 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p2sAAAAASUVORK5CYII=' | base64 -d > "$png_file"

create_user() {
  local email="$1"
  local response
  response="$(curl -fsS -X POST "$API_URL/auth/v1/admin/users" \
    -H "apikey: $SERVICE_ROLE_KEY" \
    -H "Authorization: Bearer $SERVICE_ROLE_KEY" \
    -H "Content-Type: application/json" \
    -d "{\"email\":\"$email\",\"password\":\"TenantTest-2026!\",\"email_confirm\":true}")"
  printf '%s' "$response" | jq -er '.id'
}

sign_in() {
  local email="$1"
  local response
  response="$(curl -fsS -X POST "$API_URL/auth/v1/token?grant_type=password" \
    -H "apikey: $ANON_KEY" \
    -H "Content-Type: application/json" \
    -d "{\"email\":\"$email\",\"password\":\"TenantTest-2026!\"}")"
  printf '%s' "$response" | jq -er '.access_token'
}

# Strict owner RLS binds each API JWT to the active Almalaki device session.
# Read the session_id from the signed-in JWT so the fixture mirrors a real app session.
jwt_session_id() {
  local token="$1"
  local payload
  local remainder
  payload="$(printf '%s' "$token" | cut -d '.' -f 2 | tr '_-' '/+')"
  remainder=$((${#payload} % 4))
  if [[ "$remainder" -eq 2 ]]; then payload+="=="
  elif [[ "$remainder" -eq 3 ]]; then payload+="="
  elif [[ "$remainder" -ne 0 ]]; then
    echo "Invalid JWT payload encoding" >&2
    return 1
  fi
  printf '%s' "$payload" | base64 -d 2>/dev/null | jq -er '.session_id'
}

http_status() {
  curl -sS -o "$body_file" -w '%{http_code}' "$@"
}

assert_success() {
  local label="$1"
  shift
  local status
  status="$(http_status "$@")"
  if [[ ! "$status" =~ ^2 ]]; then
    echo "FAIL: $label returned HTTP $status"
    cat "$body_file"
    exit 1
  fi
  echo "PASS: $label (HTTP $status)"
}

assert_denied() {
  local label="$1"
  shift
  local status
  status="$(http_status "$@")"
  if [[ "$status" =~ ^2 ]]; then
    echo "FAIL: $label unexpectedly returned HTTP $status"
    cat "$body_file"
    exit 1
  fi
  echo "PASS: $label denied (HTTP $status)"
}

# Create a clean public test bucket through the Storage API.
assert_success "create product-images bucket" \
  -X POST "$API_URL/storage/v1/bucket" \
  -H "apikey: $SERVICE_ROLE_KEY" \
  -H "Authorization: Bearer $SERVICE_ROLE_KEY" \
  -H "Content-Type: application/json" \
  -d '{"id":"product-images","name":"product-images","public":true,"file_size_limit":10485760,"allowed_mime_types":["image/jpeg","image/png","image/webp"]}'

owner_a_email="tenant-owner-a-$(cat /proc/sys/kernel/random/uuid)@example.invalid"
owner_b_email="tenant-owner-b-$(cat /proc/sys/kernel/random/uuid)@example.invalid"
owner_a_id="$(create_user "$owner_a_email")"
owner_b_id="$(create_user "$owner_b_email")"
owner_a_token="$(sign_in "$owner_a_email")"
owner_b_token="$(sign_in "$owner_b_email")"
owner_a_session="$(jwt_session_id "$owner_a_token")"
owner_b_session="$(jwt_session_id "$owner_b_token")"

# Both owners receive one active Almalaki device bound to the exact session
# represented by their Storage API bearer token. This preserves strict RLS;
# the test does not bypass authorization or weaken the production policies.
psql "$DB_URL" -v ON_ERROR_STOP=1 \
  -v owner_a="$owner_a_id" -v owner_b="$owner_b_id" \
  -v session_a="$owner_a_session" -v session_b="$owner_b_session" <<SQL
INSERT INTO public.restaurants (id, name, status, created_at) VALUES
  ('$restaurant_a'::uuid, 'Storage Tenant A', 'active', '2020-01-01T00:00:00Z'),
  ('$restaurant_b'::uuid, 'Storage Tenant B', 'active', '2021-01-01T00:00:00Z');

INSERT INTO public.restaurant_members (restaurant_id, user_id, role, is_active) VALUES
  ('$restaurant_a'::uuid, :'owner_a'::uuid, 'owner', true),
  ('$restaurant_b'::uuid, :'owner_b'::uuid, 'owner', true);

-- Register each test owner through the same service-role RPC used by the app.
SET ROLE service_role;
SELECT set_config('request.jwt.claim.role', 'service_role', false);
SELECT set_config('request.jwt.claims', '{"role":"service_role"}', false);
SELECT * FROM public.register_almalaki_owner_session(
  :'owner_a'::uuid, '$restaurant_a'::uuid,
  'storage-test-owner-a', 'Storage API test owner A', :'session_a'::uuid
);
SELECT * FROM public.register_almalaki_owner_session(
  :'owner_b'::uuid, '$restaurant_b'::uuid,
  'storage-test-owner-b', 'Storage API test owner B', :'session_b'::uuid
);
RESET ROLE;
SQL

# A tenant owner can upload and replace only objects under their own UUID folder.
assert_success "owner A uploads own image" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_a/owner-a.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_a_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

assert_success "owner B uploads own image" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_b/owner-b.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_b_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

# Owner-managed customer backgrounds use a dedicated tenant-scoped subfolder.
assert_success "owner A uploads own interface background" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_a/backgrounds/owner-a-background.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_a_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

assert_denied "owner B cannot upload background into owner A folder" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_a/backgrounds/cross-tenant.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_b_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

assert_denied "owner B cannot upload into owner A folder" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_a/cross-tenant.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_b_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

assert_success "owner A can replace own image" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_a/owner-a.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_a_token" \
  -H "Content-Type: image/png" -H "x-upsert: true" --data-binary "@$png_file"

assert_denied "owner A cannot replace owner B image" \
  -X POST "$API_URL/storage/v1/object/product-images/$restaurant_b/owner-b.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_a_token" \
  -H "Content-Type: image/png" -H "x-upsert: true" --data-binary "@$png_file"

# DELETE can return an empty success response when RLS filters the row, so verify
# the object still exists through the public read path after the foreign delete.
http_status -X DELETE "$API_URL/storage/v1/object/product-images" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_a_token" \
  -H "Content-Type: application/json" \
  -d "{\"prefixes\":[\"$restaurant_b/owner-b.png\"]}" >/dev/null
status="$(http_status "$API_URL/storage/v1/object/public/product-images/$restaurant_b/owner-b.png")"
if [[ "$status" != "200" ]]; then
  echo "FAIL: owner A's cross-tenant delete removed or hid owner B's image (HTTP $status)"
  cat "$body_file"
  exit 1
fi
echo "PASS: owner A cannot delete owner B image"

assert_success "owner B can delete own image" \
  -X DELETE "$API_URL/storage/v1/object/product-images" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_b_token" \
  -H "Content-Type: application/json" \
  -d "{\"prefixes\":[\"$restaurant_b/owner-b.png\"]}"

# Legacy root-level paths remain restricted to the oldest/legacy restaurant owner.
assert_success "legacy owner A can upload root image" \
  -X POST "$API_URL/storage/v1/object/product-images/legacy-root.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_a_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

assert_denied "owner B cannot upload legacy root image" \
  -X POST "$API_URL/storage/v1/object/product-images/legacy-root-b.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $owner_b_token" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

assert_denied "anonymous user cannot upload product image" \
  -X POST "$API_URL/storage/v1/object/product-images/anonymous.png" \
  -H "apikey: $ANON_KEY" -H "Authorization: Bearer $ANON_KEY" \
  -H "Content-Type: image/png" -H "x-upsert: false" --data-binary "@$png_file"

echo "Storage API tenant-isolation checks passed."
