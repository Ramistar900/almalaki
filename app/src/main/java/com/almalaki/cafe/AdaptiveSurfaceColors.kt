package com.almalaki.cafe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** ألوان سطح تتبع الثيم النشط (الخلفية، البطاقة، الزر، الحدود) وتختار لون النص بالتباين. */
data class AdaptiveSurfaceColors(
    val page: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val soft: Color,
    val brand: Color,
    val onBrand: Color,
    val brandTint: Color,
    val pageInk: Color
)

private val LightInk = Color(0xFF1E293B)

/** نص أبيض على الألوان الداكنة وداكن على الفاتحة. */
private fun contrastOn(background: Color): Color =
    if (background.luminance() < 0.5f) Color.White else LightInk

@Composable
fun rememberAdaptiveSurfaceColors(): AdaptiveSurfaceColors {
    val appearance = LocalRoyalAppearanceSettings.current
    return remember(
        appearance.backgroundStart,
        appearance.cardColor,
        appearance.buttonColor
    ) {
        val page = Color(appearance.backgroundStart)
        val card = Color(appearance.cardColor)
        val brand = Color(appearance.buttonColor)
        val ink = contrastOn(card)
        AdaptiveSurfaceColors(
            page = page,
            card = card,
            ink = ink,
            muted = ink.copy(alpha = 0.62f),
            line = ink.copy(alpha = 0.14f),
            soft = ink.copy(alpha = 0.05f),
            brand = brand,
            onBrand = contrastOn(brand),
            brandTint = brand.copy(alpha = 0.12f),
            pageInk = contrastOn(page)
        )
    }
}
