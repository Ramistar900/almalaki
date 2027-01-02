package com.almalaki.cafe

import android.view.SoundEffectConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** نمط بطاقة المنتج: كريمي ذهبي أو زمردي ذهبي (حسب حزمة التصميم). */
enum class RoyalCardThemeType { CREAM_GOLD, EMERALD_GOLD }

data class RoyalCardThemeSpec(
    val cardGradient: List<Color>,
    val cardBorderNormal: Color,
    val cardBorderFocused: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val priceColor: Color,
    val oldPriceColor: Color,
    val stepperCapsuleColor: Color,
    val stepperCapsuleBorder: Color,
    val stepperButtonGradient: List<Color>,
    val stepperButtonRimColor: Color,
    val stepperButtonIconColor: Color,
    val quantityTextColor: Color,
    val cartBarGradient: List<Color>
)

object RoyalCardThemes {
    val CreamGold = RoyalCardThemeSpec(
        cardGradient = listOf(Color(0xFFFFFDF8), Color(0xFFF6F0E2)),
        cardBorderNormal = Color(0xFFC59B27),
        cardBorderFocused = Color(0xFFE6B800),
        titleColor = Color(0xFF1A2421),
        subtitleColor = Color(0xFF6B7772),
        priceColor = Color(0xFFA67C1E),
        oldPriceColor = Color(0xFF9EA5A2),
        stepperCapsuleColor = Color(0xFFEBE3CE),
        stepperCapsuleBorder = Color.Transparent,
        stepperButtonGradient = listOf(Color(0xFFD9B650), Color(0xFFC0962C)),
        stepperButtonRimColor = Color(0x66FFF8DC),
        stepperButtonIconColor = Color(0xFFFFFFFF),
        quantityTextColor = Color(0xFF1A2421),
        cartBarGradient = listOf(Color(0xFFFFFDF8), Color(0xFFF4ECDA))
    )

    val EmeraldGold = RoyalCardThemeSpec(
        cardGradient = listOf(Color(0xFF0E221B), Color(0xFF131B22)),
        cardBorderNormal = Color(0xFFD4AF37),
        cardBorderFocused = Color(0xFFFFD54F),
        titleColor = Color(0xFFFFFFFF),
        subtitleColor = Color(0xFF9AA8A2),
        priceColor = Color(0xFFF3E5AB),
        oldPriceColor = Color(0xFF7D8A85),
        stepperCapsuleColor = Color(0xFF12231E),
        stepperCapsuleBorder = Color(0x80D4AF37),
        stepperButtonGradient = listOf(Color(0xFFEAD07A), Color(0xFFC69C3A)),
        stepperButtonRimColor = Color(0x80FFFBE6),
        stepperButtonIconColor = Color(0xFF11181B),
        quantityTextColor = Color(0xFFFFFFFF),
        cartBarGradient = listOf(Color(0xFF0E221B), Color(0xFF162420))
    )

    fun fromType(type: RoyalCardThemeType): RoyalCardThemeSpec = when (type) {
        RoyalCardThemeType.CREAM_GOLD -> CreamGold
        RoyalCardThemeType.EMERALD_GOLD -> EmeraldGold
    }
}

/** زر دائري ذهبي للعداد (+ / −) مع تكبير عند الضغط والتركيز. */
@Composable
fun GoldCircleStepButton(
    symbol: String,
    theme: RoyalCardThemeSpec,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.86f
            isFocused -> 1.16f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "goldStepBtnScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1.0f else 0.5f
            }
            .shadow(elevation = 3.dp, shape = CircleShape)
            .background(
                brush = Brush.linearGradient(theme.stepperButtonGradient),
                shape = CircleShape
            )
            .border(
                width = if (isFocused) 1.8.dp else 0.8.dp,
                color = if (isFocused) Color.White else theme.stepperButtonRimColor,
                shape = CircleShape
            )
            .clip(CircleShape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Text(
            text = symbol,
            color = theme.stepperButtonIconColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 18.sp
        )
    }
}

/** شريط العداد: + ثم العدد ثم −، مع اهتزاز وصوت نقرة النظام. */
@Composable
fun RoyalQuantityStepper(
    quantity: Int,
    theme: RoyalCardThemeSpec,
    canIncrease: Boolean,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val capsuleBorder = if (theme.stepperCapsuleBorder != Color.Transparent) {
        Modifier.border(width = 1.1.dp, color = theme.stepperCapsuleBorder, shape = CircleShape)
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(color = theme.stepperCapsuleColor, shape = CircleShape)
            .then(capsuleBorder)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        GoldCircleStepButton(
            symbol = "+",
            theme = theme,
            enabled = canIncrease,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                view.playSoundEffect(SoundEffectConstants.CLICK)
                onIncrement()
            }
        )
        Text(
            text = quantity.toString(),
            color = theme.quantityTextColor,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold
        )
        GoldCircleStepButton(
            symbol = "−",
            theme = theme,
            enabled = quantity > 0,
            onClick = {
                if (quantity > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                    onDecrement()
                }
            }
        )
    }
}
