package com.almalaki.cafe

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * أيقونات خطية موحّدة لشاشة الإعدادات والقائمة الجانبية.
 * لكل أيقونة حركة خاصة بوظيفتها، تُشغَّل عند الضغط عليها.
 */
enum class RoyalSettingsGlyph(val durationMs: Int) {
    PROFILE(600),
    RECEIPT(800),
    MOON(700),
    SUN(800),
    PALETTE(800),
    FONT(650),
    BELL(900),
    INFO(600),
    LOCK(500),
    MAIL(700),
    STORE(700),
    GEAR(800),
    SHIELD(700),
    CLIPBOARD(500),
    CHAT(600)
}

/** عداد يزداد عند كل ضغطة على العنصر، فتعيد الأيقونة تشغيل حركتها. */
@Composable
fun rememberRoyalPressCounter(source: MutableInteractionSource): Int {
    var count by remember { mutableStateOf(0) }
    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) count++
        }
    }
    return count
}

@Composable
fun RoyalSettingsGraphic(
    glyph: RoyalSettingsGlyph,
    trigger: Int,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier.size(43.dp)
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = glyph.durationMs, easing = FastOutSlowInEasing)
            )
        }
    }
    val t = progress.value
    Box(
        modifier = modifier.background(background, RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { applyRoyalGlyphMotion(glyph, t) }
        ) {
            drawRoyalGlyph(glyph, tint)
        }
    }
}

/** كل وظيفة لها حركة مختلفة؛ عند t = 1 تكون الأيقونة في وضعها الطبيعي. */
private fun GraphicsLayerScope.applyRoyalGlyphMotion(glyph: RoyalSettingsGlyph, t: Float) {
    val pi = Math.PI.toFloat()
    when (glyph) {
        RoyalSettingsGlyph.GEAR -> rotationZ = t * 360f
        RoyalSettingsGlyph.SUN -> rotationZ = t * 180f
        RoyalSettingsGlyph.MOON -> rotationZ = -sin(t * pi) * 18f
        RoyalSettingsGlyph.BELL -> rotationZ = sin(t * 6f * pi) * 22f * (1f - t)
        RoyalSettingsGlyph.PALETTE -> rotationZ = sin(t * 4f * pi) * 12f
        RoyalSettingsGlyph.FONT -> {
            val s = 1f + sin(t * pi) * 0.22f
            scaleX = s
            scaleY = s
        }
        RoyalSettingsGlyph.INFO -> {
            val s = 1f + sin(t * pi) * 0.18f
            scaleX = s
            scaleY = s
        }
        RoyalSettingsGlyph.LOCK -> translationX = sin(t * 8f * pi) * 4f * (1f - t)
        RoyalSettingsGlyph.MAIL -> translationY = -sin(t * pi) * 6f
        RoyalSettingsGlyph.STORE -> translationY = -sin(t * pi) * 6f
        RoyalSettingsGlyph.PROFILE -> translationY = -sin(t * 2f * pi) * 4f
        RoyalSettingsGlyph.RECEIPT -> {
            rotationY = t * 360f
            cameraDistance = 14f
        }
        RoyalSettingsGlyph.SHIELD -> {
            val s = 1f + sin(t * pi) * 0.12f
            scaleX = s
            scaleY = s
        }
        RoyalSettingsGlyph.CLIPBOARD -> rotationZ = sin(t * 4f * pi) * 8f
        RoyalSettingsGlyph.CHAT -> translationY = -abs(sin(t * 2f * pi)) * 6f
    }
}

