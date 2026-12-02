package com.almalaki.royaltv

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local, versioned backup for ROYAL TV options and broadcast identity.
 * No network or account data is included.
 */
object RoyalTVOptionsBackup {
    private const val MAX_LOGO_BYTES = 5 * 1024 * 1024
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
                if (!(file == "royal_tv_broadcast_settings" && key == "logo_uri") &&
                    !(file == "royal_tv_options" && key in setOf("last_wifi_direct_device", "last_receiver_host", "sleep_timer_end_at"))) {
                    when (value) {
                        is String, is Boolean, is Int, is Long, is Float, is Double ->
                            values.put(key, value)
                        is Set<*> -> values.put(key, JSONArray(value.filterIsInstance<String>()))
                    }
                }
            }
            all.put(file, values)
        }
        val logoUri = context.getSharedPreferences(
            "royal_tv_broadcast_settings",
            Context.MODE_PRIVATE
        ).getString("logo_uri", null)
        if (!logoUri.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(logoUri))?.use { input ->
                    val bytes = input.readBytes()
                    if (bytes.size <= MAX_LOGO_BYTES) {
                        root.put("logoImageBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                    }
                }
            }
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
            val logoBase64 = root.optString("logoImageBase64", "")
            if (logoBase64.isBlank()) {
                context.getSharedPreferences("royal_tv_broadcast_settings", Context.MODE_PRIVATE)
                    .edit().remove("logo_uri").putBoolean("logo_enabled", false).apply()
            }
            if (logoBase64.isNotBlank()) {
                val logoBytes = Base64.decode(logoBase64, Base64.DEFAULT)
                require(logoBytes.isNotEmpty() && logoBytes.size <= MAX_LOGO_BYTES)
                val logoFile = File(context.filesDir, "royal_tv_restored_logo.img")
                logoFile.writeBytes(logoBytes)
                context.getSharedPreferences("royal_tv_broadcast_settings", Context.MODE_PRIVATE)
                    .edit()
                    .putString("logo_uri", Uri.fromFile(logoFile).toString())
                    .putBoolean("logo_enabled", true)
                    .commit()
            }
            RoyalTVBroadcastSettings.reload(context)
            RoyalTVTickerManager.reload(context)
            true
        }.getOrDefault(false)
    }
}
