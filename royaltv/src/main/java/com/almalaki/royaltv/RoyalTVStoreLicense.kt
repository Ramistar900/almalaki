package com.almalaki.royaltv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.flow.MutableStateFlow

internal data class RoyalTVStoreProduct(
    val id: Long,
    val name: String,
    val category: String,
    val description: String,
    val price: String,
    val imageUrl: String
)

internal data class RoyalTVOrder(
    val id: Long,
    val number: String,
    val customer: String,
    val phone: String,
    val address: String,
    val fulfillment: String,
    val total: String,
    val status: String,
    val items: List<String>
)

internal class RoyalTVLicenseException(
    val errorCode: String?,
    message: String,
    val httpStatus: Int
) : Exception(message)

internal object RoyalTVStoreLicense {
    val tenantChanges = MutableStateFlow(0L)

    private const val PREFS = "royal_tv_store_license"
    private const val CODE = "store_code"
    private const val RESTAURANT_ID = "restaurant_id"
    private const val RESTAURANT_NAME = "restaurant_name"
    private const val STORE_SNAPSHOT = "store_snapshot"
    private const val ENDPOINT = "https://duvxxskgdmgrtaleedqu.supabase.co/functions/v1/owner-license"
    private const val KEY = "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"

    fun savedCode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CODE, "").orEmpty()

    fun restaurantName(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(RESTAURANT_NAME, "").orEmpty()

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        tenantChanges.value = tenantChanges.value + 1L
    }

    fun clearIfCodeMatches(context: Context, expectedCode: String) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (preferences.getString(CODE, "").orEmpty() == expectedCode) {
            preferences.edit().clear().apply()
            tenantChanges.value = tenantChanges.value + 1L
        }
    }

    fun isDeviceRevoked(error: Throwable): Boolean {
        val typed = error as? RoyalTVLicenseException
        val code = typed?.errorCode
        // Backward compatibility with the already-deployed v2 Edge Function.
        // Its revoke response predates error_code, so match only its explicit revoke sentence.
        val legacyRevokeMessage = error.message.orEmpty()
            .contains("تم إلغاء ربط هذا التلفاز من المالك", ignoreCase = true)
        return code == "device_revoked" || code == "device_not_registered" || legacyRevokeMessage
    }

    fun activate(context: Context, code: String): String {
        val clean = code.trim()
        require(clean.isNotBlank()) { "أدخل رمز المتجر." }
        val result = request(
            JSONObject()
                .put("action", "activate_royaltv")
                .put("code", clean)
                .put("device_id", RoyalTVDeviceIdentity.getDeviceId(context))
                .put("device_label", RoyalTVDeviceIdentity.getDeviceName(context))
        )
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previousCode = preferences.getString(CODE, "").orEmpty()
        val editor = preferences.edit()
        if (previousCode != clean) {
            // A new tenant must never inherit the previous tenant's cached identity or catalogue.
            editor.remove(STORE_SNAPSHOT)
                .remove(RESTAURANT_ID)
                .remove(RESTAURANT_NAME)
        }
        editor.putString(CODE, clean)
            .putString(RESTAURANT_ID, result.optString("restaurant_id"))
            .putString(RESTAURANT_NAME, result.optString("restaurant_name"))
            .apply()
        if (previousCode != clean) {
            tenantChanges.value = tenantChanges.value + 1L
        }
        return result.optString("restaurant_name")
    }

    fun syncStore(context: Context): JSONObject {
        val code = savedCode(context)
        if (code.isBlank()) throw Exception("لم يتم ربط هذا التلفاز بمتجر.")
        val result = try {
            request(
                JSONObject()
                    .put("action", "tv_sync")
                    .put("code", code)
                    .put("device_id", RoyalTVDeviceIdentity.getDeviceId(context))
                    .put("device_label", RoyalTVDeviceIdentity.getDeviceName(context))
            )
        } catch (error: Exception) {
            if (isDeviceRevoked(error)) clearIfCodeMatches(context, code)
            throw error
        }
        if (savedCode(context) != code) {
            throw Exception("تغير رمز المتجر أثناء المزامنة؛ تم تجاهل البيانات القديمة.")
        }
        val restaurant = result.optJSONObject("restaurant")
            ?: throw Exception("لم تصل هوية المتجر من الخادم.")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(RESTAURANT_ID, restaurant.optString("id"))
            .putString(RESTAURANT_NAME, restaurant.optString("name"))
            .putString(STORE_SNAPSHOT, result.toString())
            .apply()
        return result
    }

    fun storeProducts(context: Context): List<RoyalTVStoreProduct> {
        val products = savedStoreSnapshot(context)?.optJSONArray("products") ?: JSONArray()
        return (0 until products.length()).mapNotNull { index ->
            val row = products.optJSONObject(index) ?: return@mapNotNull null
            val name = row.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            RoyalTVStoreProduct(
                id = row.optLong("id", index.toLong()),
                name = name,
                category = row.optString("category"),
                description = row.optString("description").ifBlank { row.optString("category") },
                price = row.optString("price"),
                imageUrl = row.optString("image_url")
            )
        }
    }

    fun savedStoreSnapshot(context: Context): JSONObject? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(STORE_SNAPSHOT, null)
            ?.let { runCatching { JSONObject(it) }.getOrNull() }

    fun loadOrders(context: Context): List<RoyalTVOrder> {
        val code = savedCode(context)
        if (code.isBlank()) throw Exception("أدخل رمز المتجر لتفعيل قسم الطلبات.")
        val result = try {
            request(
                JSONObject()
                    .put("action", "tv_orders")
                    .put("code", code)
                    .put("device_id", RoyalTVDeviceIdentity.getDeviceId(context))
                    .put("device_label", RoyalTVDeviceIdentity.getDeviceName(context))
            )
        } catch (error: Exception) {
            if (isDeviceRevoked(error)) clearIfCodeMatches(context, code)
            throw error
        }
        val rows = result.optJSONArray("orders") ?: JSONArray()
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            val itemRows = row.optJSONArray("order_items") ?: JSONArray()
            val items = (0 until itemRows.length()).map { itemIndex ->
                val item = itemRows.getJSONObject(itemIndex)
                item.optString("product_name") + " × " + item.optInt("quantity", 1)
            }
            RoyalTVOrder(
                id = row.optLong("id"),
                number = row.optString("order_number"),
                customer = row.optString("customer_name").ifBlank { "زبون" },
                phone = row.optString("customer_phone"),
                address = row.optString("delivery_address"),
                fulfillment = row.optString("fulfillment_type"),
                total = row.optString("total_amount"),
                status = row.optString("status"),
                items = items
            )
        }
    }

    private fun request(body: JSONObject): JSONObject {
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrElse {
                throw Exception("تعذر قراءة رد خدمة الطلبات (HTTP $status).")
            }
            if (status !in 200..299 || !json.optBoolean("ok")) {
                throw RoyalTVLicenseException(
                    errorCode = json.optString("error_code").takeIf { it.isNotBlank() },
                    message = json.optString("error").ifBlank { "تعذر الاتصال بخدمة المتجر." } + " (HTTP $status)",
                    httpStatus = status
                )
            }
            return json
        } finally {
            connection.disconnect()
        }
    }
}
