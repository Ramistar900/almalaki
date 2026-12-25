package com.almalaki.royaltv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// نافذة موحّدة بنفس هوية قائمة الخيارات: بطاقة داكنة، عنوان ذهبي، زر إغلاق دائري، أزرار كبسولية.
private val FrameGoldDark = Color(0xFFD4AF37)
private val FrameGoldSolid = Color(0xFFE7C36B)
private val FrameBorder = Color(0x66D4AF37)
private val FrameButtonText = Color(0xFF1A1206)

private val FrameBackground: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFF7F9FB) else Color(0xFF080C12)
private val FrameText: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF17232B) else Color(0xFFDCE5EE)
private val FrameMuted: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF4A5A66) else Color(0xFF9AA8B6)
private val FrameGold: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF8A6500) else FrameGoldDark

@Composable
internal fun RoyalTVDialogFrame(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    dismissOnOutsideClick: Boolean = true,
    footer: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = dismissOnOutsideClick,
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .clip(RoundedCornerShape(22.dp))
                .background(FrameBackground)
                .border(1.dp, FrameBorder, RoundedCornerShape(22.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = FrameGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, color = FrameMuted, fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.dp, FrameGold, CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    RoyalTVIcon(
                        name = "close",
                        tint = FrameGold,
                        modifier = Modifier.size(16.dp),
                        contentDescription = "إغلاق"
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                footer()
            }
        }
    }
}

// زر كبسولي: الأساسي ذهبي ممتلئ، والثانوي بإطار ذهبي شفاف.
@Composable
internal fun RoyalDialogButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (primary) FrameGoldSolid else Color.Transparent)
            .border(1.dp, if (primary) FrameGoldSolid else FrameBorder, RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (primary) FrameButtonText else FrameText,
            fontWeight = if (primary) FontWeight.Bold else FontWeight.Normal
        )
    }
}

// بطاقة قسم داخل النافذة: خلفية داكنة وإطار ذهبي خفيف.
@Composable
internal fun RoyalDialogCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFE8EEF2) else Color(0xFF161C26))
            .border(1.dp, FrameBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}
