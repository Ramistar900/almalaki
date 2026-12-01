package com.almalaki.royaltv

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.text.TextUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class RoyalTVBroadcastOverlayService : Service() {

    companion object {
        private const val TAG = "RoyalTVOverlay"

        const val ACTION_START =
            "com.almalaki.royaltv.action.START_BROADCAST_OVERLAY"

        const val ACTION_STOP =
            "com.almalaki.royaltv.action.STOP_BROADCAST_OVERLAY"

        private const val GOLD = 0xFFD4AF37.toInt()
        private const val RED = 0xFFFF3038.toInt()
        private const val TURQUOISE = 0xFF16858A.toInt()
        private const val EMERALD = 0xFF087653.toInt()
    }

    private val handler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var logoView: ImageView? = null
    private var mainRowView: LinearLayout? = null
    private var liveRowView: View? = null
    private var liveTextView: TextView? = null
    private var tickerView: TextView? = null
    private var tickerContainer: LinearLayout? = null
    private var timeView: TextView? = null
    private var liveDot: View? = null

    private val damascusTime =
        SimpleDateFormat("HH:mm", Locale("ar")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Damascus")
        }

    private val damascusDate =
        SimpleDateFormat("EEEE d/M/yyyy", Locale("ar")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Damascus")
        }

    /**
     * يكرر النص حتى يستمر شريط الأخبار بالحركة
     * حتى عندما يكون النص الأصلي قصيراً.
     */
    private fun tickerDisplayText(value: String): String {
        val clean = value.trim().ifEmpty {
            "مرحباً بكم في ROYAL TV"
        }

        return "$clean     ✦     $clean     ✦     "
    }

    /**
     * تحديث الساعة والشريط ومؤشر البث.
     */
    private val refreshRunnable = object : Runnable {
        override fun run() {
            val now = Date()
            timeView?.text = if (RoyalTVBroadcastSettings.isDateEnabled(applicationContext)) {
                "${damascusTime.format(now)}\n${damascusDate.format(now)}"
            } else {
                damascusTime.format(now)
            }

            val identityVisible =
                RoyalTVBroadcastSettings.isIdentityVisible(applicationContext)

            overlayView?.visibility =
                if (identityVisible) View.VISIBLE else View.GONE

            logoView?.visibility =
                if (identityVisible && RoyalTVBroadcastSettings.isLogoEnabled(applicationContext)) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            timeView?.visibility =
                if (identityVisible && RoyalTVBroadcastSettings.isClockEnabled(applicationContext)) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            liveRowView?.visibility =
                if (identityVisible && RoyalTVBroadcastSettings.isLiveEnabled(applicationContext)) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

            liveTextView?.text =
                RoyalTVBroadcastSettings.getLiveText(applicationContext)

            val tickerEnabled =
                identityVisible &&
                    RoyalTVBroadcastSettings.isTickerEnabled(applicationContext)

            tickerContainer?.visibility =
                if (tickerEnabled) View.VISIBLE else View.GONE

            val logoFactor =
                RoyalTVBroadcastSettings.getLogoSizePercent(applicationContext) / 100f
            val tickerFactor =
                RoyalTVBroadcastSettings.getTickerSizePercent(applicationContext) / 100f
            val logoSize = dp((72f * logoFactor).toInt().coerceAtLeast(1))
            val rowHeight = dp(maxOf(74, (72f * logoFactor).toInt()))
            logoView?.let { logo ->
                val lp = logo.layoutParams as? LinearLayout.LayoutParams
                if (lp != null && (lp.width != logoSize || lp.height != logoSize)) {
                    lp.width = logoSize
                    lp.height = logoSize
                    logo.layoutParams = lp
                }
            }
            mainRowView?.let { row ->
                val lp = row.layoutParams as? LinearLayout.LayoutParams
                if (lp != null && lp.height != rowHeight) {
                    lp.height = rowHeight
                    row.layoutParams = lp
                }
            }
            tickerView?.textSize = 14f * tickerFactor
            tickerContainer?.let { ticker ->
                val lp = ticker.layoutParams as? LinearLayout.LayoutParams
                val tickerHeight = dp((42f * tickerFactor).toInt().coerceAtLeast(1))
                if (lp != null && lp.height != tickerHeight) {
                    lp.height = tickerHeight
                    ticker.layoutParams = lp
                }
            }

            val desiredWindowHeight = dp(28 + maxOf(74, (72f * logoFactor).toInt()))
            overlayParams?.let { params ->
                if (params.height != desiredWindowHeight) {
                    params.height = desiredWindowHeight
                    try {
                        overlayView?.let { windowManager?.updateViewLayout(it, params) }
                    } catch (error: Exception) {
                        Log.w(TAG, "تعذر تحديث أبعاد الهوية العائمة", error)
                    }
                }
            }

            if (tickerEnabled) {
                val latestText = tickerDisplayText(
                    RoyalTVTickerManager.getText()
                )

                tickerView?.let { ticker ->
                    if (ticker.text.toString() != latestText) {
                        ticker.isSelected = false
                        ticker.text = latestText

                        ticker.post {
                            ticker.isSelected = true
                        }
                    }
                }
            }

            liveDot?.let { dot ->
                dot.alpha =
                    if (dot.alpha > 0.7f) 0.35f else 1f
            }

            if (overlayView != null) {
                handler.postDelayed(this, 1_000L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        RoyalTVTickerManager.initialize(applicationContext)
        RoyalTVBroadcastSettings.initialize(applicationContext)

        Log.i(TAG, "تم تجهيز الهوية العائمة")
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                removeOverlay()
                stopSelf()
            }

            ACTION_START, null -> {
                startOverlay()
            }

            else -> {
                Log.w(
                    TAG,
                    "أمر غير معروف: ${intent.action}"
                )
            }
        }

        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density)
            .toInt()
            .coerceAtLeast(1)

    /**
     * خلفية الشريط الإخباري المتدرجة.
     */
    private fun tickerBackground(): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                TURQUOISE,
                0xFF087F78.toInt(),
                EMERALD
            )
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), GOLD)
        }

    /**
     * مستطيل الساعة الشفاف بإطار ذهبي هادئ.
     */
    private fun timeBackground(): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(Color.argb(30, 8, 12, 18))
            setStroke(dp(1), 0x99D4AF37.toInt())
        }

    private fun makeText(
        value: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false
    ): TextView =
        TextView(this).apply {
            text = value
            textSize = sizeSp
            setTextColor(color)
            gravity = Gravity.CENTER
            includeFontPadding = false
            maxLines = 1
            setSingleLine(true)

            if (bold) {
                setTypeface(typeface, Typeface.BOLD)
            }
        }

    /**
     * بناء الشعار من طبقتي الشعار الموجودتين في المشروع.
     */
    private fun buildLogo(): View {
        return ImageView(this).apply {
            setImageResource(R.drawable.royal_tv_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "ROYAL TV"
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72))
            logoView = this
        }
    }
    /**
     * إنشاء الهوية العائمة أسفل التطبيقات الخارجية.
     */
    private fun buildOverlay(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(2), dp(8), dp(4))
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = true
            clipToPadding = true
        }

        // مؤشر مباشر أعلى الهوية.
        val liveRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(0, 0, dp(2), dp(2))
        }

        liveDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(RED)
            }

            layoutParams =
                LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                    marginStart = dp(5)
                }
        }

        liveRow.addView(liveDot)

        liveTextView = makeText(
            RoyalTVBroadcastSettings.getLiveText(applicationContext),
            12f,
            Color.WHITE,
            true
        )

        liveRow.addView(
            liveTextView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(20)
            )
        )

        liveRowView = liveRow

        root.addView(
            liveRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(22)
            )
        )

        // الشعار والساعة والشريط في صف واحد.
        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.TRANSPARENT)
        }

        mainRow.addView(
            buildLogo(),
            LinearLayout.LayoutParams(
                dp(72),
                dp(72)
            ).apply {
                marginEnd = dp(7)
            }
        )

        // الساعة داخل مستطيل شفاف بإطار ذهبي.
        timeView = makeText(
            "--:--",
            13f,
            GOLD,
            true
        ).apply {
            setSingleLine(false)
            maxLines = 2
            background = timeBackground()
            setPadding(dp(10), dp(3), dp(10), dp(3))
            gravity = Gravity.CENTER
        }

        mainRow.addView(
            timeView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(50)
            ).apply {
                marginEnd = dp(9)
            }
        )

        // حاوية الشريط الإخباري.
        tickerContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = tickerBackground()
            clipToOutline = true
            clipChildren = true
            clipToPadding = true
            setPadding(dp(10), 0, dp(10), 0)
        }

        // النص مكرر لتسهيل استمرار حركة الأخبار.
        tickerView = makeText(
            tickerDisplayText(
                RoyalTVTickerManager.getText()
            ),
            14f,
            Color.WHITE,
            true
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            ellipsize = TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSingleLine = true
            setHorizontallyScrolling(true)
            isFocusable = false
            isFocusableInTouchMode = false
            isSelected = true
        }

        tickerContainer?.addView(
            tickerView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )

        mainRow.addView(
            tickerContainer,
            LinearLayout.LayoutParams(
                0,
                dp(42),
                1f
            )
        )

        mainRowView = mainRow

        root.addView(
            mainRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(74)
            )
        )

        // إعادة تفعيل الحركة بعد اكتمال قياس النص.
        tickerView?.post {
            tickerView?.isSelected = false
            tickerView?.isSelected = true
        }

        return root
    }

    /**
     * إظهار الهوية فوق التطبيق الخارجي.
     */
    private fun startOverlay() {
        if (overlayView != null) return

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !Settings.canDrawOverlays(this)
        ) {
            Toast.makeText(
                this,
                "فعّل صلاحية الظهور فوق التطبيقات لـ ROYAL TV",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()
            return
        }

        val manager = windowManager ?: run {
            stopSelf()
            return
        }

        val windowType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dp(102),
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = 0
            y = 0
        }

        try {
            val view = buildOverlay()

            manager.addView(view, params)
            overlayView = view
            overlayParams = params

            handler.removeCallbacks(refreshRunnable)
            handler.post(refreshRunnable)

            Log.i(
                TAG,
                "ظهرت الهوية العائمة فوق التطبيق الخارجي"
            )
        } catch (error: Exception) {
            Log.e(
                TAG,
                "فشل إظهار الهوية العائمة",
                error
            )

            removeOverlay()

            Toast.makeText(
                this,
                "تعذر إظهار هوية ROYAL TV",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()
        }
    }

    /**
     * إزالة الهوية وإيقاف تحديثاتها.
     */
    private fun removeOverlay() {
        handler.removeCallbacks(refreshRunnable)

        val view = overlayView
        overlayView = null

        overlayParams = null
        logoView = null
        mainRowView = null
        liveRowView = null
        liveTextView = null
        tickerView = null
        tickerContainer = null
        timeView = null
        liveDot = null

        if (view != null) {
            try {
                windowManager?.removeView(view)
            } catch (error: Exception) {
                Log.w(
                    TAG,
                    "تعذر إزالة الهوية العائمة",
                    error
                )
            }
        }

        Log.i(TAG, "تمت إزالة الهوية العائمة")
    }

    override fun onDestroy() {
        removeOverlay()
        windowManager = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
