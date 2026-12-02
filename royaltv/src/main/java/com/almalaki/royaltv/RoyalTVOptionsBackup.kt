package com.almalaki.royaltv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local, versioned backup for ROYAL TV options and broadcast identity.
 * No network or account data is included.
 */
object RoyalTVOptionsBackup {
    private val preferenceFiles = listOf(
        "royal_tv_broadcast_settings",
        "royal_tv_ticker",
        "royal_tv_options",
        "royal_tv_connection_settings"
    )

    fun export(context: Context): String {
        val root = JSONObject().put("format", "royal-tv-options").put("version", 1)
        val all = JSONObject()
        preferenceFiles.forEach { file ->
            val values = JSONObject()
            context.getSharedPreferences(file, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                when (value) {
                    is String, is Boolean, is Int, is Long, is Float, is Double ->
                        values.put(key, value)
                    is Set<*> -> values.put(key, JSONArray(value.filterIsInstance<String>()))
                }
            }
            all.put(file, values)
        }
        return root.put("preferences", all).toString(2)
    }

    fun import(context: Context, raw: String): Boolean {
        return runCatching {
            val root = JSONObject(raw)
            require(root.optString("format") == "royal-tv-options")
            require(root.optInt("version") == 1)
            val all = root.getJSONObject("preferences")
            preferenceFiles.forEach { file ->
                val values = all.optJSONObject(file) ?: JSONObject()
                val editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear()
                values.keys().forEach { key ->
                    when (val value = values.get(key)) {
                        is String -> editor.putString(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Double -> editor.putFloat(key, value.toFloat())
                        is JSONArray -> {
                            val set = buildSet {
                                for (i in 0 until value.length()) add(value.optString(i))
                            }
                            editor.putStringSet(key, set)
                        }
                    }
                }
                check(editor.commit())
            }
            RoyalTVBroadcastSettings.reload(context)
            RoyalTVTickerManager.reload(context)
            true
        }.getOrDefault(false)
    }
}
