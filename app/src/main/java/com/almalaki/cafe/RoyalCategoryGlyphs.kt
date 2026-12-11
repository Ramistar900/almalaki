package com.almalaki.cafe

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/*
 * ============================================================
 * أيقونات التصنيفات الرسومية المتحركة
 * ============================================================
 * - رسم متجهي بالكامل، لذلك يتبع لون الثيم من إعدادات الأيقونات.
 * - لكل أيقونة حركة خفيفة خاصة بها:
 *   القهوة: بخار يصعد من الكوب، والكوب يتأرجح قليلاً.
 *   المشروبات والعصائر: السكّة تتمايل، والفقاعات تصعد.
 *   الحلويات: الكرزة تتأرجح بخفة.
 *   الطعام: الشوكة والسكين تتأرجحان.
 *   الكل: المربعات الأربعة تتوهج بالتناوب.
 * ============================================================
 */

/** تصنيف المتجر يستخدم صورة المتجر بدلاً من الرسم المتحرك. */
fun royalIsStoreCategory(category: String): Boolean {
    val value = category.trim().lowercase(Locale.ROOT)
    return listOf("المتجر", "متجر", "store", "shop", "سوبرماركت", "supermarket").any { value.contains(it, ignoreCase = true) }
}

/** يختار أيقونة التصنيف الرسومية بحسب اسمه. */
@Composable
fun RoyalCategoryGlyph(
    category: String,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    val appearance = LocalRoyalAppearanceSettings.current
    val isAll = royalFoodIconResource(category) == R.drawable.royal_customer_category_all_animated
    val key = if (isAll) RoyalIcon.PRODUCTS else royalFoodAppearanceIcon(category)
    val color = Color(appearance.iconColors[key.name] ?: appearance.iconColor)

    val transition = rememberInfiniteTransition(label = "royal_category_glyph")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "royal_category_glyph_phase"
    )

    Canvas(modifier = modifier.size(iconSize)) {
        val u = this.size.minDimension / 24f
        when {
            isAll -> drawGridGlyph(t, color, u)
            key == RoyalIcon.COFFEE -> drawCoffeeGlyph(t, color, u)
            key == RoyalIcon.DRINK || key == RoyalIcon.JUICE -> drawGlassGlyph(t, color, u)
            key == RoyalIcon.DESSERT -> drawCupcakeGlyph(t, color, u)
            else -> drawCutleryGlyph(t, color, u)
        }
    }
}

private const val TAU = 2f * PI.toFloat()

private fun pt(x: Float, y: Float, u: Float) = Offset(x * u, y * u)

private fun strokeOf(u: Float) = Stroke(
    width = 1.8f * u,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round
)

/** القهوة: كوب بخار يصعد منه، والكوب يتأرجح قليلاً. */
private fun DrawScope.drawCoffeeGlyph(t: Float, color: Color, u: Float) {
    val bob = sin(t * TAU) * 0.5f
    translate(top = bob * u) {
        val cup = Path().apply {
            moveTo(4f * u, 9f * u)
            lineTo(16f * u, 9f * u)
            lineTo(15f * u, 15f * u)
            quadraticBezierTo(14.6f * u, 18.5f * u, 11f * u, 18.5f * u)
            lineTo(9f * u, 18.5f * u)
            quadraticBezierTo(5.4f * u, 18.5f * u, 5f * u, 15f * u)
            close()
        }
        drawPath(cup, color, style = strokeOf(u))
        val handle = Path().apply {
            moveTo(16f * u, 10.5f * u)
            cubicTo(19.5f * u, 10.5f * u, 19.5f * u, 14.5f * u, 16f * u, 14.5f * u)
        }
        drawPath(handle, color, style = strokeOf(u))
        drawLine(
            color = color,
            start = pt(3f, 20.5f, u),
            end = pt(17f, 20.5f, u),
            strokeWidth = 1.8f * u,
            cap = StrokeCap.Round
        )
    }
    for (i in 0 until 3) {
        val p = (t + i / 3f) % 1f
        val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        val x = 6f + i * 4f
        val dy = -p * 2.5f
        val steam = Path().apply {
            moveTo(x * u, (7f + dy) * u)
            cubicTo((x - 1.3f) * u, (6f + dy) * u, (x + 1.3f) * u, (4.5f + dy) * u, x * u, (3f + dy) * u)
        }
        drawPath(steam, color.copy(alpha = alpha * 0.85f), style = strokeOf(u))
    }
}

