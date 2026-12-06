# ROYAL TV tenant-bound registration and Realtime authorization

Status: implementation and automated regression coverage are on draft PR #68, branch `feature/royaltv-owner-store-pairing`. Latest changes are awaiting CI. Production migration, Edge Function deployment, Auth changes, and Realtime project settings remain untouched.

## What this stage implements

- A durable registration UUID per TV, separate from the legacy channel/display ID. Existing `ROYAL-TV-001` numeric IDs and 12-hex IDs remain unchanged.
- Multiple independent cryptographically random 256-bit activation codes per restaurant. Codes are permanent (no expiry timestamp), stored as hashes, and each can be redeemed once by exactly one TV for one active restaurant.
- One Supabase Auth identity per TV. The trusted Edge Function creates the identity, atomically redeems the restaurant code through a server-only RPC, and returns a session to the TV over TLS.
- Encrypted local persistence of the device access/refresh tokens using Android Keystore AES-GCM. The TV refreshes its own session and does not fall back to expired credentials.
- A device-JWT-only `tv_snapshot` Edge Function action verifies the active device registry row and returns only that restaurant's identity, branding, products, sections, orders, and order items.
- New owner-issued activation codes use the exact `ROYALSTORE` + 32-character alphabet accepted by the TV. The Edge Function routes new codes to `redeem_royal_tv_activation_code` and keeps legacy owner-issued store codes on `redeem_royal_tv_store_code`.
- Product snapshots are fetched in ordered pages of 500 until the complete tenant catalog is retrieved; the latest 500 orders are included for the order dashboard. New online orders use a monotonically increasing order-ID cursor, server-side pagination, and an encrypted local pending-alert queue, so temporary disconnects and app restarts do not discard the alert backlog.
- ROYAL TV polls its scoped store snapshot every 15 seconds. The latest complete snapshot is encrypted with the device's Android Keystore AES-GCM key and remains available during temporary offline periods. A revoked device clears both its session and cached store snapshot.
- A private server registry mapping Auth identity, registration UUID, channel display ID, restaurant ID, owner, and revocation state.
- Owner-side integration endpoints support code issuance, device listing, and device revocation. Each code issuance is independent; each list/revoke request revalidates active owner membership server-side. The owner-facing UI remains in the separate Almalaki app and is not changed by this PR.
- Revocation marks the registry row and bans the device Auth user. When the TV can no longer refresh/reauthorize its session, it closes the receiver, clears its local session, and returns to the activation screen. A later pairing uses the same durable device UUID/channel ID but a fresh Auth identity; the old identity remains revoked. The database refuses to assign a code to a second active TV. Owner revocation releases that code for a replacement TV; the old Auth identity remains banned and cannot regain access.

## Realtime channel authorization

All existing app Realtime topics discovered in the repository are included in the draft migration and updated Android channel configuration:

| Topic | Allowed joiner | Access |
|---|---|---|
| `royal-tv-ROYAL-TV-...` | Registered TV identity for that exact device; active owner of its restaurant for sending | TV can receive only; restaurant owner can send only to its own active TV |
| `royal-orders` | Signed-in active restaurant owner | Read-only order notifications; underlying `orders` RLS continues to scope rows to the current owner/customer |
| `restaurant-interface-{restaurant_uuid}` | Anonymous or signed-in customer, for an active restaurant whose UUID matches the topic | Read-only public interface refresh for that restaurant |

The migration uses restrictive guards on reserved topic namespaces as well as permissive allow policies. This is intentional: an older generic `USING (true)` or `WITH CHECK (true)` policy must not override the tenant checks. The PostgreSQL regression fixture creates simulated broad legacy policies and verifies that cross-restaurant TV joins/sends are still denied, while the order and interface topics retain only their intended readers.

Every Android channel creation for these topics sets `private = true`. No client can publish arbitrary broadcasts to `royal-orders` or `restaurant-interface-...`; those topics are for Postgres Changes notifications only.

## Revocation semantics

Supabase caches channel authorization for an already-open WebSocket until the JWT expires or is refreshed. Therefore, a TV already connected at the moment of revocation may remain joined briefly. The Almalaki sender creates a fresh authenticated private channel for each command, so the server rechecks the device registration before every new send. The TV attempts session refresh every five minutes; once the revoked Auth user is banned, refresh fails, the receiver closes, the encrypted local session is cleared, and the activation screen returns.

