package com.almalaki.royaltv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RoyalTVStoreProduct(
    val id: Long,
    val name: String,
    val category: String,
    val price: Double,
    val imageUrl: String,
    val description: String,
    val newBadgeUntilMs: Long?,
    val discountEnabled: Boolean,
    val discountPercent: Int,
    val availability: String = "available",
    val stockQuantity: Int? = null,
    val isFeatured: Boolean = false
) {
    fun isNewNow(nowMs: Long = System.currentTimeMillis()): Boolean =
        (newBadgeUntilMs ?: 0L) > nowMs

    val isAvailable: Boolean
        get() = availability != "unavailable" && stockQuantity != 0

    val hasDiscount: Boolean
        get() = discountEnabled && discountPercent in 1..90

    val effectivePrice: Double
        get() = if (hasDiscount) kotlin.math.round(price * (100 - discountPercent)) / 100.0 else price
}

data class RoyalTVStoreSection(
    val key: String,
    val title: String,
    val categories: List<String>,
    val enabled: Boolean,
    val sortOrder: Int
)

data class RoyalTVStoreOrder(
    val id: Long,
    val number: String,
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String = "",
    val fulfillmentType: String,
    val total: Double,
    val status: String,
    val createdAt: String,
    val paymentMethod: String,
    val paymentStatus: String
)

data class RoyalTVStoreOrderItem(
    val id: Long,
    val orderId: Long,
    val productId: Long?,
    val name: String,
    val unitPrice: Double,
    val quantity: Int,
    val total: Double,
    val imageUrl: String = ""
)

data class RoyalTVStoreSnapshot(
    val restaurantId: String,
    val restaurantName: String,
    val newsText: String,
    val logoName: String,
    val logoPath: String?,
    val logoUrl: String?,
    val themeId: String,
    val products: List<RoyalTVStoreProduct>,
    val sections: List<RoyalTVStoreSection>,
    val orders: List<RoyalTVStoreOrder>,
    val newOrders: List<RoyalTVStoreOrder>,
    val orderItems: List<RoyalTVStoreOrderItem>,
    val syncedAt: String
)

/**
 * Loads a server-authorized snapshot for the currently paired TV.
 * The Edge Function derives restaurant scope from the device JWT; no
 * restaurant ID or owner-supplied code is trusted from the TV request.
 */
object RoyalTVStoreSync {
    private const val ENDPOINT =
        "https://duvxxskgdmgrtaleedqu.supabase.co/functions/v1/royal-tv-device-auth"
    private const val API_KEY =
        "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"
    private const val CACHE_PREFS = "royal_tv_store_snapshot"
    private const val CACHE_SNAPSHOT = "last_authorized_snapshot"
    private const val ORDER_CURSOR = "last_seen_order_id"
    private const val PENDING_ALERTS = "pending_online_order_alerts"
    private const val PEER_CACHE_PREFS = "royal_tv_peer_store_snapshot"
    private const val PEER_CACHE_SOURCE = "source_peer_id"
    private const val PEER_CACHE_SNAPSHOT = "encrypted_peer_snapshot"

