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
    val description: String
)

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
    val total: Double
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
                connection.outputStream.use {
                    it.write(JSONObject().put("action", "tv_snapshot")
                        .toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
                if (status !in 200..299) {
                    val error = json.optString("error")
                    if (status == 401 || status == 403 ||
                        error == "device_registration_revoked") {
                        RoyalTVDeviceAuthManager.clearSession(context.applicationContext)
                        throw SecurityException("ألغى المالك ربط هذا التلفاز. لم يعد مسموحاً بعرض بيانات المتجر.")
                    }
                    throw IllegalStateException("تعذرت مزامنة بيانات المتجر (HTTP $status).")
                }
                val snapshot = parseSnapshot(json)
                val encryptedSnapshot = RoyalTVDeviceAuthManager.encryptLocalPayload(json.toString())
                context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(CACHE_SNAPSHOT, encryptedSnapshot)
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
            .edit().remove(CACHE_SNAPSHOT).apply()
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
                    description = item.optString("description")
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
            orders = json.optJSONArray("orders").toObjects { item ->
                RoyalTVStoreOrder(
                    id = item.optLong("id"),
                    number = item.optString("order_number"),
                    customerName = item.optString("customer_name"),
                    fulfillmentType = item.optString("fulfillment_type"),
                    total = item.optDouble("total_amount"),
                    status = item.optString("status"),
                    createdAt = item.optString("created_at"),
                    paymentMethod = item.optString("payment_method"),
                    paymentStatus = item.optString("payment_status")
                )
            },
            orderItems = json.optJSONArray("order_items").toObjects { item ->
                RoyalTVStoreOrderItem(
                    id = item.optLong("id"),
                    orderId = item.optLong("order_id"),
                    productId = if (item.isNull("product_id")) null else item.optLong("product_id"),
                    name = item.optString("product_name"),
                    unitPrice = item.optDouble("unit_price"),
                    quantity = item.optInt("quantity"),
                    total = item.optDouble("item_total")
                )
            },
            syncedAt = json.optString("synced_at")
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