## Automated verification

Latest CI is pending for the current PR head. An earlier CI run passed the migration fixture and Android build before the final multiple-code test additions.

- Almalaki Debug APK build and standalone ROYAL TV Debug APK build.
- Existing strict owner/restaurant-scope SQL suite.
- ROYAL TV registration, multiple permanent one-use codes, replay denial, active-device replacement denial, revoked-device re-pair with a fresh Auth identity, cross-tenant, read/write, revocation, anonymous-denial, owner-order-topic, and customer-interface-topic SQL regression fixture.
- Deno type-check of `supabase/functions/royal-tv-device-auth/index.ts`.

A successful build and disposable PostgreSQL test do not replace the staging and physical-device checks below.

## Remaining gates before production

1. Run CI on the latest PR head and inspect the standalone ROYAL TV APK build, combined build, PostgreSQL suites, and Deno type-check. The activation-code-format migration is included in both isolated SQL test paths.
2. Deploy the migration and Edge Function only to an isolated Supabase staging project first. Verify actual Auth session creation/refresh, invalid/reused activation codes and legacy expired-code rejection, owner A versus owner B, TV A versus TV B, device publish denial, device listing, and revoke.
3. Test actual Realtime joins against the staging Realtime service with two restaurants and two registered TVs. Confirm row-level owner scoping for `royal-orders`, and confirm a customer can only join the matching active restaurant interface topic.
4. Add/confirm invalid-code abuse controls, monitoring, and operational alerting before public rollout. Each activation token has 256 bits of entropy and is single-use; multiple permanent tokens may coexist for the same restaurant. This does not replace monitoring.
5. On physical devices, test pairing, app restart, session refresh, revoke/re-pair, and preservation of the existing Wi-Fi Direct/H.264 transport (including port 39872). The SQL fixture simulates two restaurants and TVs; it does not prove two physical televisions work end to end.
6. Only after the migration and both updated clients are deployed and verified should the Supabase Realtime setting **Allow public access to channels** be disabled. Supabase disconnects existing clients when this setting changes. Do not toggle it from this PR or before the production rollout is coordinated.

## Local order storage and paired-screen transport

- Local orders are stored in SQLite with a unique order ID and transactional writes. The previous JSON SharedPreferences list is migrated once, idempotently, without the old 200-order truncation.
- Creating a local order queues an order-received event; the ready event is queued only after the operator explicitly selects the ready action. The local order and readiness state remain durable.
- The former UDP order-broadcast path on port 39873 has been removed. UDP multicast is now used only for primary-screen discovery; order, snapshot, and status messages travel over authenticated TCP.
- First-time enrollment uses ephemeral ECDH P-256, fresh nonces, HKDF-SHA-256, a matching six-digit HMAC-SHA-256 verification code on both screens, approval on the primary, and confirmation on the secondary. The resulting per-peer key is wrapped with Android Keystore AES-GCM.
- The active store tenant ID is included in the ECDH key-derivation context and SAS transcript, stored with each peer record, and checked on every primary-side authenticated session, message route, and secondary snapshot save/load. A peer paired to a previous store cannot receive the new store's content.
- Reconnection authenticates the stored peer key with challenge/response HMAC proofs. Application messages use AES-256-GCM with peer IDs, message UUID, sequence, and message type as authenticated context.
- SQLite stores a durable per-peer outbox and inbox. Outgoing events are committed before sending; the receiver commits the UUID, sequence, and encrypted payload before returning a proof-authenticated ACK. The sender retains the outbox head until ACK and retries with bounded exponential backoff. A per-peer sequence prevents later events overtaking an unacknowledged event.
- Outbox and inbox payloads are encrypted at rest with Android Keystore. Stable event keys prevent a replayed local-order or online-order event from being queued twice for the same peer.
- Local-order detail text, peer outbox/inbox payloads, wrapped peer keys, and store snapshot cache are encrypted at rest with Android Keystore AES-GCM. Non-sensitive order metadata such as ID, table number, and timestamps remains in SQLite columns.
- A secondary screen can enter without a store activation code. The primary supplies the authorized store snapshot over the encrypted peer channel; the secondary keeps an encrypted local copy for display when the primary or internet is unavailable.
- Secondary order-status actions are sent to the primary through the durable peer queue. The primary performs the tenant-scoped server update; repeating the same status command is idempotent.
- The primary has per-screen toggles for local-order and internet-order alerts. Disabling alerts does not disable snapshot/content delivery.
- Local orders created on a secondary are sent to the primary, then relayed to the other eligible paired screens using a stable relay event key. Events created on the primary are queued directly for eligible peers.
- The transport supports local Wi-Fi/LAN discovery and an optional Wi-Fi Direct first-pairing path. For Wi-Fi Direct, the primary creates the group, the secondary discovers/connects to it, and the group-owner address is stored for reconnect attempts. Re-creating a lost Wi-Fi Direct group automatically after device restart has not been verified. The primary can request durable per-peer revocation; the secondary clears its cached store and peer key after receiving the revoke and the authenticated ACK/removal exchange completes. Individual per-order recipient selection is not separate from the per-screen local-alert enable switch.
- Automated APK compilation is not a physical two-screen network test. Reconnection, tamper/replay rejection, lost-ACK recovery, device revocation, Wi-Fi Direct, and actual offline operation still require dedicated tests before this transport can be accepted for rollout.

