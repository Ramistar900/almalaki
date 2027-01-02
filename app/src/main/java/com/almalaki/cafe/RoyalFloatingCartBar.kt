package com.almalaki.cafe

import android.view.SoundEffectConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * شريط السلة العائم أسفل الشاشة: يظهر عند وجود قطعة في السلة، ويعرض العدد والمجموع
 * بعملة العرض المختارة، ويفتح السلة عند الضغط.
 */
@Composable
fun RoyalFloatingCartBar(
    totalCount: Int,
    totalText: String,
    themeType: RoyalCardThemeType,
    onOpenCartClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = remember(themeType) { RoyalCardThemes.fromType(themeType) }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    // نبضة خفيفة لعداد السلة عند تغيّر عدد القطع
    var pulseBadge by remember { mutableStateOf(false) }
    LaunchedEffect(totalCount) {
        if (totalCount > 0) {
            pulseBadge = true
            delay(130L)
            pulseBadge = false
        }
    }
    val badgeScale by animateFloatAsState(
        targetValue = if (pulseBadge) 1.22f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cartBadgePulse"
    )

    var isFocused by remember { mutableStateOf(false) }
    val barShape = RoundedCornerShape(22.dp)

    AnimatedVisibility(
        visible = totalCount > 0,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(58.dp)
                .shadow(elevation = 14.dp, shape = barShape)
                .background(brush = Brush.horizontalGradient(theme.cartBarGradient), shape = barShape)
                .border(
                    width = if (isFocused) 2.4.dp else 1.6.dp,
                    color = if (isFocused) theme.cardBorderFocused else theme.cardBorderNormal,
                    shape = barShape
                )
                .clip(barShape)
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                    onOpenCartClick()
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                        }
                        .background(brush = Brush.linearGradient(theme.stepperButtonGradient), shape = CircleShape)
                ) {
                    Text(
                        text = totalCount.toString(),
                        color = theme.stepperButtonIconColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "عرض السلة وإتمام الطلب",
                    color = theme.titleColor,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = totalText,
                color = theme.priceColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
    }
}
