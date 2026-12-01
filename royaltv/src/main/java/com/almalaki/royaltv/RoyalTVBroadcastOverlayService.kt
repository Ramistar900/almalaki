package com.almalaki.royaltv

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView

/**
 * Keeps the system-overlay service responsible for showing the identity
 * above external applications. The visual itself is the exact same
 * RoyalTVBroadcastIdentity composable used inside ROYAL TV.
 */
class RoyalTVBroadcastOverlayService : Service() {

    companion object {
        private const val TAG = "RoyalTVOverlay"

        const val ACTION_START =
            "com.almalaki.royaltv.action.START_BROADCAST_OVERLAY"

        const val ACTION_STOP =
            "com.almalaki.royaltv.action.STOP_BROADCAST_OVERLAY"
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        RoyalTVTickerManager.initialize(applicationContext)
        RoyalTVBroadcastSettings.initialize(applicationContext)
        Log.i(TAG, "تم تجهيز خدمة الهوية العائمة الموحدة")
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

            ACTION_START, null -> startOverlay()

            else -> Log.w(TAG, "أمر غير معروف: ${intent.action}")
        }
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt().coerceAtLeast(1)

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
            dp(124),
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
            val sharedIdentityView = ComposeView(this).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setContent {
                    RoyalTVBroadcastIdentity()
                }
            }

            manager.addView(sharedIdentityView, params)
            overlayView = sharedIdentityView

            Log.i(TAG, "ظهرت الهوية الموحدة فوق التطبيق الخارجي")
        } catch (error: Exception) {
            Log.e(TAG, "فشل إظهار الهوية العائمة", error)
            removeOverlay()
            Toast.makeText(
                this,
                "تعذر إظهار هوية ROYAL TV",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
        }
    }

    private fun removeOverlay() {
        val view = overlayView
        overlayView = null

        if (view != null) {
            try {
                windowManager?.removeView(view)
            } catch (error: Exception) {
                Log.w(TAG, "تعذر إزالة الهوية العائمة", error)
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
