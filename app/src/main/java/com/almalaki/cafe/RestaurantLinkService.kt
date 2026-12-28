package com.almalaki.cafe

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val RESTAURANT_LINK_URL = "https://duvxxskgdmgrtaleedqu.supabase.co"
private const val RESTAURANT_LINK_KEY = "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"
private const val RESTAURANT_LINK_PREFS = "royal_restaurant_links"
const val ROYAL_DEFAULT_RESTAURANT_ID = "b3acfc71-25b1-47c6-912f-e0e6c8567f6c"
const val ROYAL_DEFAULT_RESTAURANT_CODE = "ROYAL-93E22632214A"

data class RoyalLinkedRestaurant(
    val id: String,
    val name: String,
    val joinCode: String = ""
)

fun loadRoyalLinkedRestaurants(context: Context): List<RoyalLinkedRestaurant> {
    val raw = context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .getString("linked_restaurants", "[]") ?: "[]"
    val linked = runCatching {
        val json = JSONArray(raw)
        buildList {
            for (i in 0 until json.length()) {
                val item = json.optJSONObject(i) ?: continue
                val id = item.optString("id").trim()
                val name = item.optString("name").trim()
                val code = item.optString("join_code").trim()
                if (id.isNotBlank() && name.isNotBlank() && code.isNotBlank()) {
                    add(RoyalLinkedRestaurant(id, name, code))
                }
            }
        }
    }.getOrDefault(emptyList())
    return listOf(RoyalLinkedRestaurant(ROYAL_DEFAULT_RESTAURANT_ID, "الملكي", ROYAL_DEFAULT_RESTAURANT_CODE)) +
        linked.filterNot { it.id == ROYAL_DEFAULT_RESTAURANT_ID }
}

fun saveRoyalLinkedRestaurants(
    context: Context,
    restaurants: List<RoyalLinkedRestaurant>
) {
    val array = JSONArray()
    restaurants
        .filterNot { it.id == ROYAL_DEFAULT_RESTAURANT_ID }
        .distinctBy { it.id }
        .forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("join_code", it.joinCode)
            )
        }
    context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("linked_restaurants", array.toString())
        .apply()
}

fun syncRoyalLinkedRestaurants(context: Context): List<RoyalLinkedRestaurant> {
    val cloud = RoyalCustomerCloud.loadRestaurants()
    saveRoyalLinkedRestaurants(context, cloud)
    return loadRoyalLinkedRestaurants(context)
}

fun loadRoyalActiveRestaurant(context: Context): RoyalLinkedRestaurant {
    val prefs = context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
    val id = prefs.getString("active_restaurant_id", ROYAL_DEFAULT_RESTAURANT_ID)
        ?: ROYAL_DEFAULT_RESTAURANT_ID
    return loadRoyalLinkedRestaurants(context).firstOrNull { it.id == id }
        ?: RoyalLinkedRestaurant(ROYAL_DEFAULT_RESTAURANT_ID, "الملكي", ROYAL_DEFAULT_RESTAURANT_CODE)
}

fun saveRoyalActiveRestaurant(context: Context, restaurant: RoyalLinkedRestaurant) {
    context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("active_restaurant_id", restaurant.id)
        .apply()
}

fun linkRoyalRestaurant(context: Context, code: String): RoyalLinkedRestaurant {
    val restaurant = RoyalCustomerCloud.linkRestaurant(code)
    val all = loadRoyalLinkedRestaurants(context)
        .filterNot { it.id == restaurant.id || it.id == ROYAL_DEFAULT_RESTAURANT_ID } + restaurant
    saveRoyalLinkedRestaurants(context, all)
    saveRoyalActiveRestaurant(context, restaurant)
    if (restaurant.id == ROYAL_DEFAULT_RESTAURANT_ID) {
        setCustomerLinkedDefaultRestaurant(context, true)
    }
    setCustomerLinkedRestaurant(context, true)
    return restaurant
}

