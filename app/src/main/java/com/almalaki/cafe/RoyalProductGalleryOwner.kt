package com.almalaki.cafe

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** صور المنتجات كلها لمتجر المالك، مرتبة حسب الخانة. */
fun fetchOwnerProductGallery(accessToken: String, restaurantId: String): Map<Int, List<String>> {
    val connection = URL(
        "$ADMIN_SUPABASE_URL/rest/v1/product_images" +
                "?select=product_id,image_url,sort_order" +
                "&restaurant_id=eq.$restaurantId&order=sort_order.asc"
    ).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        val code = connection.responseCode
        if (code !in 200..299) throw Exception("HTTP $code while loading product images")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        return parseProductGalleryJson(body)
    } finally {
        connection.disconnect()
    }
}

/** يستبدل صور المنتج بالكامل: يحذف الخانات القديمة ثم يكتب الروابط الجديدة بالترتيب. */
fun replaceProductGallery(
    accessToken: String,
    restaurantId: String,
    productId: Long,
    urls: List<String>
) {
    val delete = URL(
        "$ADMIN_SUPABASE_URL/rest/v1/product_images" +
                "?product_id=eq.$productId&restaurant_id=eq.$restaurantId"
    ).openConnection() as HttpURLConnection
    try {
        delete.requestMethod = "DELETE"
        delete.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        delete.setRequestProperty("Authorization", "Bearer $accessToken")
        delete.setRequestProperty("Prefer", "return=minimal")
        val code = delete.responseCode
        if (code !in 200..299) throw Exception("HTTP $code while clearing product images")
    } finally {
        delete.disconnect()
    }

    if (urls.isEmpty()) return

    val rows = JSONArray()
    urls.forEachIndexed { index, url ->
        rows.put(
            JSONObject()
                .put("product_id", productId)
                .put("restaurant_id", restaurantId)
                .put("image_url", url)
                .put("sort_order", index)
        )
    }
    val insert = URL("$ADMIN_SUPABASE_URL/rest/v1/product_images").openConnection() as HttpURLConnection
    try {
        insert.requestMethod = "POST"
        insert.doOutput = true
        insert.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        insert.setRequestProperty("Authorization", "Bearer $accessToken")
        insert.setRequestProperty("Content-Type", "application/json")
        insert.setRequestProperty("Prefer", "return=minimal")
        insert.outputStream.use { it.write(rows.toString().toByteArray(Charsets.UTF_8)) }
        val code = insert.responseCode
        if (code !in 200..299) {
            val error = insert.errorStream?.bufferedReader()?.readText().orEmpty()
            throw Exception("HTTP $code while saving product images: $error")
        }
    } finally {
        insert.disconnect()
    }
}
