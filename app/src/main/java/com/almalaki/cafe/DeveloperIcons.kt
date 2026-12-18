package com.almalaki.cafe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal val DevBg = Color(0xFFF6F3EC)
internal val DevCard = Color(0xFFFFFFFF)
internal val DevCardRaised = Color(0xFFEEF5F4)
internal val DevLine = Color(0xFFE2E8E6)
internal val DevGold = Color(0xFF0F766E)
internal val DevCream = Color(0xFF13201E)
internal val DevMuted = Color(0xFF6B7A77)
internal val DevGreen = Color(0xFF15803D)
internal val DevBlue = Color(0xFF1D4ED8)
internal val DevAmber = Color(0xFFB45309)
internal val DevRed = Color(0xFFB91C1C)
internal val DevAccentSoft = Color(0xFFD5EEEA)

enum class DevIconKind {
    HOME, KEY, LEDGER, COPY, REFRESH, PAUSE, PLAY, BAN, USERS, CHECK, LOGOUT, CHEVRON, ALERT
}

/** أيقونات خطية ثابتة (بدون حركة) لمركز المطوّر. */
@Composable
fun DevIcon(kind: DevIconKind, tint: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val k = size.width / 24f
        fun q(v: Float) = v * k
        val sw = size.width * 0.09f
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            DevIconKind.HOME -> {
                drawPath(Path().apply {
                    moveTo(q(4f), q(11f)); lineTo(q(12f), q(4f)); lineTo(q(20f), q(11f))
                }, tint, style = st)
                drawPath(Path().apply {
                    moveTo(q(6f), q(10f)); lineTo(q(6f), q(20f)); lineTo(q(18f), q(20f)); lineTo(q(18f), q(10f))
                }, tint, style = st)
                drawPath(Path().apply {
                    moveTo(q(10f), q(20f)); lineTo(q(10f), q(15f)); lineTo(q(14f), q(15f)); lineTo(q(14f), q(20f))
                }, tint, style = st)
            }
            DevIconKind.KEY -> {
                drawCircle(tint, radius = q(4f), center = Offset(q(8f), q(15f)), style = st)
                drawLine(tint, Offset(q(11f), q(12f)), Offset(q(20f), q(3f)), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(q(17f), q(6f)), Offset(q(19f), q(8f)), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(q(14f), q(9f)), Offset(q(16f), q(11f)), strokeWidth = sw, cap = StrokeCap.Round)
            }
            DevIconKind.LEDGER -> {
                drawRoundRect(tint, topLeft = Offset(q(5f), q(3f)), size = Size(q(14f), q(18f)), cornerRadius = CornerRadius(q(2f)), style = st)
                for (y in listOf(8f, 12f, 16f)) {
                    drawLine(tint, Offset(q(9f), q(y)), Offset(q(15f), q(y)), strokeWidth = sw, cap = StrokeCap.Round)
                }
            }
            DevIconKind.COPY -> {
                drawRoundRect(tint, topLeft = Offset(q(4f), q(4f)), size = Size(q(12f), q(12f)), cornerRadius = CornerRadius(q(2f)), style = st)
                drawRoundRect(tint, topLeft = Offset(q(8f), q(8f)), size = Size(q(12f), q(12f)), cornerRadius = CornerRadius(q(2f)), style = st)
            }
            DevIconKind.REFRESH -> {
                drawArc(tint, startAngle = 200f, sweepAngle = 260f, useCenter = false, topLeft = Offset(q(4f), q(4f)), size = Size(q(16f), q(16f)), style = st)
                drawPath(Path().apply {
                    moveTo(q(20f), q(4f)); lineTo(q(20f), q(9f)); lineTo(q(15f), q(9f))
                }, tint, style = st)
            }
            DevIconKind.PAUSE -> {
                drawLine(tint, Offset(q(9f), q(5f)), Offset(q(9f), q(19f)), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
                drawLine(tint, Offset(q(15f), q(5f)), Offset(q(15f), q(19f)), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
            }
            DevIconKind.PLAY -> {
                drawPath(Path().apply {
                    moveTo(q(8f), q(5f)); lineTo(q(19f), q(12f)); lineTo(q(8f), q(19f)); close()
                }, tint, style = st)
            }
            DevIconKind.BAN -> {
                drawCircle(tint, radius = q(8f), center = Offset(q(12f), q(12f)), style = st)
                drawLine(tint, Offset(q(6f), q(6f)), Offset(q(18f), q(18f)), strokeWidth = sw, cap = StrokeCap.Round)
            }
            DevIconKind.USERS -> {
                drawCircle(tint, radius = q(3.5f), center = Offset(q(12f), q(8f)), style = st)
                drawPath(Path().apply {
                    moveTo(q(5f), q(20f))
                    cubicTo(q(5f), q(15f), q(8f), q(13f), q(12f), q(13f))
                    cubicTo(q(16f), q(13f), q(19f), q(15f), q(19f), q(20f))
                }, tint, style = st)
            }
            DevIconKind.CHECK -> {
                drawPath(Path().apply {
                    moveTo(q(5f), q(12f)); lineTo(q(10f), q(17f)); lineTo(q(19f), q(7f))
                }, tint, style = st)
            }
            DevIconKind.LOGOUT -> {
                drawPath(Path().apply {
                    moveTo(q(14f), q(4f)); lineTo(q(6f), q(4f)); lineTo(q(6f), q(20f)); lineTo(q(14f), q(20f))
                }, tint, style = st)
                drawLine(tint, Offset(q(10f), q(12f)), Offset(q(21f), q(12f)), strokeWidth = sw, cap = StrokeCap.Round)
                drawPath(Path().apply {
                    moveTo(q(17f), q(8f)); lineTo(q(21f), q(12f)); lineTo(q(17f), q(16f))
                }, tint, style = st)
            }
            DevIconKind.CHEVRON -> {
                drawPath(Path().apply {
                    moveTo(q(14f), q(6f)); lineTo(q(8f), q(12f)); lineTo(q(14f), q(18f))
                }, tint, style = st)
            }
            DevIconKind.ALERT -> {
                drawCircle(tint, radius = q(9f), center = Offset(q(12f), q(12f)), style = st)
                drawLine(tint, Offset(q(12f), q(7f)), Offset(q(12f), q(13f)), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(tint, radius = q(1.2f), center = Offset(q(12f), q(16.5f)))
            }
        }
    }
}
