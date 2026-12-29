# Almalaki database migrations

The migration filename prefix is the Supabase migration version. Keep it identical to the applied version reported by Supabase.

## Source files matched to the live project

| Applied version | Migration | Source file |
|---|---|---|
| 20261028022645 | royal_link_phase1 | 20261028022645_royal_link_phase1.sql |
| 20261028023548 | royal_link_phase2_tenant_columns | 20261028023548_royal_link_phase2_tenant_columns.sql |
| 20261028024710 | royal_link_phase2_tenant_policies | 20261028024710_royal_link_phase2_tenant_policies.sql |
| 20261028030546 | revoke_public_truncate_privileges | 20261028030546_revoke_public_truncate_privileges.sql |
| 20261029021146 | royal_link_atomic_checkout | 20261029021146_royal_link_atomic_checkout.sql |
| 20261029021342 | royal_link_legacy_write_guard | 20261029021342_royal_link_legacy_write_guard.sql |
| 20261029033908 | revoke_anon_orders_select | 20261029033908_revoke_anon_orders_select.sql |
| 20261103021700 | customer_accounts_cloud_linking | 20261103021700_customer_accounts_cloud_linking.sql |
| 20261103031332 | user_devices_registry | 20261103031332_user_devices_registry.sql |
| 20261103031433 | restrict_user_devices_table_privileges | 20261103031433_restrict_user_devices_table_privileges.sql |
| 20261103034045 | complete_tenant_isolation_hardening | 20261103034045_complete_tenant_isolation_hardening.sql |
| 20261103034300 | combine_tenant_select_policies_and_indexes | 20261103034300_combine_tenant_select_policies_and_indexes.sql |
| 20261103034845 | require_active_legacy_menu_and_revoke_unused_helper | 20261103034845_require_active_legacy_menu_and_revoke_unused_helper.sql |
| 20261103035541 | explicitly_deny_direct_admin_registry_access | 20261103035541_explicitly_deny_direct_admin_registry_access.sql |
| 20261103041905 | link_authenticated_orders_to_customer_accounts | 20261103041905_link_authenticated_orders_to_customer_accounts.sql |
| 20261103050916 | restaurant_interface_settings | 20261103050916_restaurant_interface_settings.sql |
| 20261104021748 | owner_activation_codes | 20261104021748_owner_activation_codes.sql |
| 20261104022220 | owner_activation_user_lock | 20261104022220_owner_activation_user_lock.sql |
| 20261105015756 | create_tenant_scoped_restaurant_reservations | 20261105015756_create_tenant_scoped_restaurant_reservations.sql |
| 20261105015922 | restrict_reservation_sequence_access | 20261105015922_restrict_reservation_sequence_access.sql |
| 20261105020916 | tenant_scoped_sections_and_idempotent_checkout | 20261105020916_tenant_scoped_sections_and_idempotent_checkout.sql |
| 20261105021156 | fix_customer_restaurant_link_conflict | 20261105021156_fix_customer_restaurant_link_conflict.sql |
| 20261105021223 | fix_idempotent_checkout_nullif_expression | 20261105021223_fix_idempotent_checkout_nullif_expression.sql |

## Edge Functions

- `supabase/functions/owner-license/index.ts` — serves the owner's permanent store code, registers the owner's app devices, and exposes owner-authorized TV device management and store snapshot access.
- `supabase/functions/owner-activation/index.ts` — issues one-time owner activation codes, lists and pauses/revokes them for dashboard administrators, returns the full code for repeat copying only while unused (stored AES-256-GCM encrypted), deletes unused codes on explicit admin request, and redeems an active code only after the new owner's email is confirmed. SHA-256 remains the redemption lookup value.

## Applied migration source recovery

The live `supabase_migrations.schema_migrations` table retains the exact SQL
statements applied to the project. Using read-only queries, the six previously
missing files were restored directly from those recorded statements, preserving
their original version numbers and names.

