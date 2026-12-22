package com.almalaki.royaltv

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Единственный Android Views renderer для broadcast identity.
 * Используется и внутри ROYAL TV, и системной overlay-службой.
 */
class RoyalTVBroadcastIdentityView(context: Context) : LinearLayout(context) {
    private val logo = ImageView(context)
    private val clockColumn = LinearLayout(context)
    private val time = makeText("--:--", 13f, Color.WHITE, true)
    private val date = makeText("", 8f, 0xFFF9F295.toInt())
    private val region = makeText("", 9f, 0xFFF9F295.toInt())
    private val liveRow = LinearLayout(context)
    private val liveDot = View(context)
    private val liveText = makeText("مباشر", 10f, Color.WHITE, true)
    private val ticker = makeText("", 12f, 0xFFF9F295.toInt(), true)
    private val tickerBox = LinearLayout(context)

    private var lastTickerText: String? = null
    private var lastTickerLogoUri: String? = null
    private var tickerMessages: List<String> = listOf("مرحباً بكم في ROYAL TV")
    private var tickerMessageIndex: Int = 0

    private var logoAnimator: android.animation.Animator? = null
    private var appliedLogoMotion: String? = null

    private fun showTickerMessage() {
        val horizontal = RoyalTVBroadcastSettings.tickerMotionMode.value == "horizontal"
        val message = if (horizontal) {
            // اجمع الرسائل كلها في مسار واحد لتتحرك بالتتابع دون تبديل زمني.
            val sequence = tickerMessages.joinToString("       ✦       ")
            val first = tickerMessages.firstOrNull() ?: "مرحباً بكم في ROYAL TV"
            "$sequence       ✦       $first"
        } else {
            tickerMessages.getOrElse(tickerMessageIndex) {
                tickerMessages.firstOrNull() ?: "مرحباً بكم في ROYAL TV"
            }
        }
        ticker.text = buildTickerText(message, RoyalTVBroadcastSettings.logoUri.value)
        ticker.isSelected = horizontal
    }

