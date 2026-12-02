package com.almalaki.royaltv

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Calendar

/**
 * Persistent day/night appearance for ROYAL TV.
 * "auto" switches at 06:00 and 18:00 using the device's local time.
 */
object RoyalTVAppearanceSettings {
    private const val PREFS = "royal_tv_options"
    private const val KEY_MODE = "appearance_mode"

    var mode by mutableStateOf("night")
        private set

    var isDayMode by mutableStateOf(false)
        private set

    fun initialize(context: Context) {
        mode = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MODE, "night")
            ?.takeIf { it in setOf("night", "day", "auto") } ?: "night"
        refresh()
    }

    fun setMode(context: Context, value: String) {
        val safe = value.takeIf { it in setOf("night", "day", "auto") } ?: "night"
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, safe).apply()
        mode = safe
        refresh()
    }

    fun refresh() {
        isDayMode = when (mode) {
            "day" -> true
            "night" -> false
            else -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                hour in 6..17
            }
        }
    }
}
