package com.almalaki.cafe

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

private const val STORAGE_URL =
    "https://duvxxskgdmgrtaleedqu.supabase.co"

private const val STORAGE_KEY =
    "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"

data class OwnerRestaurant(
    val id: String,
    val name: String,
    val status: String,
    val joinCode: String = "",
    val acceptsOrders: Boolean = true
)

/** Load active owner restaurants and their permanent codes from the protected code table. */
fun loadOwnerRestaurants(accessToken: String): List<OwnerRestaurant> {
    require(accessToken.isNotBlank()) { "جلسة المالك غير متوفرة." }
    val membershipUrl = URL(
        "$STORAGE_URL/rest/v1/restaurant_members?select=restaurant_id" +
            "&role=eq.owner&is_active=eq.true&order=created_at.asc"
    )
    val membershipConnection = membershipUrl.openConnection() as HttpURLConnection
    val restaurantIds = try {
        membershipConnection.requestMethod = "GET"
        membershipConnection.connectTimeout = 15000
        membershipConnection.readTimeout = 15000
        membershipConnection.setRequestProperty("apikey", STORAGE_KEY)
        membershipConnection.setRequestProperty("Authorization", "Bearer $accessToken")
        val code = membershipConnection.responseCode
        val response = (if (code in 200..299) membershipConnection.inputStream else membershipConnection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر تحميل مطاعم حساب المالك (HTTP $code): ${response.take(180)}")
        val rows = JSONArray(response)
        buildList {
            for (i in 0 until rows.length()) {
                val id = rows.getJSONObject(i).optString("restaurant_id").trim()
                if (id.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")) && id !in this) add(id)
            }
        }
    } finally {
        membershipConnection.disconnect()
    }
    if (restaurantIds.isEmpty()) throw Exception("لا يوجد متجر نشط مرتبط بحساب المالك.")

    val idFilter = restaurantIds.joinToString(",")
    val restaurantsConnection = URL(
        "$STORAGE_URL/rest/v1/restaurants?select=id,name,status,accepts_orders&id=in.($idFilter)&order=created_at.asc"
    ).openConnection() as HttpURLConnection
    val restaurants = try {
        restaurantsConnection.requestMethod = "GET"
        restaurantsConnection.connectTimeout = 15000
        restaurantsConnection.readTimeout = 15000
        restaurantsConnection.setRequestProperty("apikey", STORAGE_KEY)
        restaurantsConnection.setRequestProperty("Authorization", "Bearer $accessToken")
        val code = restaurantsConnection.responseCode
        val response = (if (code in 200..299) restaurantsConnection.inputStream else restaurantsConnection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر تحميل أسماء المطاعم (HTTP $code): ${response.take(180)}")
        val rows = JSONArray(response)
        buildMap<String, OwnerRestaurant> {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val id = row.optString("id").trim()
                if (id in restaurantIds) put(
                    id,
                    OwnerRestaurant(
                        id = id,
                        name = row.optString("name", "متجر"),
                        status = row.optString("status", ""),
                        joinCode = "",
                        acceptsOrders = row.optBoolean("accepts_orders", true)
                    )
                )
            }
        }
    } finally {
        restaurantsConnection.disconnect()
    }

    val codesConnection = URL(
        "$STORAGE_URL/rest/v1/restaurant_join_codes?select=restaurant_id,join_code&restaurant_id=in.($idFilter)"
    ).openConnection() as HttpURLConnection
    val codes = try {
        codesConnection.requestMethod = "GET"
        codesConnection.connectTimeout = 15000
        codesConnection.readTimeout = 15000
        codesConnection.setRequestProperty("apikey", STORAGE_KEY)
        codesConnection.setRequestProperty("Authorization", "Bearer $accessToken")
        val code = codesConnection.responseCode
        val response = (if (code in 200..299) codesConnection.inputStream else codesConnection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر تحميل رمز المتجر (HTTP $code): ${response.take(180)}")
        val rows = JSONArray(response)
        buildMap<String, String> {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val id = row.optString("restaurant_id").trim()
                val joinCode = row.optString("join_code").trim()
                if (id in restaurantIds && joinCode.matches(Regex("^ROYAL-[A-F0-9]{12}$"))) put(id, joinCode)
            }
        }
    } finally {
        codesConnection.disconnect()
    }

    val result = restaurantIds.mapNotNull { id ->
        restaurants[id]?.copy(joinCode = codes[id].orEmpty())
    }
    if (result.isEmpty()) throw Exception("تعذر العثور على المطاعم المرتبطة بحسابك.")
    // A restaurant without a join code still loads; the owner screen shows the code as unavailable.
    return result
}

/**
 * Resolve the first active owner restaurant using the authenticated session.
 * The query is constrained by restaurant_members RLS, so it cannot return
 * another account's tenant.
 */
fun resolveOwnerRestaurantId(accessToken: String): String {
    require(accessToken.isNotBlank()) { "جلسة المالك غير متوفرة." }

    val url = URL(
        "$STORAGE_URL/rest/v1/restaurant_members" +
            "?select=restaurant_id&role=eq.owner&is_active=eq.true" +
            "&order=created_at.asc&limit=1"
    )
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", STORAGE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Accept", "application/json")

        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw Exception("تعذر تحديد متجر المالك (HTTP $code).")
        }

        val rows = JSONArray(response)
        if (rows.length() == 0) {
            throw Exception("لا يوجد متجر نشط مرتبط بحساب المالك.")
        }

        val restaurantId = rows.getJSONObject(0).optString("restaurant_id").trim()
        if (!restaurantId.matches(
                Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
            )
        ) {
            throw Exception("تعذر التحقق من معرّف المتجر.")
        }
        return restaurantId
    } finally {
        connection.disconnect()
    }
}

