package com.almalaki.royaltv

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * إعدادات هوية البث الخاصة بتطبيق ROYAL TV المستقل.
 * منفصلة عن إعدادات تطبيق الملكي.
 */
object RoyalTVBroadcastSettings {
    private const val PREFS_NAME = "royal_tv_broadcast_settings"
    private const val KEY_TICKER_ENABLED = "ticker_enabled"
    private const val KEY_LOGO_URI = "logo_uri"
    private const val KEY_REGION_LABEL = "region_label"
    private const val KEY_LOGO_SIZE_PERCENT = "logo_size_percent"

    private val _tickerEnabled = MutableStateFlow(true)
    val tickerEnabled: StateFlow<Boolean> = _tickerEnabled.asStateFlow()

    private val _logoUri = MutableStateFlow<String?>(null)
    val logoUri: StateFlow<String?> = _logoUri.asStateFlow()

    private val _regionLabel = MutableStateFlow("دمشق")
    val regionLabel: StateFlow<String> = _regionLabel.asStateFlow()

    private val _logoSizePercent = MutableStateFlow(100)
    val logoSizePercent: StateFlow<Int> = _logoSizePercent.asStateFlow()

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _tickerEnabled.value = prefs.getBoolean(KEY_TICKER_ENABLED, true)
            _logoUri.value = prefs.getString(KEY_LOGO_URI, null)
            _regionLabel.value = prefs.getString(KEY_REGION_LABEL, "دمشق") ?: "دمشق"
            _logoSizePercent.value = prefs.getInt(KEY_LOGO_SIZE_PERCENT, 100).coerceIn(0, 100)
            initialized = true
        }
    }

    fun isTickerEnabled(context: Context): Boolean {
        initialize(context)
        return _tickerEnabled.value
    }

    fun setTickerEnabled(context: Context, enabled: Boolean) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_TICKER_ENABLED, enabled).apply()
        _tickerEnabled.value = enabled
    }

    fun setLogoUri(context: Context, uri: String?) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LOGO_URI, uri).apply()
        _logoUri.value = uri
    }

    fun setLogoSizePercent(context: Context, value: Int) {
        initialize(context)
        val cleanValue = value.coerceIn(0, 100)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_LOGO_SIZE_PERCENT, cleanValue).apply()
        _logoSizePercent.value = cleanValue
    }

    fun setRegionLabel(context: Context, value: String) {
        initialize(context)
        val cleanValue = value.trim().take(32)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_REGION_LABEL, cleanValue).apply()
        _regionLabel.value = cleanValue
    }
}
