package com.almalaki.royaltv

import androidx.compose.ui.unit.Dp

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.aspectRatio

import androidx.compose.material3.Icon

import androidx.compose.material.icons.filled.Pause

import androidx.compose.material.icons.filled.VolumeUp

import androidx.compose.material.icons.Icons

import com.almalaki.royalsounds.RoyalUiSound
import com.almalaki.royalsounds.RoyalUiSounds

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.ImageView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.util.Log
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import kotlin.math.sin


private val RoyalBlue: Color get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFDDEBF0) else Color(0xFF123B43)
private val RoyalGold: Color get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF8A6500) else Color(0xFFD4AF37)
private val RoyalEmerald = Color(0xFF087653)
private val RoyalTurquoise = Color(0xFF16858A)
private val RoyalBurgundy = Color(0xFF54245F)
private val RoyalPearl: Color get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF1B2930) else Color(0xFFF0E9F5)
private val RoyalCharcoal: Color get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFE9EEF1) else Color(0xFF17191F)
private val RoyalRed = Color(0xFFFF3038)
private val RoyalBlack: Color get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFF7F9FB) else Color(0xFF050609)

private data class RoyalDemoProduct(
    val name: String,
    val description: String,
    val accent: Color
)

/*
 * بيانات تجريبية فقط.
 * تُستبدل لاحقًا بصور المنتجات الحقيقية من تطبيق الملكي.
 */
private val demoProducts = listOf(
    RoyalDemoProduct(
        "مشروب Royal",
        "جديدنا من الملكي",
        RoyalGold
    ),
    RoyalDemoProduct(
        "قهوة فاخرة",
        "جودة فاخرة",
        RoyalEmerald
    ),
    RoyalDemoProduct(
        "حلوى اليوم",
        "طعم يستحق التجربة",
        RoyalBurgundy
    )
)

class RoyalTVMainActivity : ComponentActivity() {

    private val sleepTimerHandler = Handler(Looper.getMainLooper())
    private var sleepTimerEndAt: Long = 0L
    private val sleepTimerRunnable = Runnable {
        if (sleepTimerEndAt > 0L && System.currentTimeMillis() >= sleepTimerEndAt) {
            getSharedPreferences("royal_tv_options", MODE_PRIVATE).edit()
                .remove("sleep_timer_end_at").apply()
            sleepTimerEndAt = 0L
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            stopService(Intent(this, RoyalTVMusicPlaybackService::class.java))
            stopService(Intent(this, RoyalTVBroadcastOverlayService::class.java))
            stopService(Intent(this, RoyalTVHomeScreenCaptureService::class.java))
            Toast.makeText(this, "انتهى مؤقت النوم، تم إيقاف خدمات ROYAL TV وإغلاق التطبيق", Toast.LENGTH_LONG).show()
            finishAndRemoveTask()
        }
    }

    fun scheduleSleepTimer(minutes: Long) {
        sleepTimerHandler.removeCallbacks(sleepTimerRunnable)
        sleepTimerEndAt = System.currentTimeMillis() + minutes.coerceIn(1L, 1440L) * 60_000L
        getSharedPreferences("royal_tv_options", MODE_PRIVATE).edit()
            .putLong("sleep_timer_end_at", sleepTimerEndAt).apply()
        sleepTimerHandler.postDelayed(
            sleepTimerRunnable,
            (sleepTimerEndAt - System.currentTimeMillis()).coerceAtLeast(0L)
        )
    }

    fun cancelSleepTimer() {
        sleepTimerHandler.removeCallbacks(sleepTimerRunnable)
        sleepTimerEndAt = 0L
        getSharedPreferences("royal_tv_options", MODE_PRIVATE).edit()
            .remove("sleep_timer_end_at").apply()
    }

    private fun restoreSleepTimer() {
        val savedEnd = getSharedPreferences("royal_tv_options", MODE_PRIVATE)
            .getLong("sleep_timer_end_at", 0L)
        if (savedEnd > System.currentTimeMillis()) {
            sleepTimerEndAt = savedEnd
            sleepTimerHandler.postDelayed(sleepTimerRunnable, savedEnd - System.currentTimeMillis())
        } else if (savedEnd > 0L) {
            sleepTimerEndAt = savedEnd
            sleepTimerRunnable.run()
        }
    }