The two earlier Git-history recoveries
(`20261029021146` and `20261029021342`) were also compared with the stored
migration statements and matched exactly. The source ledger now includes 24 applied versions with corresponding SQL files in `database/migrations`. The live project contains additional historical versions that are not yet represented in this recovered source ledger; do not claim full from-zero reproducibility until those are reconciled.

The file `database/migrations/live_ledger_sha256.json` records the SHA-256
checksums of the exact applied statements (UTF-8, statement strings joined by two
line feeds, without an extra trailing newline), and CI verifies every corresponding
migration file with `database/tests/verify_migration_ledger_sources.py`.

This was source recovery only. No migration was replayed, and no schema or data
was changed in the production project. Do not run these already-applied files
against production again.

## Repository migrations not yet reported as applied

The live migration list inspected during the isolation audit did not include these repository files:

- `20261105080000_enforce_explicit_owner_restaurant_scope.sql`
- `20261105090000_add_cash_payment_tracking.sql`
- `20261105110000_create_tenant_scoped_restaurant_reservations.sql`
- `20261107050000_royal_tv_device_realtime_isolation.sql` — pending ROYAL TV device authentication and private Realtime isolation.
- `20261205090000_restaurant_whatsapp_contact.sql` — owner-managed WhatsApp contact field and authenticated RPCs; pending production application.
- `20261207010000_restaurant_appearance_settings.sql` — tenant-scoped JSON appearance settings for owner-managed backgrounds, colors, card shapes, motion, and per-icon styles/colors; pending production application.
- `20261208090000_strict_owner_device_transfer.sql` — limits the Almalaki owner app to one active installation, binds owner RLS and owner-license actions to the active Supabase session, and adds a server-atomic, developer-code-verified transfer that revokes the old session before activating the new one; pending production application.
- `20261205045423_restaurant_tv_license.sql` — permanent store code and per-application device license tables/functions; pending production application.
- `20261205051137_owner_managed_royaltv_devices.sql` — owner-scoped TV listing/revocation and revoked-device tombstones; pending production application.
- `20261206010000_royal_tv_owner_code_compatibility.sql` — bridges ROYAL TV pairing and revocation to the permanent store code and device registry managed by the owner app.

The live database already contains `public.restaurant_reservations` and both reservation RPCs, introduced by the applied versions `20261105015756` and `20261105015922`. Therefore, the later `20261105110000` file overlaps an already-applied feature but is not the original applied migration source. Do not apply it or record it as a replacement version until it has been reconciled with the two original migrations, including sequence privileges and the live constraints, indexes, policies, and function grants.

The explicit owner-scope migration `20261105080000` is also not listed as applied in the live project. Its isolated PostgreSQL harness is `database/tests/strict_owner_restaurant_scope.sql`; a passing harness does not mean the migration has been applied to production.

## Integration-test environment

`database/tests/fixtures/live_schema_baseline.sql` is a test-only, schema-only
snapshot generated from the live catalog through read-only queries. It contains
no production rows, credentials, or secrets. It recreates the current
`public`/`private` app schema and the app's Storage policies on the local
Supabase stack; it is not a migration and must never be applied to production.

The PR workflow now starts a local Supabase stack, loads this snapshot, runs
`database/tests/tenant_isolation_and_checkout.sql`, and exercises
`product-images` upload, update, and delete permissions through the Storage
HTTP API using `database/tests/storage_tenant_isolation_api.sh`. Direct writes
to `storage.objects` are intentionally not used.

This validates the current runtime schema and tenant behavior in an isolated
Supabase environment. It does not yet prove a fresh migration replay from the
original pre-tenant application schema: that pre-existing base schema was
created outside the tracked migration history. The 23 applied migration files
are now recovered, but the original pre-tenant base schema still needs a
canonical, reviewed migration before claiming full from-zero reproducibility.


## Safe workflow

1. Inspect the live schema and current migration list before changing SQL.
2. Recover and review missing applied migration sources; never guess or create empty replacements.
3. Create a new migration with the exact next version/name only for a genuinely new change.
4. Review SQL against current application code and existing data.
5. Test on an isolated Supabase environment before applying to production.
6. Verify RLS, grants, constraints, policies, and rollback behavior.
7. Commit the exact applied SQL to `main`; never publish a second filename/version for an already-applied migration.

