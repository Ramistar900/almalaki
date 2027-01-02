package com.almalaki.cafe

import android.content.Context
import org.json.JSONObject

/**
 * حفظ السلة محلياً حتى لا تضيع عند إغلاق التطبيق.
 * كل سلة مرتبطة بمفتاح (المستخدم + المتجر) حتى لا تختلط سلة متجر بآخر.
 */
object RoyalPersistentCart {
    private const val PREFS_NAME = "royal_cart_persistence"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context, owner: String): Map<Int, Int> {
        if (owner.isBlank()) return emptyMap()
        val raw = prefs(context).getString(owner, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = mutableMapOf<Int, Int>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toIntOrNull() ?: continue
                val qty = json.optInt(key, 0)
                if (qty > 0) result[id] = qty
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    fun save(context: Context, owner: String, cart: Map<Int, Int>) {
        if (owner.isBlank()) return
        val editor = prefs(context).edit()
        val positive = cart.filterValues { it > 0 }
        if (positive.isEmpty()) {
            editor.remove(owner)
        } else {
            val json = JSONObject()
            positive.forEach { (id, qty) -> json.put(id.toString(), qty) }
            editor.putString(owner, json.toString())
        }
        editor.apply()
    }
}
