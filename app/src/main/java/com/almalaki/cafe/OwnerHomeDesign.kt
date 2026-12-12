package com.almalaki.cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/*
 * واجهة المالك الرئيسية بالتصميم الجديد.
 * الأزرار المرتبطة بوظائف موجودة تفتح الشاشة المناسبة. ما لم يُربط بعد
 * (مفاتيح التصنيفات، الشارات، زر تشغيل المتجر، الحاسبة) معروض للتصميم فقط.
 */

private val OwnerInk = Color(0xFF1F2A24)
private val OwnerMuted = Color(0xFF6B756F)
private val OwnerGreen = Color(0xFF13805F)
private val OwnerCard = Color(0xFFFFFFFF)
private val OwnerLine = Color(0xFFE6E9E4)
private val OwnerChipGreen = Color(0xFFE3F4EC)
private val OwnerChipAmber = Color(0xFFFFF1D6)
private val OwnerChipRed = Color(0xFFFDE4E1)
private val OwnerChipGray = Color(0xFFEEF0EE)

private fun ownerMoney(value: Double): String =
    String.format(Locale.US, "%,.0f", value)

@Composable
fun OwnerHomeDesign(
    restaurantName: String,
    ownerName: String,
    joinCode: String,
    salesStats: AdminSalesStats,
    products: List<Product>,
    onOpenSection: (AdminSection) -> Unit,
    onAddProduct: () -> Unit,
    onShowRestaurantCode: () -> Unit,
    onCopyCode: () -> Unit
) {
    val grouped = products.groupBy { it.category.trim() }.filterKeys { it.isNotEmpty() }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // بطاقة المتجر
        OwnerPanel {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(restaurantName.ifBlank { "المتجر" }, color = OwnerInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(ownerName, color = OwnerMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.width(10.dp))
                OwnerPill(text = "الحساب", onClick = { onOpenSection(AdminSection.ACCOUNT_SETTINGS) })
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OwnerPill(text = "QR", onClick = onShowRestaurantCode)
                Text(
                    text = "رمز المتجر: ${joinCode.ifBlank { "غير متاح" }}",
                    color = OwnerInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    textAlign = TextAlign.End
                )
                OwnerPill(text = "نسخ", onClick = onCopyCode)
            }
        }

        // لوحة اليوم
        Text("لوحة اليوم", color = OwnerInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("ماذا يحدث الآن؟", color = OwnerMuted, fontSize = 12.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OwnerStat(
                title = "إجمالي المبيعات",
                value = "${ownerMoney(salesStats.today)} ل.س",
                footer = "",
                modifier = Modifier.weight(1f),
                onClick = { onOpenSection(AdminSection.SALES) }
            )
            OwnerStat(
                title = "عدد الطلبات",
                value = salesStats.todayOrders.toString(),
                footer = "طلبات اليوم",
                modifier = Modifier.weight(1f),
                onClick = { onOpenSection(AdminSection.ORDERS) }
            )
            OwnerStat(
                title = "الحجوزات القادمة",
                value = "—",
                footer = "اليوم",
                modifier = Modifier.weight(1f),
                onClick = { onOpenSection(AdminSection.RESERVATIONS) }
            )
        }

        // المنتجات والتصنيفات
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("المنتجات والتصنيفات", color = OwnerInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            OwnerPill(text = "إضافة منتج جديد +", filled = true, onClick = onAddProduct)
        }
        OwnerPanel(padding = 0.dp) {
            if (grouped.isEmpty()) {
                Text(
                    "لا توجد منتجات بعد. أضف أول منتج ليظهر هنا.",
                    color = OwnerMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
            grouped.entries.forEachIndexed { index, entry ->
                if (index > 0) OwnerDivider()
                OwnerCategoryRow(
                    name = entry.key,
                    count = entry.value.size,
                    onClick = { onOpenSection(AdminSection.PRODUCTS) }
                )
            }
        }

        // الواجهة والمظهر
        Text("الواجهة والمظهر", color = OwnerInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        OwnerPanel {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OwnerPill(text = "معاينة للزبون", onClick = { onOpenSection(AdminSection.INTERFACE_SETTINGS) })
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("تصميم ومظهر المتجر", color = OwnerInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("الثيم والخلفية والأيقونات والبنرات", color = OwnerMuted, fontSize = 12.sp)
                }
            }
        }

        // التشغيل والعمليات
        Text("التشغيل والعمليات", color = OwnerInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OwnerOperation("الحجوزات", "المواعيد القادمة", Modifier.weight(1f)) { onOpenSection(AdminSection.RESERVATIONS) }
            OwnerOperation("الطلبات الحية", "مباشر", Modifier.weight(1f)) { onOpenSection(AdminSection.ORDERS) }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OwnerOperation("أرشيف الطلبات والمبيعات", "السجل", Modifier.weight(1f)) { onOpenSection(AdminSection.ARCHIVE) }
            OwnerOperation("الأجهزة المرتبطة", "التلفاز", Modifier.weight(1f)) { onOpenSection(AdminSection.ROYAL_TV_DEVICES) }
        }

        // معلومات المتجر
        Text("الإعدادات", color = OwnerInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        OwnerPanel(modifier = Modifier.clickable { onOpenSection(AdminSection.ACCOUNT_SETTINGS) }) {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                Text("معلومات المتجر", color = OwnerInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("اسم المتجر، الحساب، وتغيير كلمة المرور", color = OwnerMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun OwnerPanel(
    modifier: Modifier = Modifier,
    padding: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OwnerCard)
            .border(1.dp, OwnerLine, RoundedCornerShape(18.dp))
            .padding(padding)
    ) {
        content()
    }
}

@Composable
private fun OwnerDivider() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(OwnerLine))
}

@Composable
private fun OwnerPill(text: String, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (filled) Color.White else OwnerInk,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) OwnerGreen else OwnerChipGray)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun OwnerStat(
    title: String,
    value: String,
    footer: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(OwnerCard)
            .border(1.dp, OwnerLine, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(title, color = OwnerMuted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (footer.isNotBlank()) Text(footer, color = OwnerMuted, fontSize = 11.sp)
    }
}

@Composable
private fun OwnerCategoryRow(name: String, count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(name, color = OwnerInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("$count منتجاً", color = OwnerMuted, fontSize = 12.sp)
        }
        Text(
            text = "متوفر",
            color = Color(0xFF0E6B4F),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(OwnerChipGreen)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun OwnerOperation(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(OwnerCard)
            .border(1.dp, OwnerLine, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(14.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(title, color = OwnerInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = OwnerMuted, fontSize = 11.sp)
    }
}

/** ينسخ رمز ربط المتجر إلى الحافظة. */
fun copyJoinCodeToClipboard(context: android.content.Context, code: String) {
    if (code.isBlank()) return
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("join_code", code))
}
