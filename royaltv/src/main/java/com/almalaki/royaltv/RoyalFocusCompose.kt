package com.almalaki.royaltv

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** مصدر الألوان الموحد لتطبيق Royal TV في Compose (يطابق res/values/colors.xml). */
object RoyalColors {
    val BgDark = Color(0xFF0D101D)
    val SurfaceCard = Color(0xFF1A1E2E)
    val SurfaceCardFocused = Color(0xFF262A3D)
    val SurfacePill = Color(0xFF161926)
    val SurfacePillFocused = Color(0xFF282C40)
    val OverlayControls = Color(0x8C0D101D)

    val GoldBright = Color(0xFFFFD54F)
    val GoldClassic = Color(0xFFD4AF37)
    val GoldChampagne = Color(0xFFF3E5AB)
    val GoldBorderSubtle = Color(0x66D4AF37)
    val GoldGlowSoft = Color(0x4DFFD54F)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFCFD4E6)
    val TextHint = Color(0xFF7A829E)
    val StatusError = Color(0xFFFF6B6B)
    val StatusSuccess = Color(0xFF00C896)
}

/** تأثير التركيز الذهبي للريموت: تكبير ناعم وإطار متوهج وظل دون قص الحواف. */
fun Modifier.royalFocusContainer(
    shape: Shape = RoundedCornerShape(18.dp),
    focusScale: Float = 1.03f,
    normalBg: Color = RoyalColors.SurfaceCard,
    focusedBg: Color = RoyalColors.SurfaceCardFocused,
    normalBorderColor: Color = RoyalColors.GoldBorderSubtle,
    focusedBorderColor: Color = RoyalColors.GoldBright,
    normalBorderWidth: Dp = 1.dp,
    focusedBorderWidth: Dp = 2.5.dp,
    onFocusChange: ((Boolean) -> Unit)? = null
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusScale else 1.0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "royalFocusScale"
    )

    val borderWidth = if (isFocused) focusedBorderWidth else normalBorderWidth
    val borderColor = if (isFocused) focusedBorderColor else normalBorderColor
    val bgBrush = if (isFocused) {
        Brush.linearGradient(listOf(focusedBg, normalBg))
    } else {
        Brush.linearGradient(listOf(normalBg, normalBg))
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(
            elevation = if (isFocused) 14.dp else 2.dp,
            shape = shape,
            ambientColor = RoyalColors.GoldClassic,
            spotColor = RoyalColors.GoldBright
        )
        .background(brush = bgBrush, shape = shape)
        .border(width = borderWidth, color = borderColor, shape = shape)
        .onFocusChanged { state ->
            isFocused = state.isFocused
            onFocusChange?.invoke(state.isFocused)
        }
        .focusable()
}
