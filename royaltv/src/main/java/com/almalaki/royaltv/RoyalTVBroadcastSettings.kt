package com.almalaki.royaltv

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * إعدادات هوية ROYAL TV التي تُستخدم داخل نافذة المحتوى
 * وكذلك في طبقة الهوية العائمة فوق التطبيقات الخارجية.
 */
object RoyalTVBroadcastSettings {
    private const val PREFS_NAME = "royal_tv_broadcast_settings"
    private const val KEY_TICKER_ENABLED = "ticker_enabled"
    private const val KEY_LOGO_URI = "logo_uri"
    private const val KEY_REGION_LABEL = "region_label"
    private const val KEY_IDENTITY_ENABLED = "identity_enabled"
    private const val KEY_LOGO_ENABLED = "logo_enabled"
    private const val KEY_CLOCK_ENABLED = "clock_enabled"
    private const val KEY_LIVE_ENABLED = "live_enabled"
    private const val KEY_LIVE_TEXT = "live_text"
    private const val KEY_SPORTS_MODE = "sports_mode"
    private const val KEY_LOGO_SIZE_PERCENT = "logo_size_percent"
    private const val KEY_TICKER_SIZE_PERCENT = "ticker_size_percent"

    private val _identityEnabled = MutableStateFlow(true)
    val identityEnabled: StateFlow<Boolean> = _identityEnabled.asStateFlow()

    private val _logoEnabled = MutableStateFlow(true)
    val logoEnabled: StateFlow<Boolean> = _logoEnabled.asStateFlow()

    private val _tickerEnabled = MutableStateFlow(true)
    val tickerEnabled: StateFlow<Boolean> = _tickerEnabled.asStateFlow()

    private val _clockEnabled = MutableStateFlow(true)
    val clockEnabled: StateFlow<Boolean> = _clockEnabled.asStateFlow()

    private val _liveEnabled = MutableStateFlow(true)
    val liveEnabled: StateFlow<Boolean> = _liveEnabled.asStateFlow()

    private val _liveText = MutableStateFlow("مباشر")
    val liveText: StateFlow<String> = _liveText.asStateFlow()

    private val _sportsMode = MutableStateFlow(false)
    val sportsMode: StateFlow<Boolean> = _sportsMode.asStateFlow()

    private val _logoSizePercent = MutableStateFlow(100)
    val logoSizePercent: StateFlow<Int> = _logoSizePercent.asStateFlow()

    private val _tickerSizePercent = MutableStateFlow(100)
    val tickerSizePercent: StateFlow<Int> = _tickerSizePercent.asStateFlow()

    private val _logoUri = MutableStateFlow<String?>(null)
    val logoUri: StateFlow<String?> = _logoUri.asStateFlow()