## Deployment boundary

- Migration exists only as a repository file; it has not been applied to production.
- `royal-tv-device-auth` exists only in the repository; it has not been deployed.
- `verify_jwt = false` is required because first-time TV redemption occurs before the TV has a JWT. The function manually validates owner JWTs for owner actions; redemption is protected by the high-entropy one-use code and the database's atomic redeem RPC.
- The service-role key is used only by the Edge Function and is never embedded in either Android app.
- No production Auth settings, Realtime settings, or production data have been changed.
- No merge to `main` or release has been made.

## Compatibility notes

- Receiver and sender retain the exact legacy display ID in the channel topic; the registration UUID is never substituted into that topic.
- The receiver starts listening only when an encrypted device session exists. An invalid or revoked session never falls back to a public channel.
- The owner sender refuses to send without the owner's JWT and creates a fresh private channel per command.
- The existing customer-facing restaurant interface remains readable for active restaurants; its private topic authorization is tied to the restaurant UUID in the topic.

## اعتماد تصميم اقتران الشاشات المحلية (2026-12-06)

وافق مالك المشروع على أن تطلب الشاشة التابعة الاقتران أول مرة، وأن تعتمد الشاشة الأساسية الطلب، وبعد ذلك يعاد الاتصال تلقائياً دون رمز المتجر أو إعادة الاقتران.

### بروتوكول التنفيذ الملزم

- يقتصر الاكتشاف عبر multicast على إعلان وجود الشاشة الأساسية وعنوان الاتصال والمنفذ؛ لا تحمل حزم الاكتشاف أي طلبات أو بيانات متجر.
- تبدأ الشاشة التابعة اتصال TCP مباشرًا بالشاشة الأساسية.
- يستخدم الطرفان مفاتيح ECDH مؤقتة على المنحنى P-256، مع nonce عشوائي لكل جلسة.
- يحسب الطرفان رمز تحقق قصيراً من transcript وshared secret بواسطة HMAC-SHA-256؛ لا يعتمد الاقتران حتى يظهر الرمز نفسه على الجهازين ويوافق المالك على الطلب وتؤكد الشاشة التابعة المطابقة.
- يشتق مفتاح جلسة مستقل لكل جهاز عبر HKDF-SHA-256. تحفظ مادة المفتاح محلياً مغلفة بمفتاح Android Keystore، ولا يحفظ المفتاح الخام في SharedPreferences أو السجلات.
- بعد الاقتران، لا يقبل الخادم إلا رسائل AES-256-GCM ذات nonce فريد وهوية peer مسجلة وتسلسل صالح. لا يستخدم UDP لنقل أوامر الطلبات.
- تحفظ الرسالة في outbox على الشاشة المرسلة قبل محاولة الإرسال. لا تحذف إلا بعد ACK موثق من المستلم.
- تحفظ الشاشة المستلمة UUID الرسالة في inbox داخل معاملة دائمة قبل إرسال ACK. تكرار UUID يعيد ACK دون تنفيذ الحدث مرة ثانية.
- تعاد المحاولة بتأخير تصاعدي محدود، وتستأنف الرسائل غير المؤكدة بعد إعادة تشغيل التطبيق أو عودة الشبكة.
- إلغاء اقتران peer يبطل مفاتيحه وطوابيره المعلقة، ولا يؤثر على بقية الشاشات.
- تبقى بيانات snapshot المحلية للمتجر متاحة للعرض عند انقطاع الشاشة الأساسية، مع إظهار حالة الاتصال بوضوح.