    private val remoteExitRequested =
        androidx.compose.runtime.mutableStateOf(false)

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_UP,
                android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT ->
                    RoyalUiSounds.play(RoyalUiSound.NAV_TV_FOCUS)
                android.view.KeyEvent.KEYCODE_ESCAPE,
                android.view.KeyEvent.KEYCODE_BUTTON_B,
                android.view.KeyEvent.KEYCODE_BACK ->
                    RoyalUiSounds.play(RoyalUiSound.NAV_BACK)
            }
        }
        if (
            event.action == android.view.KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0 &&
            event.keyCode in setOf(
                android.view.KeyEvent.KEYCODE_ESCAPE,
                android.view.KeyEvent.KEYCODE_BUTTON_B
            )
        ) {
            remoteExitRequested.value = true
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RoyalTVAppearanceSettings.initialize(applicationContext)
        restoreSleepTimer()
        RoyalUiSounds.initialize(applicationContext, setOf(
            RoyalUiSound.NAV_TV_FOCUS,
            RoyalUiSound.NAV_BACK,
            RoyalUiSound.MEDIA_SEEK,
            RoyalUiSound.MEDIA_PREV,
            RoyalUiSound.MEDIA_NEXT,
            RoyalUiSound.MEDIA_PLAY,
            RoyalUiSound.MEDIA_PAUSE,
            RoyalUiSound.SELECT_TOGGLE_OFF,
            RoyalUiSound.SELECT_TOGGLE_ON,
            RoyalUiSound.NAV_SELECT,
            RoyalUiSound.ACTION_REMOVE,
            RoyalUiSound.ACTION_FAVORITE,
            RoyalUiSound.MEDIA_STOP,
            RoyalUiSound.MEDIA_FULLSCREEN_ENTER,
            RoyalUiSound.MEDIA_FULLSCREEN_EXIT
        ))
        val uiSoundPreferences = getSharedPreferences("royal_ui_sounds", MODE_PRIVATE)
        if (!uiSoundPreferences.contains("volume")) {
            RoyalUiSounds.setVolume(this, 0.18f)
        }
        
                RoyalTVUpdateChecker.check(this)
                
        val royalTvDisplayId =
            RoyalTVDeviceIdentity.getDeviceId(applicationContext)

        RoyalTVTickerManager.initialize(applicationContext)

        val onRoyalTVCommand: (RoyalTVCommand) -> Unit = { command ->
            Log.i(
                "RoyalTVMainActivity",
                "تم استقبال أمر ROYAL TV: ${command.type}"
            )

            val tickerHandled = RoyalTVTickerReceiver.receive(
                applicationContext,
                command
            )

            if (!tickerHandled) {
                RoyalTVDisplayStateManager.executeCommand(command)
            }

            runOnUiThread {
                Toast.makeText(
                    this,
                    "وصل أمر ROYAL TV: ${command.type}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val projectionManager =
            getSystemService(MEDIA_PROJECTION_SERVICE)
                as MediaProjectionManager

        val screenCapturePermissionLauncher =
            registerForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val permissionData = result.data

                if (
                    result.resultCode == android.app.Activity.RESULT_OK &&
                    permissionData != null
                ) {
                    val captureIntent = Intent(
                        this,
                        RoyalTVHomeScreenCaptureService::class.java
                    ).apply {
                        action =
                            RoyalTVHomeScreenCaptureService.ACTION_START

                        putExtra(
                            RoyalTVHomeScreenCaptureService.EXTRA_RESULT_CODE,
                            result.resultCode
                        )

                        putExtra(
                            RoyalTVHomeScreenCaptureService.EXTRA_RESULT_DATA,
                            permissionData
                        )

                        putExtra(
                            RoyalTVHomeScreenCaptureService.EXTRA_RECEIVER_HOST,
                            getSharedPreferences("royal_tv_options", MODE_PRIVATE)
                                .getString("last_receiver_host", "").orEmpty()
                        )
                        putExtra(
                            RoyalTVHomeScreenCaptureService.EXTRA_RECEIVER_PORT,
                            39872
                        )
                    }

                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(captureIntent)
                        } else {
                            startService(captureIntent)
                        }

                        Toast.makeText(
                            this,
                            "بدأ تجهيز بث الشاشة إلى شاشة ROYAL TV",
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (error: Exception) {
                        Toast.makeText(
                            this,
                            "تعذر بدء التقاط الشاشة",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    Toast.makeText(
                        this,
                        "تم إلغاء إذن مشاركة الشاشة",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

        window.statusBarColor =
            android.graphics.Color.rgb(8, 12, 18)

        window.navigationBarColor =
            android.graphics.Color.rgb(8, 12, 18)

        setContent {
            var deviceRegistered by remember {
                mutableStateOf(
                    RoyalTVDeviceAuthManager.hasSession(applicationContext) ||
                        RoyalTVPeerPairing.isSecondary(applicationContext)
                )
            }

            MaterialTheme {
                LaunchedEffect(deviceRegistered) {
                        if (
                            RoyalTVDeviceAuthManager.hasSession(applicationContext) &&
                            !RoyalTVPeerPairing.isSecondary(applicationContext)
                        ) {
                            RoyalTVRealtime.start(
                                context = applicationContext,
                                deviceId = royalTvDisplayId,
                                onCommand = onRoyalTVCommand,
                                onAuthenticationInvalid = {
                                    runOnUiThread {
                                        RoyalTVRealtime.stop()
                                        deviceRegistered = false
                                    }
                                }
                            )
                        }
                    }

                    RoyalTVChannelScreen(
                        storeActivated = deviceRegistered,
                        onActivateStore = { code -> RoyalTVDeviceAuthManager.redeemActivationCode(applicationContext, code) },
                        onStoreActivated = { deviceRegistered = true },
                        onRequestOwnerActivation = {},
                        
                        onPairingInvalid = {
                            RoyalTVRealtime.stop()
                            RoyalTVPeerPairing.stopPrimary()
                            RoyalTVPeerTransport.stopSecondary()
                            RoyalTVPeerStore(applicationContext).use { it.clearAllPeers() }
                            RoyalTVStoreSync.clearPeerSnapshot(applicationContext)
                            RoyalTVDeviceAuthManager.clearSession(applicationContext)
                            deviceRegistered = false
                        },
                        onStartSleepTimer = { minutes -> scheduleSleepTimer(minutes) },
                        onCancelSleepTimer = { cancelSleepTimer() },
                        remoteExitRequested = remoteExitRequested.value,
                        onRemoteExitHandled = {
                            remoteExitRequested.value = false
                        },
                        onRequestHomeScreenBroadcast = {
                            val receiverHost = getSharedPreferences(
                                "royal_tv_options",
                                MODE_PRIVATE
                            ).getString("last_receiver_host", null)
                            if (receiverHost.isNullOrBlank()) {
                                Toast.makeText(
                                    this,
                                    "اتصل أولاً بشاشة ROYAL TV من إدارة الشاشات، واجعل شاشة الاستقبال جاهزة على بث الملكي.",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                screenCapturePermissionLauncher.launch(
                                    projectionManager.createScreenCaptureIntent()
                                )
                            }
                        }
                    )

            }
        }

    }

    override fun onDestroy() {
        RoyalTVPeerPairing.stopPrimary()
        RoyalTVPeerTransport.stopSecondary()
        RoyalUiSounds.release()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        window.navigationBarColor = android.graphics.Color.TRANSPARENT

        // الهوية العائمة تبقى ظاهرة عند فتح قسم التطبيقات، ولا تُوقف عند الرجوع إليه.
        if (!RoyalTVOverlayPolicy.appsSectionWantsOverlay) {
            val stopOverlayIntent = Intent(
                this,
                RoyalTVBroadcastOverlayService::class.java
            ).apply {
                action = RoyalTVBroadcastOverlayService.ACTION_STOP
            }
            startService(stopOverlayIntent)
        }
    }
}

@Composable
private fun RoyalTVChannelScreen(
    storeActivated: Boolean,
    onActivateStore: suspend (String) -> Unit,
    onStoreActivated: () -> Unit,
    onPairingInvalid: () -> Unit,
    onRequestOwnerActivation: () -> Unit,
    onRequestHomeScreenBroadcast: () -> Unit,
    onStartSleepTimer: (Long) -> Unit,
    onCancelSleepTimer: () -> Unit,
    remoteExitRequested: Boolean,
    onRemoteExitHandled: () -> Unit
) {
        val context = LocalContext.current
    var storeSnapshot by remember { mutableStateOf<RoyalTVStoreSnapshot?>(null) }
    var lastPushedSnapshot by remember { mutableStateOf<RoyalTVStoreSnapshot?>(null) }
    var lastPushedPeerIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var storeSyncError by remember { mutableStateOf<String?>(null) }
    var showStoreDashboard by remember { mutableStateOf(false) }
    var showOrdersOverlay by remember { mutableStateOf(false) }
    var showStoreActivationDialog by remember { mutableStateOf(false) }
    var pendingOnlineOrderAlerts by remember { mutableStateOf<List<RoyalTVStoreOrder>>(emptyList()) }
    var lastPeerOrderSoundId by remember { mutableStateOf<String?>(null) }
    val barStyle by RoyalTVBroadcastSettings.barStyle.collectAsState()
    val peerMessages by RoyalTVPeerTransport.inbound.collectAsState()
    val peerConnectionStatus by RoyalTVPeerTransport.connectionStatus.collectAsState()
    var showPeerSetup by remember { mutableStateOf(false) }
    var showPeerWifiDirect by remember { mutableStateOf(false) }
    var showPairScanner by remember { mutableStateOf(false) }
    var pairedPeers by remember { mutableStateOf<List<RoyalTVPairedPeer>>(emptyList()) }
    var pairingMessage by remember { mutableStateOf<String?>(null) }
    val pairingScope = rememberCoroutineScope()
    val discoveredPrimaries by RoyalTVPeerPairing.discoveries.collectAsState()
    val incomingPairRequest by RoyalTVPeerPairing.incoming.collectAsState()
    val outgoingPairConfirmation by RoyalTVPeerPairing.outgoing.collectAsState()
    val primaryPeerStatus by RoyalTVPeerPairing.primaryStatus.collectAsState()
    LaunchedEffect(showPeerSetup) {
        if (showPeerSetup) {
            pairedPeers = withContext(Dispatchers.IO) {
                RoyalTVPeerStore(context).use { it.peers() }
            }
            RoyalTVPeerPairing.startDiscovery(context)
            while (true) {
                delay(2_000L)
                pairedPeers = withContext(Dispatchers.IO) {
                    RoyalTVPeerStore(context).use { it.peers() }
                }
            }
        } else if (!RoyalTVPeerPairing.isSecondary(context)) {
            RoyalTVPeerPairing.stopDiscovery()
        }
    }
    LaunchedEffect(incomingPairRequest) {
        if (incomingPairRequest == null) {
            pairedPeers = withContext(Dispatchers.IO) {
                RoyalTVPeerStore(context).use { it.peers() }
            }
        }
    }

    LaunchedEffect(context, storeActivated) {
        RoyalTVPeerPairing.startSavedRole(context)
        if (!storeActivated) {
            storeSnapshot = null
            pendingOnlineOrderAlerts = emptyList()
            return@LaunchedEffect
        }
        pairedPeers = withContext(Dispatchers.IO) {
            RoyalTVPeerStore(context).use { it.peers() }
        }
        storeSnapshot = withContext(Dispatchers.IO) {
            if (RoyalTVPeerPairing.isSecondary(context)) {
                RoyalTVStoreSync.loadPeerSnapshot(context)
            } else {
                RoyalTVStoreSync.loadCachedSnapshot(context)
            }
        }
        storeSnapshot?.let { cached ->
            val now = System.currentTimeMillis()
            Log.i("RoyalTVStoreSync", "cached snapshot products=${cached.products.size}, new=${cached.products.count { (it.newBadgeUntilMs ?: 0L) > now }}, nonNew=${cached.products.count { (it.newBadgeUntilMs ?: 0L) <= now }}")
        }
        pendingOnlineOrderAlerts = withContext(Dispatchers.IO) {
            RoyalTVStoreSync.loadPendingOrderAlerts(context)
        }
        RoyalTVPeerTransport.refreshInbox(context)
        if (RoyalTVPeerPairing.isSecondary(context)) {
            while (true) {
                delay(5_000L)
                storeSnapshot = withContext(Dispatchers.IO) {
                    RoyalTVStoreSync.loadPeerSnapshot(context)
                }
            }
        } else {
            while (true) {
                try {
                    val refreshed = RoyalTVStoreSync.fetchSnapshot(context)
                    val now = System.currentTimeMillis()
                    Log.i("RoyalTVStoreSync", "server snapshot products=${refreshed.products.size}, new=${refreshed.products.count { (it.newBadgeUntilMs ?: 0L) > now }}, nonNew=${refreshed.products.count { (it.newBadgeUntilMs ?: 0L) <= now }}, images=${refreshed.products.count { it.imageUrl.isNotBlank() }}")
                    storeSnapshot = refreshed
                    storeSyncError = null
                    pendingOnlineOrderAlerts = withContext(Dispatchers.IO) {
                        RoyalTVStoreSync.loadPendingOrderAlerts(context)
                    }
                    if (RoyalTVPeerPairing.isPrimary(context)) {
                        val peerIds = withContext(Dispatchers.IO) {
                        RoyalTVPeerStore(context).use { it.peers().map { peer -> peer.peerId }.toSet() }
                    }
                        if (lastPushedSnapshot?.copy(syncedAt = "") != refreshed.copy(syncedAt = "") ||
                            peerIds != lastPushedPeerIds
                        ) {
                            RoyalTVPeerTransport.sendStoreSnapshotToAll(context, refreshed)
                            lastPushedSnapshot = refreshed
                            lastPushedPeerIds = peerIds
                        }
                    }
                } catch (error: SecurityException) {
                    storeSyncError = error.message ?: "تم إلغاء ربط هذا التلفاز."
                    storeSnapshot = null
                    pendingOnlineOrderAlerts = emptyList()
                    RoyalTVStoreSync.clearCachedSnapshot(context)
                    onPairingInvalid()
                    break
                } catch (error: Exception) {
                    storeSyncError = error.message ?: "تعذرت مزامنة بيانات المتجر."
                    Log.w("RoyalTVStoreSync", "snapshot refresh failed: ${error.javaClass.simpleName}")
                }
                delay(15_000L)
            }
        }
    }

    LaunchedEffect(peerMessages) {
        peerMessages.forEach { message ->
            if (message.messageType == "INTERNET_ORDER" &&
                RoyalTVLocalOrderBus.isInternetAlertsEnabled(context) &&
                lastPeerOrderSoundId != message.id
            ) {
                lastPeerOrderSoundId = message.id
                RoyalTVLocalOrderBus.playPeerOrderAlertSound(context)
            }
            when (message.messageType) {
                "STORE_SNAPSHOT" -> if (RoyalTVPeerPairing.isSecondary(context)) {
                    runCatching {
                        val (json, snapshot) = withContext(Dispatchers.IO) {
                            val decoded = org.json.JSONObject(message.payload)
                            val parsed = RoyalTVStoreSync.parsePeerSnapshot(decoded)
                            RoyalTVStoreSync.savePeerSnapshot(context, message.peerId, decoded)
                            decoded to parsed
                        }
                        storeSnapshot = snapshot
                        storeSyncError = null
                        RoyalTVPeerTransport.markInboxHandled(context, message.id)
                    }.onFailure {
                        storeSyncError = it.message ?: "تعذر تحميل نسخة المتجر من الشاشة الأساسية."
                    }
                }
                "LOCAL_ORDER_RECEIVED", "LOCAL_ORDER_READY" -> runCatching {
                    withContext(Dispatchers.IO) {
                        val payload = org.json.JSONObject(message.payload)
                        RoyalTVLocalOrderBus.importPeerOrder(
                            context,
                            payload.optString("order_id", message.id),
                            payload.optString("table"),
                            payload.optString("details"),
                            payload.optLong("created_at", message.receivedAt),
                            message.messageType == "LOCAL_ORDER_READY"
                        )
                    }
                }
                "PEER_REVOKE" -> {
                    storeSnapshot = null
                    withContext(Dispatchers.IO) {
                        RoyalTVStoreSync.clearPeerSnapshot(context)
                    }
                    RoyalTVPeerTransport.markInboxHandled(context, message.id)
                    pairingMessage = "طلبت الشاشة الأساسية إلغاء هذا الاقتران."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        RoyalTVAppearanceSettings.initialize(context)
        while (true) {
            delay(60_000L)
            RoyalTVAppearanceSettings.refresh()
        }
    }

    val productSection =
        RoyalTVLocalMediaLibrary.Section.NEW_PRODUCTS

    val adsSection =
        RoyalTVLocalMediaLibrary.Section.ADS

    var productImageUris by remember {
        mutableStateOf(
            RoyalTVLocalMediaLibrary.getImages(
                context,
                productSection
            )
        )
    }

    var adsImageUris by remember {
        mutableStateOf(
            RoyalTVLocalMediaLibrary.getImages(
                context,
                adsSection
            )
        )
    }

    var ordersImageUri by remember {
        mutableStateOf(
            RoyalTVLocalMediaLibrary.getImage(
                context,
                RoyalTVLocalMediaLibrary.Section.ORDERS
            )
        )
    }

    var productImageIndex by remember {
        mutableIntStateOf(0)
    }

    var adsImageIndex by remember {
        mutableIntStateOf(0)
    }

    val productImagePicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { selectedUris ->
            if (selectedUris.isNotEmpty()) {
                val validUris = mutableListOf<android.net.Uri>()

                selectedUris.forEach { uri ->
                    try {
                        context.contentResolver
                            .takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        validUris.add(uri)
                    } catch (error: Exception) {
                        // نتجاوز الصورة التي تعذّر حفظ صلاحيتها.
                    }
                }

                if (validUris.isNotEmpty()) {
                    val combined =
                        (productImageUris + validUris).distinct()

                    RoyalTVLocalMediaLibrary.saveImages(
                        context,
                        productSection,
                        combined
                    )

                    productImageUris = combined
                    productImageIndex = 0
                } else {
                    Toast.makeText(
                        context,
                        "تعذر الوصول إلى الصور المختارة",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    val adsImagePicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { selectedUris ->
            if (selectedUris.isNotEmpty()) {
                val validUris = mutableListOf<android.net.Uri>()

                selectedUris.forEach { uri ->
                    try {
                        context.contentResolver
                            .takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        validUris.add(uri)
                    } catch (error: Exception) {
                        // نتجاوز الصورة التي تعذّر حفظ صلاحيتها.
                    }
                }

                if (validUris.isNotEmpty()) {
                    val combined =
                        (adsImageUris + validUris).distinct()

                    RoyalTVLocalMediaLibrary.saveImages(
                        context,
                        adsSection,
                        combined
                    )

                    adsImageUris = combined
                    adsImageIndex = 0
                } else {
                    Toast.makeText(
                        context,
                        "تعذر الوصول إلى صور العروض",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    val ordersImagePicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver
                        .takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )

                    RoyalTVLocalMediaLibrary.saveImage(
                        context,
                        RoyalTVLocalMediaLibrary.Section.ORDERS,
                        uri
                    )

                    ordersImageUri = uri
                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        "تعذر حفظ صورة الطلب",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        



        
    

    val displayState by
        RoyalTVDisplayStateManager.state.collectAsState()
        
    val tickerText by
        RoyalTVTickerManager.text.collectAsState()

    var currentTime by remember {
        mutableStateOf("--:--")
    }

    var currentDate by remember {
        mutableStateOf("----/--/--")
    }

    val productClassificationTime = System.currentTimeMillis()
    val newStoreProducts = storeSnapshot?.products.orEmpty()
        .filter { product -> product.isAvailable && product.isNewNow(productClassificationTime) }
        .sortedByDescending { it.newBadgeUntilMs ?: 0L }
    // «العروض» is every available current product without an active new badge,
    // whether or not a discount is enabled.
    val offerStoreProducts = storeSnapshot?.products.orEmpty()
        .filter { product -> product.isAvailable && !product.isNewNow(productClassificationTime) }

    var productIndex by remember {
        mutableIntStateOf(0)
    }
    var offerProductIndex by remember { mutableIntStateOf(0) }

    var fullscreen by rememberSaveable {
        mutableStateOf(false)
    }
    val selectedSourceState = rememberSaveable {
    mutableStateOf<String?>(null)
}

val selectedAppState = remember {
    mutableStateOf<RoyalTVInstalledApp?>(null)
}

// القسم المعروض في المربع الكبير: null يعني البث، وغير ذلك: products / offers / orders / menu.
var bigPanel by rememberSaveable { mutableStateOf<String?>(null) }

    // قسم التطبيقات: تظهر الهوية العائمة فوراً عند فتحه، وتتوقف عند مغادرته.
    val overlayContext = LocalContext.current
    val appsSectionActive = selectedSourceState.value == "التطبيقات" && bigPanel == null
    LaunchedEffect(appsSectionActive) {
        RoyalTVOverlayPolicy.appsSectionWantsOverlay = appsSectionActive
        val overlayIntent = Intent(overlayContext, RoyalTVBroadcastOverlayService::class.java)
        if (appsSectionActive) {
            if (android.provider.Settings.canDrawOverlays(overlayContext)) {
                overlayContext.startService(overlayIntent.setAction(RoyalTVBroadcastOverlayService.ACTION_START))
            }
        } else {
            overlayContext.startService(overlayIntent.setAction(RoyalTVBroadcastOverlayService.ACTION_STOP))
        }
    }

var showExitDialog by remember {
    mutableStateOf(false)
}

val handleBackOrExit: () -> Unit = {
    when {
        // Exit fullscreen first and preserve the currently selected source/app.
        fullscreen -> {
            fullscreen = false
        }

        selectedAppState.value != null -> {
            selectedAppState.value = null
        }

        selectedSourceState.value != null -> {
            selectedSourceState.value = null
        }

        else -> {
            showExitDialog = true
        }
    }
}

LaunchedEffect(remoteExitRequested) {
    if (remoteExitRequested) {
        handleBackOrExit()
        onRemoteExitHandled()
    }
}

BackHandler {
    handleBackOrExit()
}

    /*
     * تحديث الوقت والتاريخ كل ثانية.
     * المنطقة الزمنية: دمشق.
     */
    LaunchedEffect(Unit) {

        val timeFormatter =
            SimpleDateFormat(
                "h:mm a",
                Locale("ar")
            )

        val dateFormatter =
            SimpleDateFormat(
                "EEEE d/M/yyyy",
                Locale("ar")
            )

        while (true) {
            // تُقرأ المنطقة الزمنية في كل ثانية حتى يطبَّق تغييرها فورًا.
            val zone = RoyalTVBroadcastSettings.currentTimeZone()
            timeFormatter.timeZone = zone
            dateFormatter.timeZone = zone
            val now = Date()

            currentTime = royalLatinDigits(timeFormatter.format(now))
            currentDate = royalLatinDigits(dateFormatter.format(now))

            delay(1_000L)
        }
    }

    /*
     * تغيير المنتج كل 20 ثانية.
     */
    LaunchedEffect(newStoreProducts.size, offerStoreProducts.size) {
        while (true) {
            delay(20_000L)
            productIndex = if (newStoreProducts.isEmpty()) 0 else
                (productIndex + 1) % newStoreProducts.size
            offerProductIndex = if (offerStoreProducts.isEmpty()) 0 else
                (offerProductIndex + 1) % offerStoreProducts.size
        }
    }
    
LaunchedEffect(productImageUris) {
    while (true) {
        delay(25_000L)

        if (productImageUris.isNotEmpty()) {
            productImageIndex =
                (productImageIndex + 1) % productImageUris.size
        }
    }
}

LaunchedEffect(adsImageUris) {
    while (true) {
        delay(15_000L)

        if (adsImageUris.isNotEmpty()) {
            adsImageIndex =
                (adsImageIndex + 1) % adsImageUris.size
        }
    }
}


    /*
     * نبض مؤشر مباشر.
     */
    val liveTransition =
        rememberInfiniteTransition(
            label = "royal_live_transition"
        )

    val liveAlpha by liveTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "royal_live_alpha"
    )

    
    

        
    val fogTransition = rememberInfiniteTransition(
        label = "royal_fog_transition"
    )

    val fogPhase by fogTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 15_000
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "royal_fog_phase"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(RoyalBlack)
    ) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                
.drawBehind {
    val w = size.width
    val h = size.height

    // ضباب أقرب وأوضح حتى تظهر الحركة للعين
    val radius = maxOf(w, h) * 0.48f

    drawRect(if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFF7F9FB) else Color(0xFF0D0A10))

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF381D3A).copy(alpha = 0.70f),
                Color.Transparent
            ),
            center = Offset(
                w * (0.22f + 0.27f * cos(fogPhase)),
                h * (0.30f + 0.22f * sin(fogPhase))
            ),
            radius = radius
        )
    )

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF1E1222).copy(alpha = 0.75f),
                Color.Transparent
            ),
            center = Offset(
                w * (0.78f + 0.24f * cos(fogPhase * 2f)),
                h * (0.25f + 0.23f * sin(fogPhase * 2f))
            ),
            radius = radius
        )
    )

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF4A2350).copy(alpha = 0.58f),
                Color.Transparent
            ),
            center = Offset(
                w * (0.67f + 0.27f * cos(fogPhase * 1.5f)),
                h * (0.76f + 0.19f * sin(fogPhase * 1.5f))
            ),
            radius = radius
        )
    )

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF3038).copy(alpha = 0.42f),
                Color.Transparent
            ),
            center = Offset(
                w * (0.30f + 0.25f * sin(fogPhase * 2f)),
                h * (0.72f + 0.20f * cos(fogPhase * 2f))
            ),
            radius = radius * 0.90f
        )
    )

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFB99A52).copy(alpha = 0.38f),
                Color.Transparent
            ),
            center = Offset(
                w * (0.50f + 0.30f * cos(fogPhase)),
                h * (0.48f + 0.24f * sin(fogPhase))
            ),
            radius = radius * 0.82f
        )
    )

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFDCE5EE).copy(alpha = 0.24f),
                Color.Transparent
            ),
            center = Offset(
                w * (0.48f + 0.24f * sin(fogPhase * 2f)),
                h * (0.22f + 0.19f * cos(fogPhase * 2f))
            ),
            radius = radius * 0.72f
        )
    )
}

        )

        if (fullscreen) {
            

            

BroadcastWindow(
    liveAlpha = liveAlpha,
    fullscreen = true,
    selectedSourceState = selectedSourceState,
    selectedAppState = selectedAppState,
    displayState = displayState,
    tickerText = tickerText,
    currentTime = currentTime,
    currentDate = currentDate,
    onToggleFullscreen = {
    fullscreen = false
},
modifier = Modifier.fillMaxSize()
)



        } else {

            val compact = maxWidth < 700.dp

            val outerPadding =
                if (compact) 5.dp else 12.dp

            val gap =
                if (compact) 5.dp else 9.dp

            val sideFraction =
                if (compact) 0.34f else 0.29f

            // مكونات مشتركة بين واجهة التلفاز والهاتف العمودي.
            val bigBox: @Composable (Modifier) -> Unit = { boxModifier ->
                    // المربع الكبير: البث أو المحتوى المختار (المصادر، العروض، الطلبات، المتجر).
                    Box(
                        modifier = boxModifier
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(16.dp))
                    ) {
                        when (bigPanel) {
                            null -> BroadcastWindow(
                                liveAlpha = liveAlpha,
                                fullscreen = false,
                                selectedSourceState = selectedSourceState,
                                selectedAppState = selectedAppState,
                                displayState = displayState,
                                tickerText = tickerText,
                                currentTime = currentTime,
                                currentDate = currentDate,
                                onToggleFullscreen = {
                                    fullscreen = true
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            "products" -> if (storeActivated) {
                                NewProductsPanel(
                                    product = newStoreProducts.getOrNull(productIndex.coerceIn(0, (newStoreProducts.size - 1).coerceAtLeast(0))),
                                    imageUri = productImageUris.getOrNull(productImageIndex),
                                    onChooseImage = { productImagePicker.launch(arrayOf("image/*")) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                RoyalTVStoreLockedTile(title = "جديدنا")
                            }
                            "offers" -> if (storeActivated) {
                                InfoPanel(
                                    title = "العروض",
                                    subtitle = offerStoreProducts.getOrNull(offerProductIndex.coerceIn(0, (offerStoreProducts.size - 1).coerceAtLeast(0)))?.let { product ->
                                        val details = listOf(
                                            product.description.takeIf { it.isNotBlank() },
                                            product.category.takeIf { it.isNotBlank() }?.let { "التصنيف: $it" }
                                        ).filterNotNull()
                                        val base = if (product.hasDiscount) {
                                            (listOf(product.name) + details + listOf(
                                                "قبل الخصم ${formatRoyalStorePrice(product.price)}",
                                                "خصم ${product.discountPercent}%",
                                                "الآن ${formatRoyalStorePrice(product.effectivePrice)}"
                                            )).joinToString(" • ")
                                        } else {
                                            (listOf(product.name) + details + listOf("السعر ${formatRoyalStorePrice(product.price)}")).joinToString(" • ")
                                        }
                                        if (product.availability == "limited") "$base • كمية محدودة" else base
                                    } ?: "لا توجد منتجات حالياً",
                                    accent = RoyalBurgundy,
                                    imageUri = adsImageUris.getOrNull(adsImageIndex),
                                    remoteImageUrl = offerStoreProducts.getOrNull(offerProductIndex.coerceIn(0, (offerStoreProducts.size - 1).coerceAtLeast(0)))?.imageUrl,
                                    onChooseImage = { adsImagePicker.launch(arrayOf("image/*")) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                RoyalTVStoreLockedTile(title = "العروض")
                            }
                            "orders" -> if (storeActivated) {
                                RoyalTVOrdersEntryPanel(
                                    snapshot = storeSnapshot,
                                    onOpen = { showOrdersOverlay = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                RoyalTVStoreLockedTile(title = "الطلبات")
                            }
                            else -> RoyalTVStoreMediaSection(modifier = Modifier.fillMaxSize())
                        }

                        Row(
                            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (bigPanel == null) RoyalTVQualityPill()
                            RoyalTVLivePill()
                        }
                        if (bigPanel == null) {
                            RoyalTVBroadcastLabel(modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
                            // شريط التحكم السفلي كما في المحاكاة؛ ملء الشاشة فقط يعمل، والباقي للعرض.
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color(0xB3000000))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                RoyalTVIcon(
                                    name = "fullscreen",
                                    tint = RoyalGold,
                                    modifier = Modifier.size(22.dp).clickable { fullscreen = true },
                                    contentDescription = "ملء الشاشة"
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Text("LIVE", color = RoyalPearl, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Icon(Icons.Filled.VolumeUp, contentDescription = "الصوت", tint = RoyalPearl, modifier = Modifier.size(20.dp))
                                Icon(Icons.Filled.Pause, contentDescription = "إيقاف مؤقت", tint = RoyalPearl, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (bigPanel != null) {
                            RoyalTVBackToBroadcastPill(
                                onClick = { bigPanel = null },
                                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                            )
                        }
                    }
            }

            val sideCards: @Composable (Modifier) -> Unit = { cardsModifier ->
                    // اللوحة اليمنى: بطاقات المنتجات والعروض والطلبات، والنقر على أي بطاقة يعرضها في المربع الكبير.
                    Column(
                        modifier = cardsModifier,
                        verticalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(2.2f)
                                .fillMaxWidth()
                                .clickable { bigPanel = "products" }
                        ) {
                            if (storeActivated) {
                                NewProductsPanel(
                                    product = newStoreProducts.getOrNull(productIndex.coerceIn(0, (newStoreProducts.size - 1).coerceAtLeast(0))),
                                    imageUri = productImageUris.getOrNull(productImageIndex),
                                    onChooseImage = { productImagePicker.launch(arrayOf("image/*")) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                RoyalTVStoreLockedTile(title = "جديدنا")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clickable { bigPanel = "offers" }
                        ) {
                            if (storeActivated) {
                                InfoPanel(
                                    title = "العروض",
                                    subtitle = offerStoreProducts.getOrNull(offerProductIndex.coerceIn(0, (offerStoreProducts.size - 1).coerceAtLeast(0)))?.let { product ->
                                        val details = listOf(
                                            product.description.takeIf { it.isNotBlank() },
                                            product.category.takeIf { it.isNotBlank() }?.let { "التصنيف: $it" }
                                        ).filterNotNull()
                                        val base = if (product.hasDiscount) {
                                            (listOf(product.name) + details + listOf(
                                                "قبل الخصم ${formatRoyalStorePrice(product.price)}",
                                                "خصم ${product.discountPercent}%",
                                                "الآن ${formatRoyalStorePrice(product.effectivePrice)}"
                                            )).joinToString(" • ")
                                        } else {
                                            (listOf(product.name) + details + listOf("السعر ${formatRoyalStorePrice(product.price)}")).joinToString(" • ")
                                        }
                                        if (product.availability == "limited") "$base • كمية محدودة" else base
                                    } ?: "لا توجد منتجات حالياً",
                                    accent = RoyalBurgundy,
                                    imageUri = adsImageUris.getOrNull(adsImageIndex),
                                    remoteImageUrl = offerStoreProducts.getOrNull(offerProductIndex.coerceIn(0, (offerStoreProducts.size - 1).coerceAtLeast(0)))?.imageUrl,
                                    onChooseImage = { adsImagePicker.launch(arrayOf("image/*")) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                RoyalTVStoreLockedTile(title = "العروض")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clickable { bigPanel = "orders" }
                        ) {
                            if (storeActivated) {
                                RoyalTVOrdersEntryPanel(
                                    snapshot = storeSnapshot,
                                    onOpen = { showOrdersOverlay = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                RoyalTVStoreLockedTile(title = "الطلبات")
                            }
                        }
                    }
            }

            // الهاتف العمودي: تخطيط مكدّس مع تمرير عمودي.
            val isTelevisionDevice = remember(context) {
                context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
                    !context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN)
            }
            val phonePortrait = !isTelevisionDevice && maxHeight > maxWidth

            if (!phonePortrait) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(outerPadding),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                // الهوية العائمة في الأعلى: العنوان والساعة والتاريخ والشعار.
                RoyalTVHomeHeader(
                    currentTime = currentTime,
                    currentDate = currentDate,
                    sidePadding = if (compact) 96.dp else 130.dp,
                    onFullscreen = { fullscreen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 52.dp else 64.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.Top
                ) {

                    sideCards(Modifier.weight(sideFraction).fillMaxHeight())

                    bigBox(Modifier.weight(1f - sideFraction).fillMaxHeight())
                }

                // شريط المصادر السفلي.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 92.dp else 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoyalTVSourcesBar(
                        selected = if (bigPanel == "menu") "المتجر" else selectedSourceState.value,
                        onSelect = { key ->
                            if (key == "المتجر") {
                                selectedSourceState.value = null
                                bigPanel = "menu"
                            } else {
                                bigPanel = null
                                selectedSourceState.value = key
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // مساحة لأزرار الخيارات والخروج العائمة في أعلى الشاشة.
                    Spacer(modifier = Modifier.height(44.dp))
                    RoyalTVHomeHeader(
                        currentTime = currentTime,
                        currentDate = currentDate,
                        sidePadding = 8.dp,
                        onFullscreen = { fullscreen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )
                    bigBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    sideCards(Modifier.fillMaxWidth().height(330.dp))
                    RoyalTVSourcesBar(
                        selected = if (bigPanel == "menu") "المتجر" else selectedSourceState.value,
                        onSelect = { key ->
                            if (key == "المتجر") {
                                selectedSourceState.value = null
                                bigPanel = "menu"
                            } else {
                                bigPanel = null
                                selectedSourceState.value = key
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        ringSize = 56.dp
                    )
                }
            }
        }

        if (!fullscreen && RoyalTVPeerPairing.isSecondary(context)) {
            Text(
                peerConnectionStatus,
                color = RoyalTurquoise,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 66.dp, end = 14.dp)
            )
        }

        // زر الخيارات في واجهة القناة فقط
        if (!fullscreen) {
            RoyalTVOptionsOverlay(
                modifier = Modifier.fillMaxSize(),
                onRequestStoreActivation = { showStoreActivationDialog = true },
                onRequestStoreDashboard = { showStoreDashboard = true },
                onRequestPeerSetup = { showPeerSetup = true },
                storeActivated = storeActivated,
                onRequestHomeScreenBroadcast =
                    onRequestHomeScreenBroadcast,
                onStartSleepTimer = onStartSleepTimer,
                onCancelSleepTimer = onCancelSleepTimer,
                onRequestExit = {
                    showExitDialog = true
                },
            )
        }


        if (showPairScanner) {
            RoyalTVDialogFrame(
                onDismiss = { showPairScanner = false },
                title = "امسح رمز الشاشة",
                subtitle = "وجّه الكاميرا إلى رمز QR الظاهر على الشاشة الأساسية",
                footer = {
                    RoyalDialogButton("إغلاق", primary = true, onClick = { showPairScanner = false })
                }
            ) {
                RoyalTVPairScanner(onScanned = { text ->
                    showPairScanner = false
                    val payload = RoyalTVPairPayload.decode(text)
                    if (payload == null) {
                        pairingMessage = "هذا الرمز ليس رمز اقتران لـ ROYAL TV."
                    } else {
                        pairingScope.launch {
                            pairingMessage = "جارٍ الاقتران مع ${payload.deviceName.ifBlank { payload.host }}..."
                            try {
                                RoyalTVPeerPairing.requestPairing(
                                    context,
                                    RoyalTVPrimaryDiscovery(
                                        deviceId = payload.deviceId,
                                        deviceName = payload.deviceName,
                                        host = payload.host,
                                        port = payload.port
                                    )
                                )
                                pairedPeers = withContext(Dispatchers.IO) {
                                    RoyalTVPeerStore(context).use { it.peers() }
                                }
                                storeSnapshot = withContext(Dispatchers.IO) {
                                    RoyalTVStoreSync.loadPeerSnapshot(context)
                                }
                                pairingMessage = "تم اقتران الشاشة الأساسية بنجاح."
                            } catch (error: Exception) {
                                pairingMessage = error.message ?: "تعذر إكمال الاقتران."
                            }
                        }
                    }
                })
            }
        }
        if (showPeerSetup) {
            RoyalTVDialogFrame(
                onDismiss = { showPeerSetup = false },
                title = "ربط شاشات ROYAL TV",
                subtitle = "اقتران الشاشات داخل المتجر",
                footer = {
                    RoyalDialogButton("إغلاق", primary = true, onClick = { showPeerSetup = false })
                }
            ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("اختر دور هذه الشاشة. الشاشة الأساسية توافق على كل شاشة تابعة بعد مطابقة رمز الأمان.", color = RoyalPearl)
                        TextButton(onClick = { showPeerWifiDirect = !showPeerWifiDirect }) {
                            Text(
                                if (showPeerWifiDirect) "إخفاء إعداد Wi-Fi Direct" else "استخدام Wi-Fi Direct بدلاً من شبكة LAN",
                                color = RoyalTurquoise
                            )
                        }
                        if (showPeerWifiDirect) {
                            if (RoyalTVPeerPairing.isPrimary(context)) {
                                RoyalTVWiFiDirectHostPanel()
                            } else {
                                RoyalTVPeerWiFiDirectClientPanel { host, deviceName ->
                                    pairingScope.launch {
                                        pairingMessage = "تم اتصال Wi-Fi Direct. جارٍ التحقق من رمز الأمان..."
                                        try {
                                            RoyalTVPeerPairing.requestPairing(
                                                context,
                                                RoyalTVPrimaryDiscovery(
                                                    deviceId = "",
                                                    deviceName = deviceName,
                                                    host = host,
                                                    port = 39875
                                                )
                                            )
                                            pairedPeers = withContext(Dispatchers.IO) {
                                                RoyalTVPeerStore(context).use { it.peers() }
                                            }
                                            storeSnapshot = withContext(Dispatchers.IO) {
                                                RoyalTVStoreSync.loadPeerSnapshot(context)
                                            }
                                            pairingMessage = "تم اقتران الشاشة الأساسية عبر Wi-Fi Direct."
                                        } catch (error: Exception) {
                                            pairingMessage = error.message ?: "تعذر إكمال الاقتران عبر Wi-Fi Direct."
                                        }
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                try {
                                    RoyalTVPeerPairing.startPrimary(context)
                                    pairingMessage = "هذه الشاشة أصبحت أساسية وتستقبل طلبات الاقتران."
                                } catch (error: Exception) {
                                    pairingMessage = error.message ?: "تعذر تشغيل الشاشة الأساسية."
                                }
                            },
                            enabled = RoyalTVDeviceAuthManager.hasSession(context)
                        ) { Text("اجعل هذه الشاشة أساسية") }
                        if (RoyalTVPeerPairing.isPrimary(context)) {
                            RoyalTVPairQrCard(context)
                            if (!royalTVIsTelevisionDevice(context)) {
                                // الهاتف الأساسي لا يستطيع مسح رمز شاشة أخرى، لذلك نوقف دوره أولاً.
                                TextButton(onClick = {
                                    RoyalTVPeerPairing.clearRole(context)
                                    pairingMessage = "أوقف الهاتف دور الشاشة الأساسية. يمكنك الآن مسح رمز الشاشة الأساسية."
                                }) { Text("أوقف دور الشاشة الأساسية", color = RoyalGold) }
                            }
                        } else if (!royalTVIsTelevisionDevice(context)) {
                            // الهاتف فقط يملك كاميرا؛ التلفاز التابع يقترن بقائمة الشاشات القريبة.
                            Button(onClick = { showPairScanner = true }) { Text("امسح رمز الشاشة الأساسية") }
                        }
                        if (!RoyalTVDeviceAuthManager.hasSession(context)) {
                            Text("تحتاج الشاشة الأساسية إلى ربط المتجر أولاً. الشاشة التابعة لا تحتاج رمز متجر.", color = RoyalPearl)
                        }
                        if (!RoyalTVDeviceAuthManager.hasSession(context)) {
                            TextButton(onClick = { showStoreActivationDialog = true }) {
                                Text("تنشيط المتجر", color = RoyalGold)
                            }
                        }
                        Text(primaryPeerStatus, color = RoyalTurquoise)
                        Text("الشاشات الأساسية القريبة", color = RoyalGold, fontWeight = FontWeight.Bold)
                        // استبعاد الجهاز نفسه من القائمة (الهاتف قد يكتشف نفسه كشاشة أساسية).
                        val otherPrimaries = discoveredPrimaries.filter {
                            it.deviceId != RoyalTVDeviceIdentity.getDeviceId(context)
                        }
                        if (otherPrimaries.isEmpty()) {
                            Text("لا توجد شاشة أساسية مكتشفة حالياً. تأكد من اتصال الشاشتين بالشبكة المحلية.", color = RoyalPearl)
                        } else {
                            otherPrimaries.forEach { primary ->
                                TextButton(onClick = {
                                    pairingScope.launch {
                                        pairingMessage = "جارٍ الاتصال بـ ${primary.deviceName}..."
                                        try {
                                            RoyalTVPeerPairing.requestPairing(context, primary)
                                            pairedPeers = withContext(Dispatchers.IO) {
                                                RoyalTVPeerStore(context).use { it.peers() }
                                            }
                                            storeSnapshot = withContext(Dispatchers.IO) {
                                                RoyalTVStoreSync.loadPeerSnapshot(context)
                                            }
                                            pairingMessage = "تم اقتران الشاشة الأساسية بنجاح."
                                        } catch (error: Exception) {
                                            pairingMessage = error.message ?: "تعذر إكمال الاقتران."
                                        }
                                    }
                                }) {
                                    Text("${primary.deviceName}  •  ${primary.host}", color = RoyalPearl)
                                }
                            }
                        }
                        if (pairedPeers.isNotEmpty()) {
                            Text("الشاشات المقترنة", color = RoyalGold, fontWeight = FontWeight.Bold)
                            pairedPeers.forEach { peer ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("• ${peer.deviceName}", color = RoyalPearl)
                                    if (RoyalTVPeerPairing.isPrimary(context)) {
                                        TextButton(onClick = {
                                            pairingScope.launch {
                                                pairedPeers = withContext(Dispatchers.IO) {
                                                    RoyalTVPeerStore(context).use { store ->
                                                        store.setNotificationPreferences(
                                                            peer.peerId,
                                                            !peer.localAlertsEnabled,
                                                            peer.internetAlertsEnabled
                                                        )
                                                        store.peers()
                                                    }
                                                }
                                            }
                                        }) {
                                            Text(
                                                "تنبيهات الطلبات المحلية: ${if (peer.localAlertsEnabled) "مفعلة" else "متوقفة"}",
                                                color = RoyalTurquoise
                                            )
                                        }
                                        TextButton(onClick = {
                                            pairingScope.launch {
                                                pairedPeers = withContext(Dispatchers.IO) {
                                                    RoyalTVPeerStore(context).use { store ->
                                                        store.setNotificationPreferences(
                                                            peer.peerId,
                                                            peer.localAlertsEnabled,
                                                            !peer.internetAlertsEnabled
                                                        )
                                                        store.peers()
                                                    }
                                                }
                                            }
                                        }) {
                                            Text(
                                                "تنبيهات طلبات الإنترنت: ${if (peer.internetAlertsEnabled) "مفعلة" else "متوقفة"}",
                                                color = RoyalTurquoise
                                            )
                                        }
                                        TextButton(onClick = {
                                            pairingScope.launch {
                                                val queued = withContext(Dispatchers.IO) {
                                                    RoyalTVPeerTransport.sendToPeer(
                                                        context,
                                                        peer.peerId,
                                                        "PEER_REVOKE",
                                                        org.json.JSONObject().put("reason", "owner_unpair"),
                                                        "peer-revoke:${peer.peerId}"
                                                    )
                                                }
                                                pairingMessage = if (queued) {
                                                    "تم حفظ طلب إلغاء اقتران ${peer.deviceName}؛ سيُنفذ عند اتصال الشاشة."
                                                } else {
                                                    "تعذر إنشاء طلب الإلغاء؛ تحقق من حالة اقتران الشاشة."
                                                }
                                            }
                                        }) {
                                            Text("إلغاء اقتران هذه الشاشة", color = RoyalGold)
                                        }
                                    }
                                }
                            }
                        }
                        pairingMessage?.let { Text(it, color = RoyalTurquoise) }
                    }
                }
        }

        incomingPairRequest?.let { request ->
            RoyalTVDialogFrame(
                onDismiss = { RoyalTVPeerPairing.approveIncoming(request.requestId, false) },
                title = "طلب اقتران شاشة جديدة",
                footer = {
                    RoyalDialogButton("الرمز مطابق، موافقة", primary = true, onClick = { RoyalTVPeerPairing.approveIncoming(request.requestId, true) })
                    RoyalDialogButton("رفض", onClick = { RoyalTVPeerPairing.approveIncoming(request.requestId, false) })
                }
            ) {
                RoyalDialogCard {
                    Text("اسم الشاشة: ${request.peerName}", color = RoyalPearl)
                    Text("رمز التحقق: ${request.verificationCode}", color = RoyalTurquoise, fontWeight = FontWeight.Bold)
                }
                Text("تأكد أن الرمز الظاهر على الشاشة التابعة مطابق تماماً قبل الموافقة.", color = RoyalPearl)
            }
        }

        outgoingPairConfirmation?.let { confirmation ->
            RoyalTVDialogFrame(
                onDismiss = { RoyalTVPeerPairing.confirmOutgoing(confirmation.requestId, false) },
                title = "تأكيد أمان الشاشة الأساسية",
                footer = {
                    RoyalDialogButton("الرمز مطابق، تأكيد", primary = true, onClick = { RoyalTVPeerPairing.confirmOutgoing(confirmation.requestId, true) })
                    RoyalDialogButton("إلغاء", onClick = { RoyalTVPeerPairing.confirmOutgoing(confirmation.requestId, false) })
                }
            ) {
                RoyalDialogCard {
                    Text("الشاشة الأساسية: ${confirmation.primaryName}", color = RoyalPearl)
                    Text("رمز التحقق: ${confirmation.verificationCode}", color = RoyalTurquoise, fontWeight = FontWeight.Bold)
                }
                Text("لا توافق إلا إذا كان الرمز مطابقاً لما يظهر على الشاشة الأساسية.", color = RoyalPearl)
            }
        }

        if (showStoreActivationDialog) {
            RoyalTVStoreActivationDialog(
                onDismiss = { showStoreActivationDialog = false },
                onActivate = onActivateStore,
                onActivated = {
                    showStoreActivationDialog = false
                    onStoreActivated()
                }
            )
        }

        if (showStoreDashboard) {
            RoyalTVStoreDashboardOverlay(
                snapshot = storeSnapshot,
                syncError = storeSyncError,
                onClose = { showStoreDashboard = false }
            )
        }

        if (showOrdersOverlay) {
            RoyalTVOrdersOverlay(
                snapshot = storeSnapshot,
                syncError = storeSyncError,
                onClose = { showOrdersOverlay = false }
            )
        }

        pendingOnlineOrderAlerts.firstOrNull()?.let { order ->
            RoyalTVDialogFrame(
                onDismiss = {
                    RoyalTVStoreSync.dismissPendingOrderAlert(context, order.id)
                    pendingOnlineOrderAlerts = RoyalTVStoreSync.loadPendingOrderAlerts(context)
                },
                title = "طلب جديد من الإنترنت",
                footer = {
                    RoyalDialogButton("عرض الطلب", primary = true, onClick = {
                        RoyalTVStoreSync.dismissPendingOrderAlert(context, order.id)
                        pendingOnlineOrderAlerts = RoyalTVStoreSync.loadPendingOrderAlerts(context)
                        showOrdersOverlay = true
                    })
                    RoyalDialogButton("لاحقاً", onClick = {
                        RoyalTVStoreSync.dismissPendingOrderAlert(context, order.id)
                        pendingOnlineOrderAlerts = RoyalTVStoreSync.loadPendingOrderAlerts(context)
                    })
                }
            ) {
                RoyalDialogCard {
                    Text(
                        "وصل طلب #${order.number} من ${order.customerName}. " +
                            "المتبقي في قائمة التنبيهات: ${pendingOnlineOrderAlerts.size}.",
                        color = RoyalPearl
                    )
                }
            }
        }

        peerMessages.firstOrNull { message ->
            message.messageType != "STORE_SNAPSHOT" &&
                message.messageType != "UPDATE_ORDER_STATUS" &&
                message.messageType != "PEER_REVOKE" &&
                when (message.messageType) {
                    "LOCAL_ORDER_RECEIVED", "LOCAL_ORDER_READY" ->
                        RoyalTVLocalOrderBus.isLocalAlertsEnabled(context)
                    "INTERNET_ORDER" -> RoyalTVLocalOrderBus.isInternetAlertsEnabled(context)
                    else -> true
                }
        }?.let { peerMessage ->
            val payload = runCatching { org.json.JSONObject(peerMessage.payload) }.getOrDefault(org.json.JSONObject())
            val table = payload.optString("table", payload.optString("number", "—"))
            val message = payload.optString("message", "وصل طلب من شاشة مقترنة.")
            val details = payload.optString("details")
            val title = when (peerMessage.messageType) {
                "LOCAL_ORDER_READY" -> "طلب محلي جاهز"
                "INTERNET_ORDER" -> "طلب جديد من الإنترنت"
                else -> "طلب محلي جديد"
            }
            val tableLabel = if (peerMessage.messageType == "INTERNET_ORDER") "رقم الطلب" else "الطاولة"
            RoyalTVDialogFrame(
                onDismiss = { RoyalTVPeerTransport.markInboxHandled(context, peerMessage.id) },
                title = title,
                subtitle = "المصدر: شاشة مقترنة",
                footer = {
                    RoyalDialogButton("تم الاستلام", primary = true, onClick = { RoyalTVPeerTransport.markInboxHandled(context, peerMessage.id) })
                }
            ) {
                RoyalDialogCard {
                    Text("$tableLabel: $table", color = RoyalPearl)
                    Text(message, color = RoyalPearl)
                    if (details.isNotBlank()) Text(details, color = RoyalPearl)
                }
            }
        }

        if (showExitDialog) {
            RoyalTVDialogFrame(
                onDismiss = { showExitDialog = false },
                title = "الخروج من القناة",
                subtitle = "هل تريد الخروج من القناة؟",
                footer = {
                    RoyalDialogButton("نعم، خروج", primary = true, onClick = {
                        showExitDialog = false
                        (context as? android.app.Activity)?.finish()
                    })
                    RoyalDialogButton("إلغاء", onClick = { showExitDialog = false })
                }
            ) {}
        }
    }
}

@Composable
private fun BroadcastWindow(
    liveAlpha: Float,
    fullscreen: Boolean,
    selectedSourceState: androidx.compose.runtime.MutableState<String?>,
    selectedAppState: androidx.compose.runtime.MutableState<RoyalTVInstalledApp?>,
    displayState: RoyalTVState,
    tickerText: String,
    currentTime: String,
    currentDate: String,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSource by selectedSourceState
    var selectedApp by selectedAppState
    val broadcastContext = LocalContext.current
    val broadcastConfiguration = LocalConfiguration.current
    val televisionLayout = remember(broadcastContext) { broadcastContext.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) || !broadcastContext.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN) }
    val fullscreenControlSize = when { televisionLayout -> 38.dp; broadcastConfiguration.screenWidthDp >= 600 -> 34.dp; else -> 28.dp }
    val fullscreenControlPadding = when { televisionLayout -> 20.dp; broadcastConfiguration.screenWidthDp >= 600 -> 16.dp; else -> 12.dp }

    var incomingStreamActive by remember {
        mutableStateOf(false)
        }
    
    var fullscreenButtonVisible by remember {
        mutableStateOf(true)
    }

    var touchVersion by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(touchVersion) {
        fullscreenButtonVisible = true
        delay(5_000L)
        fullscreenButtonVisible = false
    }
    

    
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(
                        requireUnconsumed = false
                    )
                    touchVersion++
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) touchVersion++
                false
            }
            .clip(if (fullscreen) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(9.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        RoyalCharcoal,
                        RoyalBlue,
                        RoyalBlack
                    )
                )
            )
            
.border(
    2.dp,
    Brush.linearGradient(
        listOf(
            RoyalGold,
            RoyalPearl,
            RoyalBlue,
            RoyalGold
        )
    ),
    RoundedCornerShape(9.dp)
)
.border(
    1.dp,
    RoyalPearl.copy(alpha = 0.85f),
    RoundedCornerShape(9.dp)
)

    ) {
        
        when {
            
            // استقبال بث H.264 القادم من تطبيق الملكي.
            selectedSource == "بث الملكي" -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    RoyalTVVideoPlaybackLayer(
                        modifier = Modifier.fillMaxSize(),
                        onStreamingChanged = { active ->
                            incomingStreamActive = active
                        }
                    )

                    if (!incomingStreamActive) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "بث الملكي المباشر",
                                color = RoyalGold,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "بانتظار اتصال المرسل على المنفذ 39872",
                                color = RoyalPearl,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "افتح نافذة البث هذه أولاً، ثم ابدأ الإرسال من تطبيق الملكي.",
                                color = RoyalPearl.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                            RoyalTVWiFiDirectHostPanel(
                                 modifier = Modifier.fillMaxWidth()
                          )
                        }
                    }

                    RoyalTVIconLabel(
                        text = "العودة",
                        icon = "back",
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
                                incomingStreamActive = false
                                selectedSource = null
                            }
                            .padding(
                                horizontal = 14.dp,
                                vertical = 8.dp
                            ),
                        color = RoyalPearl,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            // فتح YouTube خارج التطبيق دون WebView.
            selectedSource == "يوتيوب" -> {
                RoyalTVExternalSourceLauncher(
                    url = "https://www.youtube.com/tv",
                    modifier = Modifier.fillMaxSize()
                )
            }

            // قائمة التطبيقات، مع إعادة الاختيار إلى النافذة.
            selectedSource == "التطبيقات" -> {
                RoyalTVAppDiscoveryPanel(
                    onAppSelected = { app ->
                        selectedApp = app
                        selectedSource = "التطبيق المختار"
                    }
                )

                Text(
                    text = "‹ العودة",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
                            selectedSource = null
                            selectedApp = null
                        }
                        .padding(
                            horizontal = 14.dp,
                            vertical = 8.dp
                        ),
                    color = RoyalPearl,
                    fontWeight = FontWeight.Bold
                )
            }

        
            
            // فتح مصادر الويب في تطبيق خارجي أو متصفح النظام.
            selectedSource == "التطبيق المختار" -> {
                val context = LocalContext.current
                val app = selectedApp

                val capability = remember(app, context) {
                    app?.let {
                        RoyalTVAppDisplayCapabilityResolver.resolve(
                            context,
                            it
                        )
                    }
                }

                if (
                    capability?.mode ==
                        RoyalTVAppDisplayMode.EMBEDDED_WEB &&
                    !capability.embeddedUrl.isNullOrBlank()
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        RoyalTVExternalSourceLauncher(
                            url = capability.embeddedUrl!!,
                            modifier = Modifier.fillMaxSize()
                        )

                        RoyalTVIconLabel(
                            text = "العودة",
                            icon = "back",
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
                                    selectedSource = "التطبيقات"
                                }
                                .padding(
                                    horizontal = 14.dp,
                                    vertical = 8.dp
                                ),
                            color = RoyalPearl,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
} else {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = app?.label ?: "التطبيق المختار",
            color = RoyalGold,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )

        Text(
            text = app?.packageName.orEmpty(),
            color = RoyalPearl,
            textAlign = TextAlign.Center
        )

        Text(
            text = capability?.message
                ?: "تعذّر تحديد طريقة عرض هذا التطبيق.",
            color = RoyalPearl,
            textAlign = TextAlign.Center
        )

        if (
            app != null &&
            capability?.mode ==
                RoyalTVAppDisplayMode.NATIVE_LAUNCH_ONLY
        ) {
            RoyalTVIconLabel(
                text = "تشغيل التطبيق على الجهاز",
                icon = "play",
                color = RoyalPearl,
                modifier = Modifier
                    .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
    // فحص اتجاه الشاشة قبل محاولة تشغيل التطبيق.
    if (
        context.resources.configuration.orientation !=
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    ) {
        Toast.makeText(
            context,
            "لا يمكن التشغيل في هذا الوضع",
            Toast.LENGTH_LONG
        ).show()
    } else {
        val packageManager =
            context.packageManager
        
// نفضّل مدخل التطبيق العادي لتفادي تخطيط Leanback
// الذي قد يسبب حوافًا سوداء في بعض التطبيقات.
// نستخدم مدخل Android TV فقط إذا لم يتوفر العادي.
val launchIntent =
    packageManager
        .getLaunchIntentForPackage(
            app.packageName
        )
        ?: packageManager
            .getLeanbackLaunchIntentForPackage(
                app.packageName
            )

                        if (launchIntent == null) {
                            Toast.makeText(
                                context,
                                "لا يوجد مدخل تشغيل لهذا التطبيق",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            
try {
    // التحقق من إذن الظهور فوق التطبيقات.
    if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
        !android.provider.Settings.canDrawOverlays(context)
    ) {
        val permissionIntent = Intent(
            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse(
                "package:${context.packageName}"
            )
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        context.startActivity(permissionIntent)

        Toast.makeText(
            context,
            "اسمح لـ ROYAL TV بالظهور فوق التطبيقات، ثم ارجع واضغط تشغيل التطبيق مرة أخرى.",
            Toast.LENGTH_LONG
        ).show()
    } else {
        // تشغيل هوية البث العائمة أولاً.
        val overlayIntent = Intent(
            context,
            RoyalTVBroadcastOverlayService::class.java
        ).setAction(
            RoyalTVBroadcastOverlayService.ACTION_START
        )

        context.startService(overlayIntent)

        // تجهيز قائمة التطبيقات للعودة إليها.
selectedSource = "التطبيقات"
selectedApp = null

// فتح التطبيق ضمن مسار الرجوع الحالي.
context.startActivity(launchIntent)
    }

} catch (_: Exception) {
    Toast.makeText(
        context,
        "تعذّر تشغيل التطبيق أو بدء هوية البث",
        Toast.LENGTH_LONG
    ).show()
}
    }
}
}
.padding(
    horizontal = 16.dp,
    vertical = 12.dp
),
)

        }

        RoyalTVIconLabel(
            text = "العودة إلى التطبيقات",
            icon = "back",
            modifier = Modifier
                .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
                    selectedSource = "التطبيقات"
                }
                .padding(
                    horizontal = 16.dp,
                    vertical = 10.dp
                ),
            color = RoyalPearl,
            fontWeight = FontWeight.Bold
        )
    }
                }
                

            }
            
            // المصادر التي لم نربط تشغيلها بعد.
            // تشغيل الموسيقى داخل نافذة ROYAL TV.


selectedSource == "موسيقى" -> {
    RoyalTVMusicPlayer(
        modifier = Modifier.fillMaxSize(),
        onBack = {
            selectedSource = null
        }
    )
}
selectedSource == "الفيديو" -> {
    RoyalTVPremiumMediaLibrary(
        modifier = Modifier.fillMaxSize(),
        onBack = {
            selectedSource = null
        }
    )
}

            
            selectedSource != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = selectedSource.orEmpty(),
                        color = RoyalGold,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        text = "هذا المصدر لم يُربط بالتشغيل الداخلي بعد.",
                        color = RoyalPearl,
                        textAlign = TextAlign.Center
                    )

                    RoyalTVIconLabel(
                        text = "العودة إلى مصادر البث",
                        icon = "back",
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
                                selectedSource = null
                            }
                            .padding(
                                horizontal = 16.dp,
                                vertical = 10.dp
                            ),
                        color = RoyalPearl,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // قائمة المصادر الرئيسية.
            displayState.source == RoyalTVSource.IDLE -> RoyalTVHomeIdleBox(modifier = Modifier.fillMaxSize())

            // عرض حالة المحتوى القادم من نظام ROYAL TV.
            else -> {
                
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val title = when (displayState.source) {
                        RoyalTVSource.IDLE -> "ROYAL TV"
                        RoyalTVSource.ORDER -> "طلب جديد"
                        RoyalTVSource.YOUTUBE -> "YouTube"
                        RoyalTVSource.MEDIA -> "وسائط ROYAL TV"
                        RoyalTVSource.AD -> "عروض الملكي"
                        RoyalTVSource.CONTENT -> "محتوى ROYAL TV"
                    }

                    Text(
                        text = title,
                        color = RoyalGold,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        text = if (displayState.isPlaying) {
                            "تم استلام أمر العرض"
                        } else {
                            "المحتوى متوقف"
                        },
                        color = RoyalPearl
                    )

                    Text(
                        text = displayState.payload.ifBlank {
                            "بانتظار المحتوى"
                        },
                        color = RoyalPearl.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "مصادر البث",
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Transparent)
                            .clickable {
                                selectedSource = null
                            }
                            .padding(12.dp),
                        color = RoyalPearl
                    )
                }
            }
        }

        val showIdentityInBroadcastWindow = when (selectedSource) {
            "بث الملكي", "يوتيوب", "موسيقى", "الفيديو" -> true
            "التطبيق المختار" -> selectedApp?.let { app ->
                RoyalTVAppDisplayCapabilityResolver.resolve(
                    broadcastContext,
                    app
                ).mode == RoyalTVAppDisplayMode.EMBEDDED_WEB
            } == true
            else -> false
        }

        if (showIdentityInBroadcastWindow) {
            RoyalTVBroadcastIdentity(
                modifier = Modifier.fillMaxSize()
            )
        }

        RoyalTVNotificationOverlay(Modifier.fillMaxSize())

        
        // مربع «مباشر» وإشارة البث محذوفان؛ زر ملء الشاشة محفوظ ومكبّر.
        if (fullscreenButtonVisible) {
            RoyalTVIcon(
                name = if (fullscreen) "fullscreen_exit" else "fullscreen",
                tint = RoyalPearl,
                contentDescription = if (fullscreen) "إنهاء ملء الشاشة" else "ملء الشاشة",
                modifier = Modifier
                    .align(if (fullscreen) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Transparent)
                    .clickable { onToggleFullscreen() }
                    .padding(fullscreenControlPadding)
                    .size(fullscreenControlSize)
            )
        }

        
        
    }
}

@Composable
private fun RoyalTVBroadcastSignal() {
    val transition = rememberInfiniteTransition(
        label = "royal_broadcast_signal"
    )

    val innerAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "signal_inner"
    )

    val middleAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, delayMillis = 300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "signal_middle"
    )

    val outerAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, delayMillis = 600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "signal_outer"
    )

    androidx.compose.foundation.Canvas(
        modifier = Modifier.size(24.dp)
    ) {
        val stroke = 2.dp.toPx()
        val cx = size.width / 2f
        val baseY = size.height * 0.88f

        // قاعدة الإشارة
        drawLine(
            color = RoyalRed,
            start = androidx.compose.ui.geometry.Offset(
                cx, baseY
            ),
            end = androidx.compose.ui.geometry.Offset(
                cx, size.height * 0.68f
            ),
            strokeWidth = stroke
        )

        // القوس الداخلي
        drawArc(
            color = RoyalRed.copy(alpha = innerAlpha),
            startAngle = 225f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(
                cx - size.width * 0.16f,
                size.height * 0.48f
            ),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.32f,
                size.height * 0.32f
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )

        // القوس الأوسط
        drawArc(
            color = RoyalRed.copy(alpha = middleAlpha),
            startAngle = 225f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(
                cx - size.width * 0.31f,
                size.height * 0.29f
            ),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.62f,
                size.height * 0.62f
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )

        // القوس الخارجي
        drawArc(
            color = RoyalRed.copy(alpha = outerAlpha),
            startAngle = 225f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(
                cx - size.width * 0.46f,
                size.height * 0.08f
            ),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.92f,
                size.height * 0.92f
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )
    }
}