/** المشروبات والعصائر: كأس، سكّة تتمايل، وفقاعات تصعد. */
private fun DrawScope.drawGlassGlyph(t: Float, color: Color, u: Float) {
    val sway = sin(t * TAU)
    val glass = Path().apply {
        moveTo(5f * u, 4f * u)
        lineTo(19f * u, 4f * u)
        lineTo(16.8f * u, 20f * u)
        lineTo(7.2f * u, 20f * u)
        close()
    }
    val level = 9f + sway * 0.4f
    val liquid = Path().apply {
        moveTo(6.4f * u, level * u)
        lineTo(17.6f * u, level * u)
        lineTo(16.8f * u, 20f * u)
        lineTo(7.2f * u, 20f * u)
        close()
    }
    drawPath(liquid, color.copy(alpha = 0.35f))
    drawPath(glass, color, style = strokeOf(u))
    for (i in 0 until 2) {
        val p = (t + i * 0.5f) % 1f
        val x = 10f + i * 3f
        val y = 17f - p * 6f
        drawCircle(
            color = color.copy(alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)),
            radius = 0.9f * u,
            center = pt(x, y, u)
        )
    }
    rotate(degrees = sway * 8f, pivot = pt(15f, 4f, u)) {
        drawLine(
            color = color,
            start = pt(15f, 4f, u),
            end = pt(17.5f, 1.5f, u),
            strokeWidth = 1.8f * u,
            cap = StrokeCap.Round
        )
    }
}

/** الحلويات: قالب كب كيك، كريمة، وكرزة تتأرجح. */
private fun DrawScope.drawCupcakeGlyph(t: Float, color: Color, u: Float) {
    val s = sin(t * TAU)
    val wrapper = Path().apply {
        moveTo(6f * u, 13f * u)
        lineTo(18f * u, 13f * u)
        lineTo(16.5f * u, 20f * u)
        lineTo(7.5f * u, 20f * u)
        close()
    }
    drawPath(wrapper, color, style = strokeOf(u))
    for (x in listOf(9.5f, 12f, 14.5f)) {
        drawLine(
            color = color.copy(alpha = 0.6f),
            start = pt(x, 13.5f, u),
            end = pt(x + (x - 12f) * 0.1f, 19.5f, u),
            strokeWidth = 1.2f * u,
            cap = StrokeCap.Round
        )
    }
    val frosting = Path().apply {
        moveTo(4.5f * u, 13f * u)
        cubicTo(4.5f * u, 6f * u, 19.5f * u, 6f * u, 19.5f * u, 13f * u)
        close()
    }
    drawPath(frosting, color, style = strokeOf(u))
    drawCircle(color = color, radius = 1.6f * u, center = pt(12f, 4.5f + s * 0.8f, u))
}

/** الطعام: شوكة وسكين تتأرجحان بخفة حول المركز. */
private fun DrawScope.drawCutleryGlyph(t: Float, color: Color, u: Float) {
    val angle = sin(t * TAU) * 6f
    rotate(degrees = angle, pivot = pt(12f, 12f, u)) {
        val fork = Path().apply {
            moveTo(5.5f * u, 3f * u)
            lineTo(5.5f * u, 8f * u)
            quadraticBezierTo(7f * u, 10f * u, 8.5f * u, 8f * u)
            lineTo(8.5f * u, 3f * u)
        }
        drawPath(fork, color, style = strokeOf(u))
        drawLine(
            color = color,
            start = pt(7f, 10f, u),
            end = pt(7f, 21f, u),
            strokeWidth = 1.8f * u,
            cap = StrokeCap.Round
        )
        val knife = Path().apply {
            moveTo(17f * u, 21f * u)
            lineTo(17f * u, 3f * u)
            quadraticBezierTo(20f * u, 5f * u, 20f * u, 10f * u)
            lineTo(17f * u, 11f * u)
        }
        drawPath(knife, color, style = strokeOf(u))
    }
}

/** الكل: أربع مربعات تتوهج بالتناوب. */
private fun DrawScope.drawGridGlyph(t: Float, color: Color, u: Float) {
    val cells = listOf(pt(4f, 4f, u), pt(13f, 4f, u), pt(4f, 13f, u), pt(13f, 13f, u))
    cells.forEachIndexed { i, pos ->
        val p = (t + i * 0.25f) % 1f
        val wave = (sin(p * TAU) + 1f) / 2f
        drawRoundRect(
            color = color.copy(alpha = 0.45f + 0.55f * wave),
            topLeft = pos,
            size = Size(7f * u, 7f * u),
            cornerRadius = CornerRadius(1.5f * u),
            style = strokeOf(u)
        )
    }
}
