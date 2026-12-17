package com.almalaki.cafe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal val AuthGold = Color(0xFFD4AF37)
internal val AuthGoldLight = Color(0xFFF2D675)
internal val AuthGoldDeep = Color(0xFF9C7A22)
internal val AuthInk = Color(0xFFF5F0E5)
internal val AuthMuted = Color(0xFF9A9486)
internal val AuthCyan = Color(0xFF35D6D0)

private val AuthBackdrop = Brush.radialGradient(
    colors = listOf(Color(0x33D4AF37), Color(0xFF12110E), Color(0xFF070706)),
    radius = 900f
)

/** بطاقة الحوار الموحّدة لبوابة حساب العميل. */
@Composable
internal fun AuthDialog(
    onDismiss: () -> Unit,
    title: String,
    footerText: String,
    onFooter: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(26.dp))
                .background(AuthBackdrop)
                .border(1.dp, AuthGold.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthCrown(width = 64.dp, height = 40.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = TextStyle(
                    brush = Brush.verticalGradient(listOf(AuthGoldLight, AuthGold)),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
            Spacer(modifier = Modifier.height(14.dp))
            AuthLink(label = footerText, color = AuthGold, onClick = onFooter)
        }
    }
}

@Composable
internal fun AuthMutedText(text: String) {
    Text(
        text = text,
        color = AuthMuted,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: @Composable () -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    var showPassword by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2A24), Color(0xFF1C1B17))))
            .border(1.5.dp, AuthGold, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = AuthGold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = AuthInk, fontSize = 16.sp, textAlign = TextAlign.End),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = if (isPassword && !showPassword) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                cursorBrush = SolidColor(AuthGold),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (isPassword) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clickable { showPassword = !showPassword },
                contentAlignment = Alignment.Center
            ) {
                AuthEyeIcon()
            }
        }
    }
}

@Composable
internal fun AuthPrimaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(26.dp), ambientColor = AuthGold, spotColor = AuthGold)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(listOf(AuthGoldLight, AuthGold, AuthGoldDeep)))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = Color(0xFF1A1A1A), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun AuthOutlineButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .border(1.dp, AuthGold.copy(alpha = 0.75f), RoundedCornerShape(25.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = AuthInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun AuthProviderButton(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2A24), Color(0xFF1C1B17))))
            .border(1.5.dp, AuthGold, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        Text(text = label, color = AuthInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.width(12.dp))
        icon()
    }
}

@Composable
internal fun AuthLink(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (enabled) color else color.copy(alpha = 0.4f),
        fontSize = 15.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp)
    )
}

@Composable
internal fun AuthCrown(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    Canvas(modifier = Modifier.size(width = width, height = height)) {
        val w = size.width
        val h = size.height
        val crown = Path().apply {
            moveTo(w * 0.06f, h * 0.22f)
            lineTo(w * 0.3f, h * 0.52f)
            lineTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.7f, h * 0.52f)
            lineTo(w * 0.94f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.84f)
            lineTo(w * 0.16f, h * 0.84f)
            close()
        }
        val brush = Brush.verticalGradient(listOf(AuthGoldLight, AuthGold, AuthGoldDeep))
        drawPath(crown, brush)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(w * 0.14f, h * 0.84f),
            size = Size(w * 0.72f, h * 0.12f),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
        listOf(0.06f to 0.22f, 0.5f to 0.06f, 0.94f to 0.22f).forEach { (x, y) ->
            drawCircle(AuthGoldLight, radius = w * 0.045f, center = Offset(w * x, h * y))
        }
    }
}

@Composable
internal fun AuthEnvelopeIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(
            color = AuthGold,
            topLeft = Offset(w * 0.08f, h * 0.22f),
            size = Size(w * 0.84f, h * 0.56f),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = stroke
        )
        drawPath(
            Path().apply {
                moveTo(w * 0.08f, h * 0.24f)
                lineTo(w * 0.5f, h * 0.56f)
                lineTo(w * 0.92f, h * 0.24f)
            },
            AuthGold,
            style = stroke
        )
    }
}

@Composable
internal fun AuthLockIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = AuthGold,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.3f, h * 0.1f),
            size = Size(w * 0.4f, h * 0.5f),
            style = stroke
        )
        drawRoundRect(
            color = AuthGold,
            topLeft = Offset(w * 0.2f, h * 0.42f),
            size = Size(w * 0.6f, h * 0.48f),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = stroke
        )
    }
}

@Composable
internal fun AuthEyeIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        drawPath(
            Path().apply {
                moveTo(w * 0.05f, h * 0.5f)
                quadraticBezierTo(w * 0.5f, h * -0.05f, w * 0.95f, h * 0.5f)
                quadraticBezierTo(w * 0.5f, h * 1.05f, w * 0.05f, h * 0.5f)
                close()
            },
            AuthMuted,
            style = stroke
        )
        drawCircle(AuthMuted, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
    }
}