### حالة التنفيذ الحالية (2026-12-07)

تم تنفيذ أساس الاقتران والنقل في ROYAL TV على فرع PR #68:
- شاشة اختيار دور أساسي/تابع، واكتشاف الشاشة الأساسية عبر multicast، وطلب اقتران TCP.
- تحقق SAS على الشاشتين مع موافقة الأساسية وتأكيد التابعة، وحفظ مفتاح peer مغلف بمفتاح Android Keystore.
- إعادة اتصال تلقائية للشاشة التابعة عند ظهور الشاشة الأساسية على الشبكة.
- رسائل AES-GCM موثّقة، وتسلسل لكل peer، وSQLite outbox/inbox دائم، وتشفير محتوى الطوابير محلياً، وACK موثّق، وإعادة إرسال تمنع تجاوز الرسالة الأقدم غير المؤكدة.
- مزامنة نسخة المتجر إلى الشاشة التابعة، وتخزينها محلياً بصورة مشفرة، وإرسال الطلبات المحلية وطلبات الإنترنت، وتوجيه تحديث حالة الطلب عبر الشاشة الأساسية.
- إعدادات تنبيه محلية/إنترنت لكل شاشة من واجهة الأساسية.

ما لم يكتمل أو لم يُثبت بعد:
- أُضيف مسار اقتران أولي عبر Wi-Fi Direct، مع حفظ عنوان مالك المجموعة لمحاولات إعادة الاتصال؛ لكن إعادة إنشاء مجموعة P2P تلقائياً بعد إعادة تشغيل الجهاز لم تُختبر بعد.
- أُضيف زر إلغاء اقتران لكل شاشة في الواجهة الأساسية، مع رسالة إلغاء محفوظة وإقرار موثّق؛ تحذف الأساسية مفتاح الشاشة بعد ACK، وتمسح التابعة نسخة المتجر ومفتاح الاقتران عند رفض إعادة الاتصال.
- لا يوجد اختيار مختلف للشاشات المستهدفة لكل طلب على حدة؛ التوزيع يعتمد على إعداد استقبال الطلبات المحلية لكل شاشة.
- لم تُجرَ تجربة فعلية بين تلفازين بعد، ولا اختبارات فعلية لقطع الشبكة وفقد ACK وإعادة التشغيل والتلاعب وإعادة التشغيل الهجومي.
- لا يملك المشروع بيئة Supabase staging؛ لذلك لم تُستخدم قاعدة الإنتاج لإجراء اختبارات تكامل خطرة، ولم تُنشر Migration أو Edge Function.

لذلك يُعد هذا تنفيذًا برمجياً أولياً للبروتوكول، وليس اعتماداً نهائياً لجاهزية التشغيل أو ضماناً مثبتاً للتسليم على أجهزة فعلية. يجب نجاح بناء APK الحالي ثم اختبارات جهازين على شبكة معزولة قبل إغلاق هذه البوابات.

### الاختبارات المطلوبة قبل قبول التنفيذ

- رفض peer غير المعتمد، ومفتاح خاطئ، وSAS غير مطابق، ورسائل معدلة أو معاد تشغيلها.
- نجاح الاقتران مرة واحدة ثم إعادة الاتصال تلقائياً بعد إغلاق التطبيق وإعادة تشغيل الجهاز.
- عدم فقد الرسائل عند إيقاف المستلم أو انقطاع الشبكة قبل ACK.
- عدم تكرار الطلب عند إعادة إرسال الرسالة نفسها أو وصول ACK متأخر.
- عزل كل peer عن المتاجر/الشاشات الأخرى، والتحقق من أن تعطيل إشعارات شاشة لا يوقف عرض محتواها.
- التحقق من بقاء snapshot المحلي بعد توقف الشاشة الأساسية، ثم مزامنة الرسائل المعلقة عند عودتها.