@Composable
private fun RoyalTVSourceTile(
    title: String,
    subtitle: String,
    iconRes: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val television = remember(context) { context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) || !context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN) }
    val tablet = configuration.screenWidthDp >= 600
    val tileIconSize = when { television -> 58.dp; tablet -> 52.dp; else -> 42.dp }
    val tileTitleSize = when { television -> 18.sp; tablet -> 17.sp; else -> 14.sp }
    val tilePadding = when { television -> 16.dp; tablet -> 13.dp; else -> 9.dp }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFE9EEF1) else Color(0xFF111722))
            .border(1.dp, RoyalGold, RoundedCornerShape(12.dp))
            .clickable(onClick = {
                RoyalUiSounds.play(context, RoyalUiSound.NAV_SELECT)
                onClick()
            })
            .padding(horizontal = tilePadding, vertical = tilePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (television) 8.dp else 5.dp)
    ) {
        Image(
    painter = painterResource(id = iconRes),
    contentDescription = title,
    modifier = Modifier.size(tileIconSize),
    contentScale = ContentScale.Fit
)
        Text(
            title,
            color = RoyalPearl,
            fontSize = tileTitleSize,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            subtitle,
            color = RoyalPearl.copy(alpha = 0.72f),
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
private fun RoyalPricePill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF2A2412))
            .border(1.dp, Color(0x99D4AF37), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(text, color = Color(0xFFF2D675), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun NewProductsPanel(
    product: RoyalTVStoreProduct?,
    imageUri: android.net.Uri?,
    onChooseImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF181B22), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "المنتجات",
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.End,
            maxLines = 1
        )
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // RTL: النص على اليمين والصورة على اليسار كما في المحاكاة.
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = product?.name ?: "لا توجد منتجات جديدة",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!product?.description.isNullOrBlank()) {
                    Text(
                        text = product?.description.orEmpty(),
                        color = Color(0xFF9AA3AE),
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!product?.category.isNullOrBlank()) {
                    Text(
                        text = "التصنيف: ${product?.category.orEmpty()}",
                        color = RoyalTurquoise,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (product != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    RoyalPricePill("السعر: " + formatRoyalStorePrice(product.price))
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0E1116))
                    .clickable { onChooseImage() },
                contentAlignment = Alignment.Center
            ) {
                if (imageUri != null) {
                    AndroidView(
                        factory = { viewContext ->
                            ImageView(viewContext).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                        },
                        update = { imageView -> imageView.setImageURI(imageUri) },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!product?.imageUrl.isNullOrBlank()) {
                    RoyalTVRemoteImage(imageUrl = product?.imageUrl, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        text = if (product == null) "اضغط لاختيار صورة" else "اضغط لاختيار صورة المنتج",
                        color = Color(0xFF9AA3AE),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun formatRoyalStorePrice(price: Double): String =
    java.text.DecimalFormat("#,##0.##", java.text.DecimalFormatSymbols(Locale("ar"))).format(price)

@Composable
private fun InfoPanel(
    title: String,
    subtitle: String,
    accent: Color,
    imageUri: android.net.Uri?,
    remoteImageUrl: String?,
    onChooseImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    // الأجزاء مفصولة بـ "•": الاسم أولاً، ثم سطر السعر أو الخصم كشارات.
    val parts = subtitle.split(" • ")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF181B22), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.End,
            maxLines = 1
        )
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = parts.firstOrNull().orEmpty(),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                parts.drop(1).forEach { part ->
                    when {
                        part.startsWith("قبل الخصم") -> Text(
                            part.removePrefix("قبل الخصم "),
                            color = Color(0xFF9AA3AE),
                            fontSize = 11.sp,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            textDecoration = TextDecoration.LineThrough
                        )
                        part.startsWith("التصنيف:") -> Text(
                            part,
                            color = RoyalTurquoise,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        part.startsWith("خصم ") -> RoyalPricePill(part)
                        part.startsWith("الآن ") -> RoyalPricePill("السعر بعد الخصم: " + part.removePrefix("الآن "))
                        part.startsWith("السعر ") -> RoyalPricePill(part)
                        else -> Text(
                            part,
                            color = Color(0xFF9AA3AE),
                            fontSize = 10.sp,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0E1116))
                    .clickable(onClick = onChooseImage),
                contentAlignment = Alignment.Center
            ) {
                if (imageUri != null) {
                    AndroidView(
                        factory = { viewContext ->
                            ImageView(viewContext).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                        },
                        update = { imageView -> imageView.setImageURI(imageUri) },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!remoteImageUrl.isNullOrBlank()) {
                    RoyalTVRemoteImage(imageUrl = remoteImageUrl, modifier = Modifier.fillMaxSize())
                } else {
                    Text(
                        text = "اضغط لإضافة صورة",
                        color = Color(0xFF9AA3AE),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RoyalPanelFrame(
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(
            id = R.drawable.royal_panel_frame
        ),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.FillBounds,
        alignment = Alignment.Center
    )
}


@Composable
private fun RoyalOrnamentalDivider(
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(
            id = R.drawable.royal_panel_divider
        ),
        contentDescription = null,
        modifier = modifier
            .fillMaxWidth()
            .height(35.dp),
        contentScale = ContentScale.FillBounds
    )
}




