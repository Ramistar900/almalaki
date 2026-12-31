package com.almalaki.cafe

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
    val availability: String = "available",
    val stockQuantity: Int? = null,
    val newBadgeUntilMs: Long? = null,
    val discountEnabled: Boolean = false,
    val discountPercent: Int = 0,
    val isFeatured: Boolean = false,
    /** كل صور المنتج بالترتيب؛ الصورة الأساسية أولاً. */
    val imageUrls: List<String> = emptyList()
) {
    /** السعر الذي يدفعه الزبون بعد الخصم (إن وُجد). */
    val effectivePrice: Double
        get() = if (discountEnabled && discountPercent in 1..90) {
            Math.round(price * (100 - discountPercent)) / 100.0
        } else {
            price
        }

    val isNewNow: Boolean
        get() = newBadgeUntilMs != null && newBadgeUntilMs > System.currentTimeMillis()

    val isUnavailable: Boolean
        get() = availability == "unavailable" || stockQuantity == 0
}

/** الحقول الإضافية لشاشة تعديل المنتج، تُرسل مع الحفظ. */
data class ProductEditorExtras(
    val description: String,
    val availability: String,
    val stockQuantity: Int?,
    val newBadgeUntilMs: Long?,
    val discountEnabled: Boolean,
    val discountPercent: Int,
    val isFeatured: Boolean = false
) {
    fun applyTo(body: JSONObject) {
        body.put("is_featured", isFeatured)
        body.put("description", description)
        body.put("availability_status", availability)
        body.put("stock_quantity", stockQuantity ?: JSONObject.NULL)
        body.put("new_badge_until_ms", newBadgeUntilMs ?: JSONObject.NULL)
        body.put("discount_enabled", discountEnabled)
        body.put("discount_percent", discountPercent)
    }
}

fun loadProducts(accessToken: String? = null, restaurantId: String? = null): List<Product> {
    require(!accessToken.isNullOrBlank()) {
        "جلسة المالك غير متوفرة. لا يمكن تحميل منتجات دون تحديد حساب ومتجر."
    }
    val scopedRestaurantId = restaurantId?.takeIf { it.isNotBlank() }
        ?: resolveOwnerRestaurantId(accessToken)
    require(
        scopedRestaurantId.matches(
            Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        )
    ) { "معرّف المتجر غير صالح؛ أوقف التحميل لحماية بيانات المتاجر." }

    val url = URL(
        "$SUPABASE_URL/rest/v1/products" +
                "?select=id,name,category,price,image_url,description,availability_status,stock_quantity,new_badge_until_ms,discount_enabled,discount_percent,is_featured" +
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
                availability = item.optString("availability_status", "available"),
                stockQuantity = if (item.isNull("stock_quantity")) null else item.optInt("stock_quantity"),
                newBadgeUntilMs = if (item.isNull("new_badge_until_ms")) null else item.optLong("new_badge_until_ms"),
                discountEnabled = item.optBoolean("discount_enabled", false),
                discountPercent = item.optInt("discount_percent", 0),
                isFeatured = item.optBoolean("is_featured", false)
            )
        )
    }

    val gallery = runCatching { fetchOwnerProductGallery(accessToken, scopedRestaurantId) }
        .getOrDefault(emptyMap())
    return result.withGallery(gallery)
}

fun addProduct(
    accessToken: String,
    name: String,
    category: String,
    price: Double,
    imageUrl: String,
    restaurantId: String? = null,
    extras: ProductEditorExtras? = null
): Long? {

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
        "return=representation"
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
                name.trim()
            )

            extras?.applyTo(this)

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

    val response = connection.inputStream.bufferedReader().use { it.readText() }
    connection.disconnect()
    return JSONArray(response).optJSONObject(0)?.optLong("id")?.takeIf { it > 0 }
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