fun uploadProductImage(
    accessToken: String,
    bytes: ByteArray,
    mimeType: String,
    restaurantId: String? = null
): String {
    val normalizedMimeType = mimeType.lowercase()
    val extension = when (normalizedMimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/jpeg", "image/jpg" -> "jpg"
        else -> throw Exception("نوع الصورة غير مدعوم. استخدم JPG أو PNG أو WEBP.")
    }

    if (bytes.isEmpty()) throw Exception("ملف الصورة فارغ.")
    if (bytes.size > 10 * 1024 * 1024) {
        throw Exception("حجم الصورة أكبر من 10 ميغابايت.")
    }

    val scopedRestaurantId = restaurantId?.takeIf { it.isNotBlank() }
        ?: resolveOwnerRestaurantId(accessToken)
    val fileName = "$scopedRestaurantId/${UUID.randomUUID()}.$extension"
    val encodedPath = fileName.split("/").joinToString("/") {
        java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")
    }
    val url = URL(
        "$STORAGE_URL/storage/v1/object/product-images/$encodedPath"
    )
    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.doOutput = true
        connection.setRequestProperty("apikey", STORAGE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", normalizedMimeType)
        connection.setRequestProperty("x-upsert", "true")
        connection.outputStream.use { it.write(bytes) }

        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw Exception("فشل رفع صورة المتجر (HTTP $code): " + response.take(240))
        }
    } finally {
        connection.disconnect()
    }

    return "$STORAGE_URL/storage/v1/object/public/product-images/$encodedPath"
}


/** Open or close the store for new orders (owner only; enforced by the database trigger). */
fun setStoreAcceptsOrders(accessToken: String, restaurantId: String, acceptsOrders: Boolean) {
    val connection = URL("$STORAGE_URL/rest/v1/restaurants?id=eq.$restaurantId").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "PATCH"
        connection.doOutput = true
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", STORAGE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Prefer", "return=minimal")
        val body = JSONObject().put("accepts_orders", acceptsOrders).toString()
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        if (code !in 200..299) {
            val response = (connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw Exception("تعذر تغيير حالة المتجر (HTTP $code): ${response.take(180)}")
        }
    } finally {
        connection.disconnect()
    }
}
