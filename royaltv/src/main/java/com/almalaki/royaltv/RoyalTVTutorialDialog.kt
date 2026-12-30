package com.almalaki.royaltv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class TutorialSection(val title: String, val body: String)

private val TUTORIAL_SECTIONS = listOf(
    TutorialSection(
        "الشاشة الرئيسية",
        "المربع الكبير يعرض البث المباشر، وتظهر أسفله أيقونات المصادر. اضغط على أي أيقونة لاختيار المصدر."
    ),
    TutorialSection(
        "المتجر",
        "بعد تنشيط المتجر من الخيارات تظهر بطاقات جديدنا والعروض والطلبات."
    ),
    TutorialSection(
        "المتجر الإعلاني",
        "أضف صوراً وفيديوهات تعرض بالتناوب في المربع الكبير. كل صورة تظهر 15 ثانية، والفيديو ينتقل إلى التالي عند انتهائه."
    ),
    TutorialSection(
        "ربط الشاشات",
        "من الخيارات اختر ربط الشاشات. على الهاتف امسح رمز QR الذي يعرضه التلفاز الأساسي، أو اختر الشاشة من قائمة الشاشات القريبة."
    ),
    TutorialSection(
        "إرسال الصور من الهاتف",
        "بعد الاقتران، افتح إدارة المحتوى على الهاتف واختر إضافة من الجهاز، وستُرسل الملفات إلى التلفاز. يجب أن يكون التلفاز مفتوحاً وعلى الشبكة نفسها."
    ),
    TutorialSection(
        "الخيارات",
        "تحتوي على إعدادات القناة، ومؤقت النوم، والاتصال التلقائي، وإدارة الشاشات، وبيانات المتجر، ومشاركة التطبيق."
    ),
    TutorialSection(
        "ملء الشاشة",
        "زر ملء الشاشة في شريط البث يكبّر المحتوى إلى الشاشة كاملة."
    )
)

/** برنامج تعليمي مبسط يشرح وظائف ROYAL TV، ويُفتح من قائمة الخيارات. */
@Composable
fun RoyalTVTutorialDialog(onDismiss: () -> Unit) {
    val gold = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF8A6500) else Color(0xFFD4AF37)
    val pearl = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF1B2930) else Color(0xFFF0E9F5)

    RoyalTVDialogFrame(
        onDismiss = onDismiss,
        title = "برنامج تعليمي",
        subtitle = "شرح مبسط لوظائف ROYAL TV",
        footer = {
            RoyalDialogButton("إغلاق", primary = true, onClick = onDismiss)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            TUTORIAL_SECTIONS.forEach { section ->
                Text(section.title, color = gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(section.body, color = pearl, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}
