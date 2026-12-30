package com.almalaki.royaltv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** شارات المنتج فوق صورته: جديد، ونسبة الخصم، ومميز، ونفدت الكمية. */
@Composable
internal fun BoxScope.RoyalTVProductBadges(product: RoyalTVStoreProduct) {
    if (product.isNewNow()) {
        RoyalTVBadge(
            text = "✨ جديد",
            brush = Brush.linearGradient(listOf(Color(0xFF00C896), Color(0xFF0095FF))),
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
        )
    }
    if (product.hasDiscount) {
        RoyalTVBadge(
            text = "-${product.discountPercent}%",
            brush = Brush.linearGradient(listOf(Color(0xFFFF3B5C), Color(0xFFFF7A45))),
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
        )
    }
    if (product.isFeatured) {
        RoyalTVBadge(
            text = "★ مميز",
            brush = Brush.linearGradient(listOf(Color(0xFFD4AF37), Color(0xFFF3E5AB))),
            textColor = Color(0xFF15192B),
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
        )
    }
    if (!product.isAvailable) {
        RoyalTVBadge(
            text = "نفدت الكمية",
            brush = Brush.linearGradient(listOf(Color(0xCC2C3246), Color(0xCC2C3246))),
            border = true,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
private fun RoyalTVBadge(
    text: String,
    brush: Brush,
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    border: Boolean = false
) {
    Text(
        text = text,
        color = textColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(brush)
            .then(if (border) Modifier.border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(50)) else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