private const val RESTAURANT_LINKED_PREF = "has_customer_linked_restaurant"
private const val DEFAULT_RESTAURANT_LINKED_PREF = "has_customer_linked_default_restaurant"

fun hasCustomerLinkedRestaurant(context: Context): Boolean =
    context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .getBoolean(RESTAURANT_LINKED_PREF, false)

fun setCustomerLinkedRestaurant(context: Context, linked: Boolean) {
    context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .edit().putBoolean(RESTAURANT_LINKED_PREF, linked).apply()
}

fun hasCustomerLinkedDefaultRestaurant(context: Context): Boolean =
    context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .getBoolean(DEFAULT_RESTAURANT_LINKED_PREF, false)

fun setCustomerLinkedDefaultRestaurant(context: Context, linked: Boolean) {
    context.getSharedPreferences(RESTAURANT_LINK_PREFS, Context.MODE_PRIVATE)
        .edit().putBoolean(DEFAULT_RESTAURANT_LINKED_PREF, linked).apply()
}

fun selectRoyalRestaurant(context: Context, restaurant: RoyalLinkedRestaurant) {
    // Selecting the default placeholder is not proof that a customer linked a store.
    // The actual link flow and a verified cloud snapshot set this flag explicitly.
    saveRoyalActiveRestaurant(context, restaurant)
}

fun loadProductsForRestaurantCode(code: String): List<Product> {
    val response = restaurantRpc(
        "get_restaurant_products",
        JSONObject().put("p_code", code.trim().uppercase())
    )
    val json = JSONArray(response)
    val products = buildList {
        for (i in 0 until json.length()) {
            val item = json.getJSONObject(i)
            add(Product(
                id = item.getInt("id"),
                name = item.getString("name"),
                category = item.optString("category", ""),
                price = item.optDouble("price", 0.0),
                imageUrl = item.optString("image_url", ""),
                description = item.optString("description", ""),
                availability = item.optString("availability_status", "available"),
                stockQuantity = if (item.isNull("stock_quantity")) null else item.optInt("stock_quantity"),
                newBadgeUntilMs = if (item.isNull("new_badge_until_ms")) null else item.optLong("new_badge_until_ms"),
                discountEnabled = item.optBoolean("discount_enabled", false),
                discountPercent = item.optInt("discount_percent", 0)
            ))
        }
    }
    val gallery = runCatching {
        parseProductGalleryJson(
            restaurantRpc(
                "get_restaurant_product_images",
                JSONObject().put("p_code", code.trim().uppercase())
            )
        )
    }.getOrDefault(emptyMap())
    return products.withGallery(gallery)
}

fun loadCustomerSectionsForRestaurantCode(code: String): List<CustomerSection> {
    val response = restaurantRpc(
        "get_restaurant_sections",
        JSONObject().put("p_code", code.trim().uppercase())
    )
    val json = JSONArray(response)
    return buildList {
        for (i in 0 until json.length()) {
            val item = json.getJSONObject(i)
            val categoriesJson = item.optJSONArray("category_names") ?: JSONArray()
            val categories = buildList {
                for (j in 0 until categoriesJson.length()) {
                    categoriesJson.optString(j).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                }
            }
            add(CustomerSection(
                sectionKey = item.optString("section_key"),
                title = item.optString("title"),
                categoryNames = categories,
                enabled = item.optBoolean("enabled", true),
                sortOrder = item.optInt("sort_order", 0)
            ))
        }
    }
}

private fun restaurantRpc(functionName: String, body: JSONObject): String {
    val connection = URL("$RESTAURANT_LINK_URL/rest/v1/rpc/$functionName")
        .openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.doOutput = true
        connection.setRequestProperty("apikey", RESTAURANT_LINK_KEY)
        connection.setRequestProperty("Authorization", "Bearer $RESTAURANT_LINK_KEY")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw Exception("تعذر الاتصال بالمتجر (HTTP $code): " + response.ifBlank { "حاول مجددًا." })
        }
        return response
    } finally {
        connection.disconnect()
    }
}
