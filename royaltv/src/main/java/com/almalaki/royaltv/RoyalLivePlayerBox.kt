package com.almalaki.royaltv

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay

/**
 * مشغل البث: مرحلتان للتركيز (الصندوق ثم الأزرار)، وإخفاء الشريط بعد 5 ثوانٍ،
 * وملء الشاشة مع إخفاء أشرطة النظام. التركيز على الأزرار يتم بعد التركيب
 * عبر LaunchedEffect حتى لا يُطلب تركيز من عنصر غير موجود.
 */
@Composable
fun RoyalLivePlayerBox(
    isPlaying: Boolean,
    isMuted: Boolean,
    isFullscreen: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    videoContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val outerFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    var isInternalMode by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }

    fun triggerControlsTimer() {
        controlsVisible = true
        interactionTick += 1
    }

    fun enterInternal() {
        isInternalMode = true
        triggerControlsTimer()
    }

    fun exitInternal() {
        isInternalMode = false
        runCatching { outerFocusRequester.requestFocus() }
    }

    // إخفاء تلقائي لشريط التحكم بعد 5 ثوانٍ من عدم التفاعل
    LaunchedEffect(interactionTick, controlsVisible) {
        if (controlsVisible) {
            delay(5000L)
            if (isInternalMode && !isFullscreen) {
                exitInternal()
            }
            controlsVisible = false
        }
    }

    // نقل التركيز إلى زر التشغيل بعد أن يُركَّب الشريط فعلياً
    LaunchedEffect(isInternalMode) {
        if (isInternalMode) runCatching { playPauseFocusRequester.requestFocus() }
    }

    // أشرطة النظام عند دخول أو خروج ملء الشاشة
    LaunchedEffect(isFullscreen) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (isFullscreen) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            enterInternal()
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, true)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // زر الرجوع: يخرج من ملء الشاشة أولاً، ثم من أزرار المشغل
    BackHandler(enabled = isFullscreen || isInternalMode) {
        if (isFullscreen) {
            onToggleFullscreen()
        } else {
            exitInternal()
        }
    }

    val containerShape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .focusRequester(outerFocusRequester)
            .then(
                if (isFullscreen) {
                    Modifier.fillMaxSize().background(Color.Black)
                } else {
                    Modifier.royalFocusContainer(
                        shape = containerShape,
                        focusScale = 1.02f,
                        onFocusChange = { focused ->
                            if (focused) triggerControlsTimer()
                        }
                    )
                }
            )
            .clip(containerShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!isInternalMode) enterInternal() else triggerControlsTimer()
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    triggerControlsTimer()
                    if (!isInternalMode &&
                        (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                    ) {
                        enterInternal()
                        return@onPreviewKeyEvent true
                    }
                    if (isInternalMode && !isFullscreen &&
                        (keyEvent.key == Key.DirectionUp || keyEvent.key == Key.DirectionDown)
                    ) {
                        exitInternal()
                        return@onPreviewKeyEvent false
                    }
                }
                false
            }
    ) {
        videoContent()

        // شريط التحكم السفلي بترتيب LTR ليبقى التشغيل يساراً والتكبير يميناً
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(250)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .background(RoyalColors.OverlayControls)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    PlayerControlIconButton(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                        enabledFocus = isInternalMode,
                        modifier = Modifier.focusRequester(playPauseFocusRequester),
                        onClick = {
                            triggerControlsTimer()
                            onTogglePlayPause()
                        }
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    PlayerControlIconButton(
                        icon = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "إلغاء الكتم" else "كتم الصوت",
                        tint = if (isMuted) RoyalColors.StatusError else RoyalColors.TextPrimary,
                        enabledFocus = isInternalMode,
                        onClick = {
                            triggerControlsTimer()
                            onToggleMute()
                        }
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "LIVE",
                        color = RoyalColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    PlayerControlIconButton(
                        icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullscreen) "تصغير الشاشة" else "ملء الشاشة",
                        tint = if (isFullscreen) RoyalColors.GoldBright else RoyalColors.TextPrimary,
                        enabledFocus = isInternalMode,
                        onClick = {
                            triggerControlsTimer()
                            onToggleFullscreen()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlayerControlIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabledFocus: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = RoyalColors.TextPrimary,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(34.dp)
            .then(
                if (enabledFocus) {
                    Modifier.royalFocusContainer(
                        shape = CircleShape,
                        focusScale = 1.18f,
                        normalBg = Color(0x33000000),
                        focusedBg = RoyalColors.GoldGlowSoft,
                        normalBorderColor = Color.Transparent,
                        focusedBorderColor = RoyalColors.GoldBright,
                        focusedBorderWidth = 2.dp
                    )
                } else {
                    Modifier.background(Color(0x33000000), CircleShape)
                }
            )
            .clip(CircleShape)
            .clickable(enabled = enabledFocus, onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}