The 23 applied migration source files listed above are now present in the repository and checked against the recorded ledger hashes. This still does not make the database reproducible from zero: the original pre-tenant application schema predates the tracked migration history and needs its own canonical, reviewed baseline migration.


## Customer account deletion and anonymization

The following migrations were already applied to the live project and their exact SQL
was recovered from `supabase_migrations.schema_migrations`:

- `20261219025800_preserve_customer_reservations_on_account_delete.sql`
- `20261219025826_anonymize_customer_reservations_before_auth_delete.sql`
- `20261219030005_fully_anonymize_customer_order_history_on_account_delete.sql`

The follow-up migration `20261219100000_detach_reservations_on_account_delete.sql`
is a new change. It allows customer name, phone, and customer note to become SQL NULL
only after the reservation has been detached from an Auth account. It retains the
reservation time, party size, status, and owner note. The isolated PR workflow applies
the three already-deployed migrations first, then this follow-up migration, and runs
`database/tests/customer_account_deletion.sql` against synthetic data inside a rollback
transaction. The production project must not receive the follow-up migration until that
isolated test passes.

## Current tenant domains

The live application/database currently implements restaurant/café tenants. No `stores`, `store_members`, `store_products`, or `store_orders` domain exists yet, so store-to-store isolation is not claimed as implemented. Do not create placeholder store tables without the product requirements; when the store feature is designed, give it its own tenant ownership, RLS, storage namespace, and cross-tenant tests before exposing it.


## Cash-only checkout enforcement

`20261212050000_cash_only_payment_method.sql` removes the legacy `online` value from `orders.payment_method`. Existing order rows are preserved; the migration stops with an error instead of rewriting any historical non-cash order. `payment_status` remains available for cash invoice collection (`unpaid` / `paid`). The isolated regression test verifies that the database rejects `online` and continues to permit cash invoice settlement.


## ROYAL TV activation-code format correction

The production ledger inspection found that the intended
`20261206030000_royal_tv_activation_code_format.sql` migration was not recorded
as applied, while `royal_tv-device-auth` accepts only the
`ROYALSTORE` + 32-character format. The follow-up migration
`20261221120000_royal_tv_activation_code_format_repair.sql` re-applies that
issuer format under a new version, without replaying an older migration.

The isolated ROYAL TV integration test applies this corrective migration over
the original 64-character hexadecimal issuer, then verifies the generated code
format, stored SHA-256 hash, redemption, and existing permanent-code device
binding/revocation behavior. Apply this new migration to production only after
the isolated CI test passes.


## Developer owner activation-code vault

The additive migration `20261223090000_owner_activation_code_vault.sql` adds nullable `encrypted_code` storage for newly issued owner codes. The Edge Function encrypts the full code with AES-256-GCM using a domain-separated key derived from the server-only Supabase service-role secret. Plaintext is returned only to an authenticated dashboard administrator through the Edge Function. Existing codes have no encrypted copy and cannot be reconstructed from their SHA-256 hash.

The developer screen can copy active/paused codes repeatedly, pause/reactivate or revoke unused codes, and permanently delete unused active/paused/revoked records after confirmation. Redeemed records remain preserved and cannot be deleted. Apply this migration to production only after isolated CI passes.


## Owner activation audit history

The applied migration `20261225025057_owner_activation_audit_log.sql` adds a server-only audit table for owner activation-code issuance, status changes, and deletion. A database trigger records each event, including the activation record ID, actor ID, previous/new status, code prefix, and owner note. It never stores the plaintext activation code. Row-level security is enabled and direct access is revoked from `anon` and `authenticated`; the trusted Edge Function service role is the only API role granted access.

The migration was applied to the Almalaki project and verified against the live catalog on 2026-12-25. The owner-activation Edge Function and developer UI still need to expose and display the event history before this is considered complete end-to-end.
