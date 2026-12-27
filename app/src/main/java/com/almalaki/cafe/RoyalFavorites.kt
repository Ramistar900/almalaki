package com.almalaki.cafe

import android.content.Context

/**
 * المنتجات المفضّلة للزبون، تُحفظ على الجهاز فقط ولا تُرسل إلى الخادم.
 */
object RoyalFavorites {
    private const val PREFS_NAME = "royal_favorites"
    private const val KEY_IDS = "product_ids"

    fun isFavorite(context: Context, productId: Int): Boolean =
        ids(context).contains(productId.toString())

    /** يبدّل حالة المفضلة ويعيد الحالة الجديدة. */
    fun toggle(context: Context, productId: Int): Boolean {
        val current = ids(context).toMutableSet()
        val key = productId.toString()
        val nowFavorite = if (current.contains(key)) {
            current.remove(key)
            false
        } else {
            current.add(key)
            true
        }
        prefs(context).edit().putStringSet(KEY_IDS, current).apply()
        return nowFavorite
    }

    private fun ids(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_IDS, emptySet()) ?: emptySet()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