    suspend fun fetchSnapshot(context: Context): RoyalTVStoreSnapshot =
        withContext(Dispatchers.IO) {
            val token = RoyalTVDeviceAuthManager.validAccessToken(context)
                ?: throw SecurityException("انتهت جلسة ربط التلفاز أو أُلغي الربط من المالك.")
            val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("apikey", API_KEY)
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                val preferences = context.applicationContext
                    .getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                val lastOrderId = preferences.getLong(ORDER_CURSOR, -1L)
                val request = JSONObject().put("action", "tv_snapshot")
                if (lastOrderId >= 0L) request.put("last_order_id", lastOrderId)
                connection.outputStream.use {
                    it.write(request.toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
                if (status !in 200..299) {
                    val error = json.optString("error")
                    // Only an invalid device JWT or an explicit device revocation
                    // invalidates the stored registration. Other 403 responses,
                    // such as an inactive/unavailable restaurant, must not erase
                    // a successfully activated TV session.
                    if (status == 401 || error == "device_registration_revoked") {
                        RoyalTVDeviceAuthManager.clearSession(context.applicationContext)
                        throw SecurityException(
                            if (error == "device_registration_revoked")
                                "ألغى المالك ربط هذا التلفاز. لم يعد مسموحاً بعرض بيانات المتجر."
                            else
                                "انتهت صلاحية جلسة التلفاز. أعد تنشيط الربط."
                        )
                    }
                    if (status == 403 && error == "restaurant_unavailable") {
                        throw IllegalStateException(
                            "التلفاز مسجل بنجاح، لكن المتجر غير نشط أو غير متاح حالياً. تحقق من حالة المتجر في تطبيق الملكي."
                        )
                    }
                    throw IllegalStateException("تعذرت مزامنة بيانات المتجر (HTTP $status).")
                }
                val snapshot = parseSnapshot(json)
                if (RoyalTVLocalOrderBus.isInternetAlertsEnabled(context)) {
                    enqueuePendingOrderAlerts(context, snapshot.newOrders)
                    snapshot.newOrders.maxOfOrNull { it.id }?.let { newestOrderId ->
                        RoyalTVLocalOrderBus.announceNewInternetOrders(context, newestOrderId)
                    }
                }
                // Queue each online-order alert durably for paired displays before
                // advancing the server cursor, so a restart cannot lose the event.
                if (RoyalTVPeerPairing.isPrimary(context)) {
                    snapshot.newOrders.forEach { order ->
                        val payload = JSONObject()
                            .put("order_id", order.id)
                            .put("number", order.number)
                            .put("customer_name", order.customerName)
                            .put("customer_phone", order.customerPhone)
                            .put("delivery_address", order.deliveryAddress)
                            .put("fulfillment_type", order.fulfillmentType)
                            .put("total", order.total)
                            .put("status", order.status)
                            .put("created_at", order.createdAt)
                            .put("payment_method", order.paymentMethod)
                            .put("payment_status", order.paymentStatus)
                            .put("message", "وصل طلب جديد رقم ${order.number} من ${order.customerName}")
                        RoyalTVPeerTransport.sendToAll(
                            context,
                            "INTERNET_ORDER",
                            payload,
                            eventKey = "internet-order:${order.id}"
                        )
                    }
                }
                val cursor = json.optLong("orders_cursor_id", lastOrderId.coerceAtLeast(0L))
                val cacheJson = JSONObject(json.toString()).put("new_orders", JSONArray())
                val encryptedSnapshot = RoyalTVDeviceAuthManager.encryptLocalPayload(cacheJson.toString())
                preferences.edit()
                    .putString(CACHE_SNAPSHOT, encryptedSnapshot)
                    .putLong(ORDER_CURSOR, cursor)
                    .apply()
                snapshot
            } finally {
                connection.disconnect()
            }
        }

    /**
     * Returns the last complete, server-authorized snapshot when the network is
     * unavailable. It is cleared whenever the device session is revoked.
     */
    fun loadCachedSnapshot(context: Context): RoyalTVStoreSnapshot? {
        val raw = context.applicationContext
            .getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .getString(CACHE_SNAPSHOT, null) ?: return null
        return runCatching {
            val snapshot = parseSnapshot(
                JSONObject(RoyalTVDeviceAuthManager.decryptLocalPayload(raw))
            )
            val pairedRestaurantId = RoyalTVDeviceAuthManager.pairedRestaurantId(context)
            if (pairedRestaurantId.isNullOrBlank() ||
                snapshot.restaurantId != pairedRestaurantId
            ) {
                clearCachedSnapshot(context)
                null
            } else {
                snapshot
            }
        }.getOrElse {
            clearCachedSnapshot(context)
            null
        }
    }

    fun clearCachedSnapshot(context: Context) {
        context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    fun loadPendingOrderAlerts(context: Context): List<RoyalTVStoreOrder> {
        val raw = context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .getString(PENDING_ALERTS, null) ?: return emptyList()
        return runCatching {
            JSONArray(RoyalTVDeviceAuthManager.decryptLocalPayload(raw)).toObjects { item ->
                RoyalTVStoreOrder(
                    id = item.optLong("id"),
                    number = item.optString("number"),
                    customerName = item.optNullableText("customer_name"),
                    customerPhone = item.optNullableText("customer_phone"),
                    deliveryAddress = item.optNullableText("delivery_address"),
                    fulfillmentType = item.optString("fulfillment_type"),
                    total = item.optDouble("total"),
                    status = item.optString("status"),
                    createdAt = item.optString("created_at"),
                    paymentMethod = item.optString("payment_method"),
                    paymentStatus = item.optString("payment_status")
                )
            }
        }.getOrElse {
            context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                .edit().remove(PENDING_ALERTS).apply()
            emptyList()
        }
    }

    fun dismissPendingOrderAlert(context: Context, orderId: Long) {
        val remaining = loadPendingOrderAlerts(context).filterNot { it.id == orderId }
        savePendingOrderAlerts(context, remaining)
    }

    private fun enqueuePendingOrderAlerts(
        context: Context,
        orders: List<RoyalTVStoreOrder>
    ) {
        if (orders.isEmpty()) return
        val merged = (loadPendingOrderAlerts(context) + orders)
            .distinctBy { it.id }
            .sortedBy { it.id }
        savePendingOrderAlerts(context, merged)
    }

    private fun savePendingOrderAlerts(context: Context, orders: List<RoyalTVStoreOrder>) {
        val array = JSONArray()
        orders.forEach { order ->
            array.put(
                JSONObject()
                    .put("id", order.id)
                    .put("number", order.number)
                    .put("customer_name", order.customerName)
                    .put("customer_phone", order.customerPhone)
                    .put("delivery_address", order.deliveryAddress)
                    .put("fulfillment_type", order.fulfillmentType)
                    .put("total", order.total)
                    .put("status", order.status)
                    .put("created_at", order.createdAt)
                    .put("payment_method", order.paymentMethod)
                    .put("payment_status", order.paymentStatus)
            )
        }
        context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(PENDING_ALERTS, RoyalTVDeviceAuthManager.encryptLocalPayload(array.toString()))
            .apply()
    }

    suspend fun updateOrderStatus(
        context: Context,
        orderId: Long,
        status: String
    ) = withContext(Dispatchers.IO) {
        require(orderId > 0L)
        require(status in setOf("preparing", "ready", "completed", "cancelled"))
        val token = RoyalTVDeviceAuthManager.validAccessToken(context)
            ?: throw SecurityException("ألغى المالك ربط هذا التلفاز أو انتهت جلسته.")
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("apikey", API_KEY)
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use {
                it.write(
                    JSONObject()
                        .put("action", "tv_update_order_status")
                        .put("order_id", orderId)
                        .put("status", status)
                        .toString()
                        .toByteArray(Charsets.UTF_8)
                )
            }
            val responseCode = connection.responseCode
            val body = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (responseCode == 401 || responseCode == 403) {
                RoyalTVDeviceAuthManager.clearSession(context.applicationContext)
                throw SecurityException("لم يعد هذا التلفاز مخولاً لإدارة طلبات المتجر.")
            }
            if (responseCode !in 200..299) {
                throw IllegalStateException(
                    when (response.optString("error")) {
                        "order_not_found_or_closed" -> "الطلب غير موجود أو أُغلق مسبقاً."
                        "invalid_order_update" -> "حالة الطلب المطلوبة غير صالحة."
                        "invalid_order_transition" -> "لا يمكن نقل الطلب إلى هذه الحالة من حالته الحالية."
                        else -> "تعذر تحديث حالة الطلب (HTTP $responseCode)."
                    }
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    /** Encode the primary's authorized snapshot for encrypted peer delivery. */
    fun serializeSnapshot(snapshot: RoyalTVStoreSnapshot): JSONObject {
        val products = JSONArray()
        snapshot.products.forEach { item ->
            products.put(JSONObject()
                .put("id", item.id)
                .put("name", item.name)
                .put("category", item.category)
                .put("price", item.price)
                .put("image_url", item.imageUrl)
                .put("description", item.description)
                .put("availability_status", item.availability)
                .put("stock_quantity", item.stockQuantity)
                .put("new_badge_until_ms", item.newBadgeUntilMs)
                .put("discount_enabled", item.discountEnabled)
                .put("discount_percent", item.discountPercent)
                .put("is_featured", item.isFeatured))
        }
        val sections = JSONArray()
        snapshot.sections.forEach { item ->
            val categories = JSONArray()
            item.categories.forEach { category -> categories.put(category) }
            sections.put(JSONObject()
                .put("section_key", item.key)
                .put("title", item.title)
                .put("category_names", categories)
                .put("enabled", item.enabled)
                .put("sort_order", item.sortOrder))
        }
        fun orderJson(item: RoyalTVStoreOrder) = JSONObject()
            .put("id", item.id)
            .put("order_number", item.number)
            .put("customer_name", item.customerName)
            .put("customer_phone", item.customerPhone)
            .put("delivery_address", item.deliveryAddress)
            .put("fulfillment_type", item.fulfillmentType)
            .put("total_amount", item.total)
            .put("status", item.status)
            .put("created_at", item.createdAt)
            .put("payment_method", item.paymentMethod)
            .put("payment_status", item.paymentStatus)
        val orders = JSONArray()
        snapshot.orders.forEach { orders.put(orderJson(it)) }
        val newOrders = JSONArray()
        snapshot.newOrders.forEach { newOrders.put(orderJson(it)) }
        val orderItems = JSONArray()
        snapshot.orderItems.forEach { item ->
            orderItems.put(JSONObject()
                .put("id", item.id)
                .put("order_id", item.orderId)
                .put("product_id", item.productId)
                .put("product_name", item.name)
                .put("unit_price", item.unitPrice)
                .put("quantity", item.quantity)
                .put("item_total", item.total)
                .put("image_url", item.imageUrl))
        }
        return JSONObject()
            .put("restaurant", JSONObject()
                .put("id", snapshot.restaurantId)
                .put("name", snapshot.restaurantName))
            .put("branding", JSONObject()
                .put("news_text", snapshot.newsText)
                .put("active_logo_name", snapshot.logoName)
                .put("active_logo_path", snapshot.logoPath)
                .put("theme_id", snapshot.themeId))
            .put("products", products)
            .put("sections", sections)
            .put("orders", orders)
            .put("new_orders", newOrders)
            .put("order_items", orderItems)
            .put("synced_at", snapshot.syncedAt)
    }

    fun parsePeerSnapshot(json: JSONObject): RoyalTVStoreSnapshot = parseSnapshot(json)

    fun savePeerSnapshot(context: Context, sourcePeerId: String, json: JSONObject) {
        val app = context.applicationContext
        val sourcePeer = RoyalTVPeerStore(app).use { store -> store.peer(sourcePeerId) }
            ?: error("مصدر نسخة المتجر ليس شاشة مقترنة")
        val snapshotTenantId = json.optJSONObject("restaurant")?.optString("id").orEmpty()
        require(sourcePeer.tenantId.isNotBlank() && sourcePeer.tenantId == snapshotTenantId) {
            "نسخة المتجر لا تطابق المتجر المعتمد عند الاقتران"
        }
        val encrypted = RoyalTVDeviceAuthManager.encryptLocalPayload(json.toString())
        check(
            app.getSharedPreferences(PEER_CACHE_PREFS, Context.MODE_PRIVATE).edit()
                .putString(PEER_CACHE_SOURCE, sourcePeerId)
                .putString(PEER_CACHE_SNAPSHOT, encrypted)
                .commit()
        ) { "تعذر حفظ نسخة المتجر المحلية المشفرة" }
    }

    fun loadPeerSnapshot(context: Context): RoyalTVStoreSnapshot? {
        val app = context.applicationContext
        val preferences = app.getSharedPreferences(PEER_CACHE_PREFS, Context.MODE_PRIVATE)
        val sourcePeerId = preferences.getString(PEER_CACHE_SOURCE, null) ?: return null
        val encrypted = preferences.getString(PEER_CACHE_SNAPSHOT, null) ?: return null
        val sourcePeer = runCatching {
            RoyalTVPeerStore(app).use { it.peer(sourcePeerId) }
        }.getOrNull()
        if (sourcePeer == null || sourcePeer.tenantId.isBlank()) {
            clearPeerSnapshot(app)
            return null
        }
        return runCatching {
            val snapshot = parseSnapshot(
                JSONObject(RoyalTVDeviceAuthManager.decryptLocalPayload(encrypted))
            )
            if (snapshot.restaurantId != sourcePeer.tenantId) {
                error("نسخة المتجر المحفوظة لا تطابق المتجر المقترن")
            }
            snapshot
        }.getOrElse {
            clearPeerSnapshot(app)
            null
        }
    }

    fun clearPeerSnapshot(context: Context) {
        context.applicationContext.getSharedPreferences(PEER_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    private fun parseSnapshot(json: JSONObject): RoyalTVStoreSnapshot {
        val restaurant = json.optJSONObject("restaurant") ?: JSONObject()
        val branding = json.optJSONObject("branding") ?: JSONObject()
        return RoyalTVStoreSnapshot(
            restaurantId = restaurant.optString("id"),
            restaurantName = restaurant.optString("name", "المتجر"),
            newsText = branding.optString("news_text"),
            logoName = branding.optString("active_logo_name", "الشعار الأساسي"),
            logoPath = branding.optString("active_logo_path").takeIf {
                it.isNotBlank() && it != "null"
            },
            logoUrl = branding.optString("active_logo_path").takeIf {
                it.isNotBlank() && it != "null"
            }?.let { path ->
                "https://duvxxskgdmgrtaleedqu.supabase.co/storage/v1/object/public/product-images/" +
                    path.split("/").joinToString("/") {
                        java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")
                    }
            },
            themeId = branding.optString("theme_id", "royal"),
            products = json.optJSONArray("products").toObjects { item ->
                RoyalTVStoreProduct(
                    id = item.optLong("id"),
                    name = item.optString("name"),
                    category = item.optString("category"),
                    price = item.optDouble("price"),
                    imageUrl = item.optString("image_url"),
                    description = item.optString("description"),
                    availability = item.optString("availability_status", "available"),
                    stockQuantity = if (item.isNull("stock_quantity")) null else item.optInt("stock_quantity"),
                    newBadgeUntilMs = if (item.isNull("new_badge_until_ms")) null else item.optLong("new_badge_until_ms"),
                    discountEnabled = item.optBoolean("discount_enabled", false),
                    discountPercent = item.optInt("discount_percent", 0),
                    isFeatured = item.optBoolean("is_featured", false)
                )
            },
            sections = json.optJSONArray("sections").toObjects { item ->
                val names = item.optJSONArray("category_names").toStrings()
                RoyalTVStoreSection(
                    key = item.optString("section_key"),
                    title = item.optString("title"),
                    categories = names,
                    enabled = item.optBoolean("enabled", true),
                    sortOrder = item.optInt("sort_order")
                )
            },
            orders = parseOrders(json, "orders"),
            newOrders = parseOrders(json, "new_orders"),
            orderItems = json.optJSONArray("order_items").toObjects { item ->
                RoyalTVStoreOrderItem(
                    id = item.optLong("id"),
                    orderId = item.optLong("order_id"),
                    productId = if (item.isNull("product_id")) null else item.optLong("product_id"),
                    name = item.optString("product_name"),
                    unitPrice = item.optDouble("unit_price"),
                    quantity = item.optInt("quantity"),
                    total = item.optDouble("item_total"),
                    imageUrl = item.optString("image_url")
                )
            },
            syncedAt = json.optString("synced_at")
        )
    }

    private fun parseOrders(json: JSONObject, key: String): List<RoyalTVStoreOrder> =
        json.optJSONArray(key).toObjects { item ->
            RoyalTVStoreOrder(
                id = item.optLong("id"),
                number = item.optString("order_number"),
                customerName = item.optNullableText("customer_name"),
                customerPhone = item.optNullableText("customer_phone"),
                deliveryAddress = item.optNullableText("delivery_address"),
                fulfillmentType = item.optString("fulfillment_type"),
                total = item.optDouble("total_amount"),
                status = item.optString("status"),
                createdAt = item.optString("created_at"),
                paymentMethod = item.optString("payment_method"),
                paymentStatus = item.optString("payment_status")
            )
        }

    private inline fun <T> JSONArray?.toObjects(map: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                val item = optJSONObject(index) ?: continue
                add(map(item))
            }
        }
    }

    private fun JSONArray?.toStrings(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                optString(index).trim().takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
    }
}


/** Android's optString returns the literal "null" for JSON null; treat it as empty. */
private fun JSONObject.optNullableText(key: String): String = if (isNull(key)) "" else optString(key)
