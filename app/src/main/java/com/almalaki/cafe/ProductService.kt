package com.almalaki.cafe

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.math.BigDecimal
import java.math.RoundingMode

private const val SUPABASE_URL =
    "https://duvxxskgdmgrtaleedqu.supabase.co"

private const val SUPABASE_KEY =
    "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"

data class Product(
    val id: Int,
    val name: String,
    val category: String,
    val price: Double,
    val imageUrl: String,
    val description: String = "",
    val availabilityStatus: String = "available",
    val stockQuantity: Int? = null,
    val newBadgeUntilMs: Long? = null,
    val discountEnabled: Boolean = false,
    val discountPercent: Double = 0.0
) {
    val isAvailable: Boolean
        get() = availabilityStatus != "unavailable" && (stockQuantity == null || stockQuantity > 0)

    val effectivePrice: Double
        get() = if (discountEnabled && discountPercent in 0.0..90.0) {
            BigDecimal.valueOf(price)
                .multiply(BigDecimal.valueOf(100L - discountPercent.toLong()))
                .divide(BigDecimal.valueOf(100L), 2, RoundingMode.HALF_UP)
                .toDouble()
        } else price

    val isNew: Boolean
        get() = (newBadgeUntilMs ?: 0L) > System.currentTimeMillis()
}

fun loadProducts(accessToken: String? = null, restaurantId: String? = null): List<Product> {
    require(!accessToken.isNullOrBlank()) {
        "جلسة المالك غير متوفرة. لا يمكن تحميل منتجات دون تحديد حساب ومطعم."
    }
    val scopedRestaurantId = restaurantId?.takeIf { it.isNotBlank() }
        ?: resolveOwnerRestaurantId(accessToken)
    require(
        scopedRestaurantId.matches(
            Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        )
    ) { "معرّف المطعم غير صالح؛ أوقف التحميل لحماية بيانات المتاجر." }

    val url = URL(
        "$SUPABASE_URL/rest/v1/products" +
                "?select=id,name,category,price,image_url,description,availability_status,stock_quantity,new_badge_until_ms,discount_enabled,discount_percent" +
                "&restaurant_id=eq.$scopedRestaurantId&order=id.asc"
    )

    val connection =
        url.openConnection() as HttpURLConnection

    connection.requestMethod = "GET"

    connection.setRequestProperty(
        "apikey",
        SUPABASE_KEY
    )

    connection.setRequestProperty(
        "Authorization",
        "Bearer ${accessToken?.takeIf { it.isNotBlank() } ?: SUPABASE_KEY}"
    )

    val code = connection.responseCode

    if (code !in 200..299) {

        val error =
            connection.errorStream
                ?.bufferedReader()
                ?.readText()
                ?: "خطأ في تحميل المنتجات"

        connection.disconnect()

        throw Exception(
            "HTTP $code: $error"
        )
    }

    val response =
        connection.inputStream
            .bufferedReader()
            .readText()

    connection.disconnect()

    val json = JSONArray(response)

    val result =
        mutableListOf<Product>()

    for (i in 0 until json.length()) {

        val item =
            json.getJSONObject(i)

        result.add(
            Product(
                id = item.getInt("id"),
                name = item.getString("name"),
                category =
                    item.optString(
                        "category",
                        ""
                    ),
                price =
                    item.getDouble("price"),
                imageUrl =
                    item.optString(
                        "image_url",
                        ""
                    ),
                description = item.optString("description", ""),
                availabilityStatus = item.optString("availability_status", "available"),
                stockQuantity = if (item.isNull("stock_quantity")) null else item.optInt("stock_quantity"),
                newBadgeUntilMs = if (item.isNull("new_badge_until_ms")) null else item.optLong("new_badge_until_ms"),
                discountEnabled = item.optBoolean("discount_enabled", false),
                discountPercent = item.optDouble("discount_percent", 0.0)
            )
        )
    }

    return result
}

