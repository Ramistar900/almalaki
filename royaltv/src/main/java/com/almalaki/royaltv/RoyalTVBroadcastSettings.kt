package com.almalaki.royaltv

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private const val KEY_DATE_ENABLED = "date_enabled"
    private const val KEY_LIVE_ENABLED = "live_enabled"
    private const val KEY_LIVE_TEXT = "live_text"
    private const val KEY_SPORTS_MODE = "sports_mode"
    private const val KEY_LOGO_SIZE_PERCENT = "logo_size_percent"
    private const val KEY_TICKER_SIZE_PERCENT = "ticker_size_percent"
    private const val KEY_TICKER_SPEED_PERCENT = "ticker_speed_percent"
    private const val KEY_TICKER_MOTION_MODE = "ticker_motion_mode"
    private const val KEY_LOGO_MOTION_MODE = "logo_motion_mode"
    private val validLogoMotionModes = setOf("none", "shine", "glow", "flip", "reveal")
    private const val KEY_BAR_STYLE = "bar_style"
    private const val KEY_TIMEZONE_ID = "timezone_id"

    /** رموز الدول لأشهر المناطق الزمنية، لاستخراج اسم الدولة تلقائيًا من موقع الجهاز. */
    private val countryCodeByZone = mapOf(
        "Asia/Damascus" to "SY", "Asia/Riyadh" to "SA", "Asia/Mecca" to "SA", "Asia/Aden" to "YE",
        "Europe/Istanbul" to "TR", "Africa/Cairo" to "EG", "Asia/Beirut" to "LB", "Asia/Amman" to "JO",
        "Asia/Baghdad" to "IQ", "Asia/Dubai" to "AE", "Asia/Kuwait" to "KW", "Asia/Qatar" to "QA",
        "Asia/Bahrain" to "BH", "Asia/Muscat" to "OM", "Africa/Tripoli" to "LY", "Africa/Tunis" to "TN",
        "Africa/Algiers" to "DZ", "Africa/Casablanca" to "MA", "Europe/London" to "GB", "Europe/Berlin" to "DE",
        "Europe/Paris" to "FR", "America/New_York" to "US", "Asia/Kolkata" to "IN", "Asia/Karachi" to "PK"
    )
    private val validBarStyles = setOf("identity", "gold")

    private val _identityEnabled = MutableStateFlow(true)
    val identityEnabled: StateFlow<Boolean> = _identityEnabled.asStateFlow()

    private val _logoEnabled = MutableStateFlow(true)
    val logoEnabled: StateFlow<Boolean> = _logoEnabled.asStateFlow()

    private val _tickerEnabled = MutableStateFlow(true)
    val tickerEnabled: StateFlow<Boolean> = _tickerEnabled.asStateFlow()

    private val _clockEnabled = MutableStateFlow(true)
    val clockEnabled: StateFlow<Boolean> = _clockEnabled.asStateFlow()

    private val _dateEnabled = MutableStateFlow(true)
    val dateEnabled: StateFlow<Boolean> = _dateEnabled.asStateFlow()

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

    private val _tickerSpeedPercent = MutableStateFlow(100)
    val tickerSpeedPercent: StateFlow<Int> = _tickerSpeedPercent.asStateFlow()

    private val _tickerMotionMode = MutableStateFlow("vertical")
    val tickerMotionMode: StateFlow<String> = _tickerMotionMode.asStateFlow()

    private val _timeZoneId = MutableStateFlow(deviceTimeZoneId())
    val timeZoneId: StateFlow<String> = _timeZoneId.asStateFlow()

    private val _barStyle = MutableStateFlow("identity")
    val barStyle: StateFlow<String> = _barStyle.asStateFlow()

    private val _logoMotionMode = MutableStateFlow("none")
    val logoMotionMode: StateFlow<String> = _logoMotionMode.asStateFlow()

    private val _logoUri = MutableStateFlow<String?>(null)
    val logoUri: StateFlow<String?> = _logoUri.asStateFlow()

    private val _regionLabel = MutableStateFlow(autoRegionLabel())
    val regionLabel: StateFlow<String> = _regionLabel.asStateFlow()

    @Volatile
    private var initialized = false

    fun reload(context: Context) {
        initialized = false
        initialize(context)
    }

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
            _dateEnabled.value = prefs.getBoolean(KEY_DATE_ENABLED, true)
            _liveEnabled.value = prefs.getBoolean(KEY_LIVE_ENABLED, true)
            _liveText.value = prefs.getString(KEY_LIVE_TEXT, "مباشر") ?: "مباشر"
            _sportsMode.value = prefs.getBoolean(KEY_SPORTS_MODE, false)
            _logoSizePercent.value = prefs.getInt(KEY_LOGO_SIZE_PERCENT, 100).coerceIn(60, 160)
            _tickerSizePercent.value = prefs.getInt(KEY_TICKER_SIZE_PERCENT, 100).coerceIn(60, 160)
            _tickerSpeedPercent.value = prefs.getInt(KEY_TICKER_SPEED_PERCENT, 100).coerceIn(50, 200)
            _tickerMotionMode.value = prefs.getString(KEY_TICKER_MOTION_MODE, "vertical")
                ?.takeIf { it == "horizontal" || it == "vertical" } ?: "vertical"
            _logoMotionMode.value = prefs.getString(KEY_LOGO_MOTION_MODE, "none")
                ?.takeIf { it in validLogoMotionModes } ?: "none"
            _timeZoneId.value = prefs.getString(KEY_TIMEZONE_ID, null)
                ?.takeIf { isValidTimeZoneId(it) } ?: deviceTimeZoneId()
            _barStyle.value = prefs.getString(KEY_BAR_STYLE, "identity")
                ?.takeIf { it in validBarStyles } ?: "identity"
            _logoUri.value = prefs.getString(KEY_LOGO_URI, null)
            _regionLabel.value = prefs.getString(KEY_REGION_LABEL, null)?.takeIf { it.isNotBlank() } ?: autoRegionLabel()
            initialized = true
        }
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

    fun getTickerSpeedPercent(context: Context): Int {
        initialize(context)
        return _tickerSpeedPercent.value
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
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (cleanValue.isEmpty() || cleanValue == autoRegionLabel()) {
            prefs.edit().remove(KEY_REGION_LABEL).apply()
            _regionLabel.value = autoRegionLabel()
            return
        }
        prefs.edit().putString(KEY_REGION_LABEL, cleanValue).apply()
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

    fun isDateEnabled(context: Context): Boolean {
        initialize(context)
        return _dateEnabled.value
    }

    fun setDateEnabled(context: Context, enabled: Boolean) {
        initialize(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DATE_ENABLED, enabled).apply()
        _dateEnabled.value = enabled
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

    fun setTickerMotionMode(context: Context, mode: String) {
        initialize(context)
        val safeMode = if (mode == "horizontal") "horizontal" else "vertical"
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TICKER_MOTION_MODE, safeMode).apply()
        _tickerMotionMode.value = safeMode
    }

    fun isValidTimeZoneId(id: String): Boolean =
        id.isNotBlank() && java.util.TimeZone.getAvailableIDs().contains(id)

    /** المنطقة الزمنية لموقع الجهاز، وهي الافتراضي عندما لا يكتب المستخدم شيئًا. */
    fun deviceTimeZoneId(): String = java.util.TimeZone.getDefault().id

    /** اسم الدولة بالعربية حسب موقع الجهاز، ويُستخدم عندما لا يكتب المستخدم اسمًا. */
    fun autoRegionLabel(): String {
        val zone = deviceTimeZoneId()
        val code = countryCodeByZone[zone]
        val country = code?.let { java.util.Locale("", it).getDisplayCountry(java.util.Locale("ar")) }
        return if (!country.isNullOrBlank()) country else zone.substringAfterLast('/').replace('_', ' ')
    }

    /** المنطقة الزمنية الحالية للساعة والتاريخ: الاختيار اليدوي إن وُجد، وإلا توقيت الجهاز. */
    fun currentTimeZone(): java.util.TimeZone =
        java.util.TimeZone.getTimeZone(_timeZoneId.value.takeIf { isValidTimeZoneId(it) } ?: deviceTimeZoneId())

    /**
     * يحفظ المنطقة الزمنية. الحقل الفارغ أو الذي يطابق توقيت الجهاز يعيد التوقيت التلقائي.
     * يعيد false إن كان الاسم غير معروف.
     */
    fun setTimeZoneId(context: Context, id: String): Boolean {
        initialize(context)
        val cleanId = id.trim()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (cleanId.isEmpty() || cleanId == deviceTimeZoneId()) {
            prefs.edit().remove(KEY_TIMEZONE_ID).apply()
            _timeZoneId.value = deviceTimeZoneId()
            return true
        }
        if (!isValidTimeZoneId(cleanId)) return false
        prefs.edit().putString(KEY_TIMEZONE_ID, cleanId).apply()
        _timeZoneId.value = cleanId
        return true
    }

    fun setBarStyle(context: Context, style: String) {
        initialize(context)
        val safeStyle = if (style in validBarStyles) style else "identity"
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BAR_STYLE, safeStyle).apply()
        _barStyle.value = safeStyle
    }

    fun setLogoMotionMode(context: Context, mode: String) {
        initialize(context)
        val safeMode = if (mode in validLogoMotionModes) mode else "none"
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LOGO_MOTION_MODE, safeMode).apply()
        _logoMotionMode.value = safeMode
    }

    /** سرعة الشريط الإخباري بالنسبة المئوية: 100% هي السرعة الافتراضية. */
    fun setTickerSpeedPercent(context: Context, value: Int) {
        initialize(context)
        val safeValue = value.coerceIn(50, 200)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_TICKER_SPEED_PERCENT, safeValue).apply()
        _tickerSpeedPercent.value = safeValue
    }

    fun setTickerSizePercent(context: Context, value: Int) {
        initialize(context)
        val safeValue = value.coerceIn(60, 160)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_TICKER_SIZE_PERCENT, safeValue).apply()
        _tickerSizePercent.value = safeValue
    }

}