    private val clockHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            if (isAttachedToWindow) {
                refresh()
                applyLogoMotion(RoyalTVBroadcastSettings.logoMotionMode.value)
                clockHandler.postDelayed(this, 1_000L)
            }
        }
    }

    private val tickerCycle = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow || tickerBox.visibility != View.VISIBLE) {
                if (isAttachedToWindow) clockHandler.postDelayed(this, 500L)
                return
            }

            val horizontal = RoyalTVBroadcastSettings.tickerMotionMode.value == "horizontal"
            ticker.animate().cancel()
            if (horizontal) {
                // الحركة الأفقية تمرر تسلسل الرسائل كاملاً؛ لا يوجد تبديل كل 10 ثوانٍ.
                ticker.translationY = 0f
                ticker.isSelected = true
                // نراقب تغيير وضع الحركة فقط، ولا نعيد ضبط النص أو موضعه.
                clockHandler.postDelayed(this, 500L)
            } else {
                // الوضع العمودي: تدخل الرسالة من الأسفل وتخرج من الأعلى.
                ticker.isSelected = false
                val travel = tickerBox.height.coerceAtLeast(dp(24)).toFloat()
                ticker.translationY = travel
                ticker.animate()
                    .translationY(0f)
                    .setDuration(500L)
                    .withEndAction {
                        clockHandler.postDelayed({
                            if (!isAttachedToWindow || tickerBox.visibility != View.VISIBLE ||
                                RoyalTVBroadcastSettings.tickerMotionMode.value != "vertical") {
                                ticker.translationY = travel
                                clockHandler.postDelayed(this, 250L)
                            } else {
                                ticker.animate()
                                    .translationY(-travel)
                                    .setDuration(500L)
                                    .withEndAction {
                                        tickerMessageIndex = (tickerMessageIndex + 1) % tickerMessages.size.coerceAtLeast(1)
                                        showTickerMessage()
                                        ticker.translationY = travel
                                        clockHandler.postDelayed(this, 250L)
                                    }
                                    .start()
                            }
                        }, 10_000L)
                    }
                    .start()
            }
        }
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.BOTTOM
        setPadding(dp(8), dp(2), dp(8), dp(5))
        setBackgroundColor(Color.TRANSPARENT)
        // Allow the broadcast logo to grow beyond the ticker row without being cropped.
        clipChildren = false
        clipToPadding = false

        liveRow.orientation = HORIZONTAL
        liveRow.gravity = Gravity.CENTER_VERTICAL or Gravity.END
        val dot = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFFFF3030.toInt())
        }
        liveDot.background = dot
        addSafely(liveRow, liveDot, LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(5) })
        addSafely(liveRow, liveText, LayoutParams(LayoutParams.WRAP_CONTENT, dp(20)))
        val main = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        logo.scaleType = ImageView.ScaleType.FIT_CENTER
        addSafely(main, logo, LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(6) })

        clockColumn.orientation = VERTICAL
        clockColumn.gravity = Gravity.CENTER
        clockColumn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(Color.argb(30, 8, 12, 18))
            setStroke(dp(1), 0xFFD4AF37.toInt())
        }
        clockColumn.setPadding(dp(4), dp(2), dp(4), dp(2))
        addSafely(clockColumn, time)
        addSafely(clockColumn, date)
        addSafely(clockColumn, region)
        addSafely(main, clockColumn, LayoutParams(LayoutParams.WRAP_CONTENT, dp(42)).apply { marginEnd = dp(7) })

        val right = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        addSafely(right, liveRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(20)))
        tickerBox.orientation = HORIZONTAL
        tickerBox.gravity = Gravity.CENTER_VERTICAL
        tickerBox.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(0xFF153536.toInt())
            setStroke(dp(1), 0xFFD4AF37.toInt())
        }
        tickerBox.setPadding(dp(8), 0, dp(8), 0)
        tickerBox.clipChildren = true
        tickerBox.clipToPadding = true
        ticker.ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
        ticker.isSingleLine = true
        ticker.setHorizontallyScrolling(true)
        ticker.isSelected = true
        ticker.clipToOutline = true
        addSafely(tickerBox, ticker, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addSafely(right, tickerBox, LayoutParams(LayoutParams.MATCH_PARENT, dp(24)))
        addSafely(main, right, LayoutParams(0, dp(48), 1f))
        addSafely(this, main, LayoutParams(LayoutParams.MATCH_PARENT, dp(50)))
        refresh()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        clockHandler.removeCallbacks(clockTick)
        clockHandler.removeCallbacks(tickerCycle)
        clockHandler.post(clockTick)
        clockHandler.post(tickerCycle)
    }

    override fun onDetachedFromWindow() {
        clockHandler.removeCallbacks(clockTick)
        clockHandler.removeCallbacks(tickerCycle)
        ticker.animate().cancel()
        logoAnimator?.cancel()
        logoAnimator = null
        appliedLogoMotion = null
        super.onDetachedFromWindow()
    }

    /** Detach a reusable child before attaching it to avoid "already has a parent" crashes. */
    private fun applyLogoMotion(mode: String) {
        if (mode == appliedLogoMotion) return
        appliedLogoMotion = mode
        logoAnimator?.cancel()
        logoAnimator = null
        logo.scaleX = 1f
        logo.scaleY = 1f
        logo.rotation = 0f
        logo.alpha = 1f
        logo.translationY = 0f
        val animators: List<android.animation.ObjectAnimator> = when (mode) {
            "pulse" -> listOf(
                android.animation.ObjectAnimator.ofFloat(logo, "scaleX", 1f, 1.12f),
                android.animation.ObjectAnimator.ofFloat(logo, "scaleY", 1f, 1.12f)
            )
            "fade" -> listOf(android.animation.ObjectAnimator.ofFloat(logo, "alpha", 1f, 0.35f))
            "spin" -> listOf(android.animation.ObjectAnimator.ofFloat(logo, "rotation", 0f, 360f))
            "float" -> listOf(android.animation.ObjectAnimator.ofFloat(logo, "translationY", 0f, -dp(6).toFloat()))
            "bounce" -> listOf(android.animation.ObjectAnimator.ofFloat(logo, "translationY", 0f, -dp(10).toFloat()))
            "swing" -> listOf(android.animation.ObjectAnimator.ofFloat(logo, "rotation", -8f, 8f))
            else -> emptyList()
        }
        if (animators.isEmpty()) return
        animators.forEach { animator ->
            animator.repeatCount = android.animation.ValueAnimator.INFINITE
            if (mode == "spin") {
                animator.duration = 6000L
                animator.repeatMode = android.animation.ValueAnimator.RESTART
                animator.interpolator = android.view.animation.LinearInterpolator()
            } else {
                animator.duration = if (mode == "fade") 1200L else 900L
                animator.repeatMode = android.animation.ValueAnimator.REVERSE
                animator.interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            }
        }
        val set = android.animation.AnimatorSet()
        set.playTogether(animators)
        set.start()
        logoAnimator = set
    }

    private fun addSafely(parent: ViewGroup, child: View, params: ViewGroup.LayoutParams? = null) {
        (child.parent as? ViewGroup)?.removeView(child)
        if (params == null) parent.addView(child) else parent.addView(child, params)
    }

    private fun makeText(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(context).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            includeFontPadding = false
            maxLines = 1
            setSingleLine(true)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    /**
     * يحوّل الرمز & إلى الشعار المختار حاليًا، وليس إلى صورة ثابتة.
     * يعاد بناء النص عند تغيير الشعار حتى يظهر الاختيار الجديد مباشرة.
     */
    private fun buildTickerText(value: String, logoUri: String?): CharSequence {
        val selectedLogo: Drawable? = if (!logoUri.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(logoUri))?.use {
                    Drawable.createFromStream(it, null)
                }
            }.getOrNull()
        } else {
            null
        }
        val logoDrawable = (selectedLogo ?: context.getDrawable(R.drawable.royal_tv_logo))
            ?.mutate()
        val builder = SpannableStringBuilder()
        val parts = value.split('&')
        parts.forEachIndexed { index, part ->
            builder.append(part)
            if (index < parts.lastIndex) {
                builder.append("  ")
                val start = builder.length
                builder.append('\uFFFC')
                builder.append("  ")
                if (logoDrawable != null) {
                    val inlineLogo = logoDrawable.constantState?.newDrawable()?.mutate()
                        ?: logoDrawable.mutate()
                    val size = dp(20)
                    inlineLogo.setBounds(0, 0, size, size)
                    builder.setSpan(
                        ImageSpan(inlineLogo, ImageSpan.ALIGN_CENTER),
                        start,
                        start + 1,
                        SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        }
        return builder
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    fun refresh(news: String = RoyalTVTickerManager.getText()) {
        RoyalTVBroadcastSettings.initialize(context)
        val visible = RoyalTVBroadcastSettings.isIdentityVisible(context)
        visibility = if (visible) View.VISIBLE else View.GONE
        logo.visibility = if (RoyalTVBroadcastSettings.isLogoEnabled(context)) View.VISIBLE else View.GONE
        clockColumn.visibility = if (RoyalTVBroadcastSettings.isClockEnabled(context)) View.VISIBLE else View.GONE
        date.visibility = if (RoyalTVBroadcastSettings.isDateEnabled(context)) View.VISIBLE else View.GONE
        liveRow.visibility = if (RoyalTVBroadcastSettings.isLiveEnabled(context)) View.VISIBLE else View.GONE
        tickerBox.visibility = if (RoyalTVBroadcastSettings.isTickerEnabled(context)) View.VISIBLE else View.GONE
        liveText.text = RoyalTVBroadcastSettings.getLiveText(context)
        region.text = RoyalTVBroadcastSettings.regionLabel.value
        val now = Date()
        time.text = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = RoyalTVBroadcastSettings.currentTimeZone()
        }.format(now)
        date.text = royalLatinDigits(SimpleDateFormat("EEEE d/M/yyyy", Locale("ar")).apply {
            timeZone = RoyalTVBroadcastSettings.currentTimeZone()
        }.format(now))

        val custom = RoyalTVBroadcastSettings.logoUri.value
        if (!custom.isNullOrBlank()) {
            runCatching { logo.setImageURI(Uri.parse(custom)) }
        } else {
            logo.setImageResource(R.drawable.royal_tv_logo)
        }
        if (logo.drawable == null) logo.setImageResource(R.drawable.royal_tv_logo)
        val logoSize = (48f * RoyalTVBroadcastSettings.getLogoSizePercent(context) / 100f).toInt().coerceAtLeast(24)
        logo.layoutParams = (logo.layoutParams as? LayoutParams)?.apply {
            width = dp(logoSize); height = dp(logoSize)
        } ?: LayoutParams(dp(logoSize), dp(logoSize))
        // Match the identity row height to the configured logo size; never crop half of the logo.
        (getChildAt(0) as? LinearLayout)?.let { mainRow ->
            mainRow.layoutParams = mainRow.layoutParams.apply {
                height = dp(maxOf(50, logoSize))
            }
            mainRow.requestLayout()
        }
        ticker.textSize = 12f * RoyalTVBroadcastSettings.getTickerSizePercent(context) / 100f
        val clean = news.trim().ifEmpty { "مرحباً بكم في ROYAL TV" }
        val logoUri = RoyalTVBroadcastSettings.logoUri.value
        if (lastTickerText != clean) {
            tickerMessages = clean.lines().map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf("مرحباً بكم في ROYAL TV") }
            tickerMessageIndex = 0
            lastTickerText = clean
            showTickerMessage()
        } else if (lastTickerLogoUri != logoUri) {
            showTickerMessage()
        }
        lastTickerLogoUri = logoUri
        liveDot.alpha = if (liveDot.alpha > 0.7f) 0.35f else 1f
    }
}