private fun DrawScope.drawRoyalGlyph(glyph: RoyalSettingsGlyph, color: Color) {
    val w = size.width
    val h = size.height
    fun X(f: Float) = w * f
    fun Y(f: Float) = h * f
    val sw = w * 0.075f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fill = Stroke(width = sw) // used only for shape-only fills below
    val center = Offset(X(0.5f), Y(0.5f))

    when (glyph) {
        RoyalSettingsGlyph.PROFILE -> {
            drawCircle(color, radius = w * 0.17f, center = Offset(X(0.5f), Y(0.36f)), style = stroke)
            drawArc(
                color = color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(X(0.2f), Y(0.5f)),
                size = Size(w * 0.6f, h * 0.7f),
                style = stroke
            )
        }

        RoyalSettingsGlyph.RECEIPT -> {
            val path = Path().apply {
                moveTo(X(0.24f), Y(0.1f))
                lineTo(X(0.76f), Y(0.1f))
                lineTo(X(0.76f), Y(0.9f))
                for (i in 0 until 4) {
                    val x = 0.76f - 0.13f * (i + 1)
                    lineTo(X(x), Y(if (i % 2 == 0) 0.82f else 0.9f))
                }
                close()
            }
            drawPath(path, color, style = stroke)
            for (y in listOf(0.34f, 0.5f, 0.66f)) {
                drawLine(color, Offset(X(0.36f), Y(y)), Offset(X(0.64f), Y(y)), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }

        RoyalSettingsGlyph.MOON -> {
            drawArc(
                color = color,
                startAngle = 50f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(X(0.16f), Y(0.16f)),
                size = Size(w * 0.68f, h * 0.68f),
                style = stroke
            )
            drawCircle(color, radius = w * 0.05f, center = Offset(X(0.78f), Y(0.24f)))
        }

        RoyalSettingsGlyph.SUN -> {
            drawCircle(color, radius = w * 0.16f, center = center, style = stroke)
            for (i in 0 until 8) {
                val a = Math.toRadians((i * 45).toDouble())
                val c = cos(a).toFloat()
                val s = sin(a).toFloat()
                drawLine(
                    color,
                    Offset(X(0.5f + c * 0.3f), Y(0.5f + s * 0.3f)),
                    Offset(X(0.5f + c * 0.43f), Y(0.5f + s * 0.43f)),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
        }

        RoyalSettingsGlyph.PALETTE -> {
            drawCircle(color, radius = w * 0.38f, center = center, style = stroke)
            drawCircle(color, radius = w * 0.06f, center = Offset(X(0.36f), Y(0.4f)))
            drawCircle(color, radius = w * 0.06f, center = Offset(X(0.52f), Y(0.3f)))
            drawCircle(color, radius = w * 0.06f, center = Offset(X(0.66f), Y(0.46f)))
        }

        RoyalSettingsGlyph.FONT -> {
            drawLine(color, Offset(X(0.1f), Y(0.86f)), Offset(X(0.3f), Y(0.16f)), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(X(0.3f), Y(0.16f)), Offset(X(0.5f), Y(0.86f)), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(X(0.18f), Y(0.6f)), Offset(X(0.42f), Y(0.6f)), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(color, radius = w * 0.11f, center = Offset(X(0.74f), Y(0.66f)), style = fill)
            drawLine(color, Offset(X(0.85f), Y(0.5f)), Offset(X(0.85f), Y(0.8f)), strokeWidth = sw, cap = StrokeCap.Round)
        }

        RoyalSettingsGlyph.BELL -> {
            val path = Path().apply {
                moveTo(X(0.28f), Y(0.7f))
                cubicTo(X(0.28f), Y(0.32f), X(0.36f), Y(0.2f), X(0.5f), Y(0.2f))
                cubicTo(X(0.64f), Y(0.2f), X(0.72f), Y(0.32f), X(0.72f), Y(0.7f))
                lineTo(X(0.8f), Y(0.8f))
                lineTo(X(0.2f), Y(0.8f))
                close()
            }
            drawPath(path, color, style = stroke)
            drawCircle(color, radius = w * 0.06f, center = Offset(X(0.5f), Y(0.88f)))
        }

        RoyalSettingsGlyph.INFO -> {
            drawCircle(color, radius = w * 0.39f, center = center, style = stroke)
            drawCircle(color, radius = w * 0.05f, center = Offset(X(0.5f), Y(0.3f)))
            drawLine(color, Offset(X(0.5f), Y(0.44f)), Offset(X(0.5f), Y(0.72f)), strokeWidth = sw, cap = StrokeCap.Round)
        }

        RoyalSettingsGlyph.LOCK -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(X(0.22f), Y(0.44f)),
                size = Size(w * 0.56f, h * 0.42f),
                cornerRadius = CornerRadius(w * 0.06f),
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(X(0.32f), Y(0.16f)),
                size = Size(w * 0.36f, h * 0.44f),
                style = stroke
            )
            drawCircle(color, radius = w * 0.05f, center = Offset(X(0.5f), Y(0.62f)))
        }

        RoyalSettingsGlyph.MAIL -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(X(0.12f), Y(0.24f)),
                size = Size(w * 0.76f, h * 0.52f),
                cornerRadius = CornerRadius(w * 0.06f),
                style = stroke
            )
            val path = Path().apply {
                moveTo(X(0.12f), Y(0.28f))
                lineTo(X(0.5f), Y(0.56f))
                lineTo(X(0.88f), Y(0.28f))
            }
            drawPath(path, color, style = stroke)
        }

        RoyalSettingsGlyph.STORE -> {
            val awning = Path().apply {
                moveTo(X(0.14f), Y(0.4f))
                lineTo(X(0.22f), Y(0.18f))
                lineTo(X(0.78f), Y(0.18f))
                lineTo(X(0.86f), Y(0.4f))
                close()
            }
            drawPath(awning, color, style = stroke)
            val body = Path().apply {
                moveTo(X(0.22f), Y(0.4f))
                lineTo(X(0.22f), Y(0.84f))
                lineTo(X(0.78f), Y(0.84f))
                lineTo(X(0.78f), Y(0.4f))
            }
            drawPath(body, color, style = stroke)
            drawRect(color, topLeft = Offset(X(0.44f), Y(0.6f)), size = Size(w * 0.12f, h * 0.24f), style = stroke)
        }

        RoyalSettingsGlyph.GEAR -> {
            drawCircle(color, radius = w * 0.28f, center = center, style = stroke)
            for (i in 0 until 8) {
                val a = Math.toRadians((i * 45).toDouble())
                val c = cos(a).toFloat()
                val s = sin(a).toFloat()
                drawLine(
                    color,
                    Offset(X(0.5f + c * 0.28f), Y(0.5f + s * 0.28f)),
                    Offset(X(0.5f + c * 0.42f), Y(0.5f + s * 0.42f)),
                    strokeWidth = sw * 1.5f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(color, radius = w * 0.1f, center = center, style = stroke)
        }

        RoyalSettingsGlyph.SHIELD -> {
            val shield = Path().apply {
                moveTo(X(0.5f), Y(0.12f))
                lineTo(X(0.82f), Y(0.24f))
                lineTo(X(0.82f), Y(0.5f))
                cubicTo(X(0.82f), Y(0.72f), X(0.66f), Y(0.86f), X(0.5f), Y(0.92f))
                cubicTo(X(0.34f), Y(0.86f), X(0.18f), Y(0.72f), X(0.18f), Y(0.5f))
                lineTo(X(0.18f), Y(0.24f))
                close()
            }
            drawPath(shield, color, style = stroke)
            val check = Path().apply {
                moveTo(X(0.36f), Y(0.5f))
                lineTo(X(0.46f), Y(0.6f))
                lineTo(X(0.66f), Y(0.4f))
            }
            drawPath(check, color, style = stroke)
        }

        RoyalSettingsGlyph.CLIPBOARD -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(X(0.22f), Y(0.18f)),
                size = Size(w * 0.56f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.08f),
                style = stroke
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(X(0.38f), Y(0.1f)),
                size = Size(w * 0.24f, h * 0.14f),
                cornerRadius = CornerRadius(w * 0.04f),
                style = stroke
            )
            for (y in listOf(0.42f, 0.58f, 0.74f)) {
                drawLine(color, Offset(X(0.34f), Y(y)), Offset(X(0.6f), Y(y)), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }

        RoyalSettingsGlyph.CHAT -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(X(0.14f), Y(0.22f)),
                size = Size(w * 0.58f, h * 0.44f),
                cornerRadius = CornerRadius(w * 0.12f),
                style = stroke
            )
            val tail = Path().apply {
                moveTo(X(0.3f), Y(0.66f))
                lineTo(X(0.3f), Y(0.84f))
                lineTo(X(0.48f), Y(0.66f))
            }
            drawPath(tail, color, style = stroke)
            for (x in listOf(0.3f, 0.43f, 0.56f)) {
                drawCircle(color, radius = w * 0.035f, center = Offset(X(x), Y(0.44f)))
            }
        }
    }
}

/**
 * أيقونة القائمة الثلاثية: تتحرك الخطوط عند الضغط كتموّج أنيق، ثم تعود إلى وضعها.
 */
@Composable
fun RoyalMenuGlyph(
    trigger: Int,
    tint: Color,
    modifier: Modifier = Modifier.size(27.dp)
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
        }
    }
    val t = progress.value
    val pi = Math.PI.toFloat()
    val wave = sin(t * pi)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = h * 0.1f
        val cap = StrokeCap.Round
        // الخط العلوي ينزاح يميناً، والسفلي يساراً، والأوسط يتمدد.
        val topShift = wave * w * 0.1f
        val bottomShift = -wave * w * 0.1f
        val midStart = w * (0.3f - wave * 0.12f)
        drawLine(tint, Offset(w * 0.14f + topShift, h * 0.22f), Offset(w * 0.86f + topShift, h * 0.22f), strokeWidth = sw, cap = cap)
        drawLine(tint, Offset(midStart, h * 0.5f), Offset(w * 0.86f, h * 0.5f), strokeWidth = sw, cap = cap)
        drawLine(tint, Offset(w * 0.14f + bottomShift, h * 0.78f), Offset(w * 0.86f + bottomShift, h * 0.78f), strokeWidth = sw, cap = cap)
    }
}
