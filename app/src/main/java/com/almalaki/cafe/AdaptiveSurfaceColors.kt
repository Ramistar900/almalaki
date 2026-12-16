package com.almalaki.cafe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/** ألوان الهوية البصرية الثابتة للفاتورة وتأكيد الطلب والسلة (لا تتبع الثيم). */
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

@Composable
fun rememberAdaptiveSurfaceColors(): AdaptiveSurfaceColors {
    return remember {
        val ink = Color(0xFF1E293B)
        AdaptiveSurfaceColors(
            page = Color(0xFFF4F6F8),
            card = Color(0xFFFFFFFF),
            ink = ink,
            muted = Color(0xFF64748B),
            line = Color(0xFFE2E8F0),
            soft = Color(0xFFF8FAFC),
            brand = Color(0xFF1A5F63),
            onBrand = Color(0xFFFFFFFF),
            brandTint = Color(0xFFF0FDFA),
            pageInk = ink
        )
    }
}