fun addProduct(
    accessToken: String,
    name: String,
    category: String,
    price: Double,
    imageUrl: String,
    restaurantId: String? = null
) {

    val scopedRestaurantId = restaurantId?.takeIf { it.isNotBlank() }
        ?: resolveOwnerRestaurantId(accessToken)
    val url = URL(
        "$SUPABASE_URL/rest/v1/products"
    )

    val connection =
        url.openConnection() as HttpURLConnection

    connection.requestMethod = "POST"
    connection.doOutput = true

    connection.setRequestProperty(
        "apikey",
        SUPABASE_KEY
    )

    connection.setRequestProperty(
        "Authorization",
        "Bearer $accessToken"
    )

    connection.setRequestProperty(
        "Content-Type",
        "application/json"
    )

    connection.setRequestProperty(
        "Prefer",
        "return=minimal"
    )

    val body =
        JSONObject().apply {

            put(
                "name",
                name.trim()
            )

            put(
                "price",
                price
            )

            put(
                "category",
                category.trim()
            )

            put(
                "image_url",
                imageUrl
            )

            put(
                "description",
                ""
            )

            put(
                "restaurant_id",
                scopedRestaurantId
            )
        }.toString()

    connection.outputStream.use {
        it.write(
            body.toByteArray(
                Charsets.UTF_8
            )
        )
    }

    val code =
        connection.responseCode

    if (code !in 200..299) {

        val error =
            connection.errorStream
                ?.bufferedReader()
                ?.readText()
                ?: "خطأ أثناء إضافة المنتج"

        connection.disconnect()

        throw Exception(
            "HTTP $code: $error"
        )
    }

    connection.disconnect()
}

fun deleteProduct(
    accessToken: String,
    id: Int,
    restaurantId: String? = null
) {

    val scopedRestaurantId = restaurantId?.takeIf { it.isNotBlank() }
        ?: resolveOwnerRestaurantId(accessToken)
    val url = URL(
        "$SUPABASE_URL/rest/v1/products?id=eq.$id&restaurant_id=eq.$scopedRestaurantId"
    )

    val connection =
        url.openConnection() as HttpURLConnection

    connection.requestMethod = "DELETE"

    connection.setRequestProperty(
        "apikey",
        SUPABASE_KEY
    )

    connection.setRequestProperty(
        "Authorization",
        "Bearer $accessToken"
    )

    val code =
        connection.responseCode

    if (code !in 200..299) {

        val error =
            connection.errorStream
                ?.bufferedReader()
                ?.readText()
                ?: "خطأ أثناء حذف المنتج"

        connection.disconnect()

        throw Exception(
            "HTTP $code: $error"
        )
    }

    connection.disconnect()
}

fun formatPrice(
    price: Double
): String {

    return "%,.0f ل.س".format(price)
}


/**
 * Updates only product controls for the explicitly selected tenant.
 * The server-side RLS policy remains authoritative; an empty PATCH result is
 * treated as a failed authorization/not-found operation, never as success.
 */
fun updateProductControls(
    accessToken: String,
    restaurantId: String,
    productId: Int,
    description: String,
    availabilityStatus: String,
    stockQuantity: Int?,
    newBadgeUntilMs: Long?,
    discountEnabled: Boolean,
    discountPercent: Double
) {
    require(accessToken.isNotBlank()) { "جلسة المالك غير متوفرة." }
    require(restaurantId.matches(Regex("^[0-9a-fA-F-]{36}$"))) { "معرّف المتجر غير صالح." }
    require(availabilityStatus in setOf("available", "limited", "unavailable")) { "حالة التوفر غير صحيحة." }
    require(stockQuantity == null || stockQuantity >= 0) { "الكمية لا يمكن أن تكون سالبة." }
    require(availabilityStatus != "limited" || stockQuantity != null) { "حدد كمية فعلية عند اختيار توفر محدود." }
    require(discountPercent.isFinite() && discountPercent in 0.0..90.0 && discountPercent % 1.0 == 0.0) { "نسبة الخصم يجب أن تكون عددًا صحيحًا بين 0 و90." }

    val url = URL(
        "$SUPABASE_URL/rest/v1/products?id=eq.$productId&restaurant_id=eq.$restaurantId"
    )
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "PATCH"
        connection.doOutput = true
        connection.setRequestProperty("apikey", SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Prefer", "return=representation")
        val body = JSONObject().apply {
            put("description", description.trim())
            put("availability_status", availabilityStatus)
            if (stockQuantity == null) put("stock_quantity", JSONObject.NULL) else put("stock_quantity", stockQuantity)
            if (newBadgeUntilMs == null) put("new_badge_until_ms", JSONObject.NULL) else put("new_badge_until_ms", newBadgeUntilMs)
            put("discount_enabled", discountEnabled)
            put("discount_percent", if (discountEnabled) discountPercent.toInt() else 0)
        }.toString()
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val response = if (code in 200..299) {
            connection.inputStream.bufferedReader().use { it.readText() }
        } else {
            connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        }
        if (code !in 200..299) throw Exception("HTTP $code: $response")
        if (JSONArray(response).length() != 1) {
            throw Exception("لم يتم تعديل المنتج؛ تحقق من صلاحية المالك والمتجر المحدد.")
        }
    } finally {
        connection.disconnect()
    }
}