    private val _regionLabel = MutableStateFlow("دمشق")
    val regionLabel: StateFlow<String> = _regionLabel.asStateFlow()

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )
            _identityEnabled.value = prefs.getBoolean(KEY_IDENTITY_ENABLED, true)
            _logoEnabled.value = prefs.getBoolean(KEY_LOGO_ENABLED, true)
            _tickerEnabled.value = prefs.getBoolean(KEY_TICKER_ENABLED, true)
            _clockEnabled.value = prefs.getBoolean(KEY_CLOCK_ENABLED, true)
            _liveEnabled.value = prefs.getBoolean(KEY_LIVE_ENABLED, true)
            _liveText.value = prefs.getString(KEY_LIVE_TEXT, "مباشر") ?: "مباشر"
            _sportsMode.value = prefs.getBoolean(KEY_SPORTS_MODE, false)
            _logoSizePercent.value = prefs.getInt(KEY_LOGO_SIZE_PERCENT, 100).coerceIn(60, 160)
            _tickerSizePercent.value = prefs.getInt(KEY_TICKER_SIZE_PERCENT, 100).coerceIn(60, 160)
            _logoUri.value = prefs.getString(KEY_LOGO_URI, null)
            _regionLabel.value = prefs.getString(KEY_REGION_LABEL, "دمشق") ?: "دمشق"
            initialized = true
        }
    }

    fun applyRemoteSettings(context: Context, json: JSONObject) {
        initialize(context)
        val prefs = context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val editor = prefs.edit()

        if (json.has(KEY_IDENTITY_ENABLED)) {
            _identityEnabled.value = json.optBoolean(KEY_IDENTITY_ENABLED, true)
            editor.putBoolean(KEY_IDENTITY_ENABLED, _identityEnabled.value)
        }
        if (json.has(KEY_LOGO_ENABLED)) {
            _logoEnabled.value = json.optBoolean(KEY_LOGO_ENABLED, true)
            editor.putBoolean(KEY_LOGO_ENABLED, _logoEnabled.value)
        }
        if (json.has(KEY_TICKER_ENABLED)) {
            _tickerEnabled.value = json.optBoolean(KEY_TICKER_ENABLED, true)
            editor.putBoolean(KEY_TICKER_ENABLED, _tickerEnabled.value)
        }
        if (json.has(KEY_CLOCK_ENABLED)) {
            _clockEnabled.value = json.optBoolean(KEY_CLOCK_ENABLED, true)
            editor.putBoolean(KEY_CLOCK_ENABLED, _clockEnabled.value)
        }
        if (json.has(KEY_LIVE_ENABLED)) {
            _liveEnabled.value = json.optBoolean(KEY_LIVE_ENABLED, true)
            editor.putBoolean(KEY_LIVE_ENABLED, _liveEnabled.value)
        }
        if (json.has(KEY_LIVE_TEXT)) {
            _liveText.value = json.optString(KEY_LIVE_TEXT, "مباشر").trim().take(32)
            editor.putString(KEY_LIVE_TEXT, _liveText.value)
        }
        if (json.has(KEY_SPORTS_MODE)) {
            _sportsMode.value = json.optBoolean(KEY_SPORTS_MODE, false)
            editor.putBoolean(KEY_SPORTS_MODE, _sportsMode.value)
        }
        if (json.has(KEY_LOGO_SIZE_PERCENT)) {
            _logoSizePercent.value = json.optInt(KEY_LOGO_SIZE_PERCENT, 100).coerceIn(60, 160)
            editor.putInt(KEY_LOGO_SIZE_PERCENT, _logoSizePercent.value)
        }
        if (json.has(KEY_TICKER_SIZE_PERCENT)) {
            _tickerSizePercent.value = json.optInt(KEY_TICKER_SIZE_PERCENT, 100).coerceIn(60, 160)
            editor.putInt(KEY_TICKER_SIZE_PERCENT, _tickerSizePercent.value)
        }
        if (json.has(KEY_REGION_LABEL)) {
            _regionLabel.value = json.optString(KEY_REGION_LABEL, "دمشق").trim().take(32)
            editor.putString(KEY_REGION_LABEL, _regionLabel.value)
        }

        editor.apply()
    }

    fun isIdentityVisible(context: Context): Boolean {
        initialize(context)
        return _identityEnabled.value && !_sportsMode.value
    }

    fun isIdentityEnabled(context: Context): Boolean {
        initialize(context)
        return _identityEnabled.value
    }

    fun isLogoEnabled(context: Context): Boolean {
        initialize(context)
        return _logoEnabled.value
    }

    fun isClockEnabled(context: Context): Boolean {
        initialize(context)
        return _clockEnabled.value
    }

    fun isLiveEnabled(context: Context): Boolean {
        initialize(context)
        return _liveEnabled.value
    }

    fun isTickerEnabled(context: Context): Boolean {
        initialize(context)
        return _tickerEnabled.value
    }

    fun getLiveText(context: Context): String {
        initialize(context)
        return _liveText.value
    }

    fun getLogoSizePercent(context: Context): Int {
        initialize(context)
        return _logoSizePercent.value
    }

    fun getTickerSizePercent(context: Context): Int {
        initialize(context)
        return _tickerSizePercent.value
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

    fun setRegionLabel(context: Context, value: String) {
        initialize(context)
        val cleanValue = value.trim().take(32)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_REGION_LABEL, cleanValue).apply()
        _regionLabel.value = cleanValue
    }

    fun setIdentityEnabled(context: Context, enabled: Boolean) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_IDENTITY_ENABLED, enabled).apply()
        _identityEnabled.value = enabled
    }

    fun setLogoEnabled(context: Context, enabled: Boolean) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOGO_ENABLED, enabled).apply()
        _logoEnabled.value = enabled
    }

    fun setClockEnabled(context: Context, enabled: Boolean) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_CLOCK_ENABLED, enabled).apply()
        _clockEnabled.value = enabled
    }

    fun setLiveEnabled(context: Context, enabled: Boolean) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LIVE_ENABLED, enabled).apply()
        _liveEnabled.value = enabled
    }

    fun setLiveText(context: Context, value: String) {
        initialize(context)
        val cleanValue = value.trim().take(32)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LIVE_TEXT, cleanValue).apply()
        _liveText.value = cleanValue
    }

    fun setLogoSizePercent(context: Context, value: Int) {
        initialize(context)
        val safeValue = value.coerceIn(60, 160)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_LOGO_SIZE_PERCENT, safeValue).apply()
        _logoSizePercent.value = safeValue
    }

    fun setTickerSizePercent(context: Context, value: Int) {
        initialize(context)
        val safeValue = value.coerceIn(60, 160)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_TICKER_SIZE_PERCENT, safeValue).apply()
        _tickerSizePercent.value = safeValue
    }

}
