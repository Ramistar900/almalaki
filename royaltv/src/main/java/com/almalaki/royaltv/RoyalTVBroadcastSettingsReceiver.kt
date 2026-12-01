package com.almalaki.royaltv

import android.content.Context
import org.json.JSONObject

/**
 * يستقبل إعدادات الهوية المرسلة من مركز تحكم تطبيق الملكي.
 */
object RoyalTVBroadcastSettingsReceiver {
    private const val SETTINGS_PREFIX = "IDENTITY_SETTINGS|"

    fun receive(context: Context, command: RoyalTVCommand): Boolean {
        if (command.type != RoyalTVCommandType.SHOW_CONTENT) return false
        if (!command.payload.startsWith(SETTINGS_PREFIX)) return false

        val jsonText = command.payload.removePrefix(SETTINGS_PREFIX)
        return runCatching {
            val settings = JSONObject(jsonText)
            RoyalTVBroadcastSettings.applyRemoteSettings(context, settings)
            if (settings.has("ticker_text")) {
                RoyalTVTickerManager.setText(
                    context,
                    settings.optString("ticker_text", "")
                )
            }
            true
        }.getOrDefault(false)
    }
}
