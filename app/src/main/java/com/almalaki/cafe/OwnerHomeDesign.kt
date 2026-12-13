package com.almalaki.cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * الرئيسية للمالك بالتصميم المعتمد. كل عنصر يعرض بيانات حقيقية أو يفتح الشاشة المرتبطة به.
 */

private val OwnerMuted = Color(0xFF6B756F)
private val OwnerLine = Color(0xFFE6E9E4)
private val OwnerChipBg = Color(0xFFF1F3F1)
private val OwnerChipGreenBg = Color(0xFFE3F4EC)
private val OwnerChipGreenText = Color(0xFF13805F)
private val OwnerChipAmberBg = Color(0xFFFFF1D6)
private val OwnerChipAmberText = Color(0xFFB7791F)
private val OwnerChipRedBg = Color(0xFFFDE4E1)
private val OwnerChipRedText = Color(0xFFC0392B)
private val OwnerNewBg = Color(0xFFE6F0FB)
private val OwnerNewText = Color(0xFF2B6CB0)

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
    onCopyCode: () -> Unit,
    storeOpen: Boolean = true,
    onToggleStore: (Boolean) -> Unit = {},
    newOrdersCount: Int = 0,
    hiddenCategories: Set<String> = emptySet(),
    onToggleCategory: (String, Boolean) -> Unit = { _, _ -> },
    showBadges: Boolean = true,
    onToggleBadges: (Boolean) -> Unit = {}
) {
    var calculatorOpen by remember { mutableStateOf(false) }
    val grouped = products.groupBy { it.category.trim() }.filterKeys { it.isNotEmpty() }
    val todayDate = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date())
    val average = if (salesStats.todayOrders > 0) salesStats.today / salesStats.todayOrders else 0.0

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // بطاقة المتجر
        OwnerPanel {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(50)).background(OwnerChipBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(ownerInitial(restaurantName), color = OwnerInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(restaurantName, color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(ownerName, color = OwnerMuted, fontSize = 12.sp, maxLines = 1)
                }
                OwnerPill(text = if (newOrdersCount > 0) "الطلبات الجديدة ($newOrdersCount)" else "الطلبات", onClick = { onOpenSection(AdminSection.ORDERS) })
            }
            OwnerDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Switch(
                    checked = storeOpen,
                    onCheckedChange = onToggleStore,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = OwnerGreen,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFD5DAD6),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (storeOpen) "المتجر مفتوح للطلبات" else "المتجر مغلق للطلبات",
                    color = if (storeOpen) OwnerGreen else OwnerChipRedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            OwnerDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OwnerPill(text = "QR", onClick = onShowRestaurantCode)
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (joinCode.isBlank()) "رمز المتجر: غير متوفر" else "رمز المتجر: $joinCode",
                    color = OwnerInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                OwnerPill(text = "نسخ", onClick = onCopyCode)
            }
        }

        // لوحة اليوم
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Text("لوحة اليوم ($todayDate)", color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("ماذا يحدث الآن؟", color = OwnerMuted, fontSize = 12.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OwnerStat("إجمالي المبيعات", "${ownerMoney(salesStats.today)} ل.س", Modifier.weight(1f)) { onOpenSection(AdminSection.SALES) }
            OwnerStat("عدد الطلبات", salesStats.todayOrders.toString(), Modifier.weight(1f)) { onOpenSection(AdminSection.ORDERS) }
            OwnerStat("متوسط الطلب", "${ownerMoney(average)} ل.س", Modifier.weight(1f)) { onOpenSection(AdminSection.SALES) }
        }

        // المنتجات والتصنيفات
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("المنتجات والتصنيفات", color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OwnerFilledPill(text = "+ إضافة منتج جديد", onClick = onAddProduct)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Switch(checked = showBadges, onCheckedChange = onToggleBadges, colors = ownerSwitchColors())
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("إدارة الشارات", color = OwnerInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("إظهار شارتي «جديد» و«خصم» للزبائن", color = OwnerMuted, fontSize = 12.sp)
            }
        }
        OwnerPanel {
            if (grouped.isEmpty()) {
                Text("لا توجد منتجات بعد. أضف أول منتج لتظهر التصنيفات هنا.", color = OwnerMuted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            grouped.entries.forEachIndexed { index, entry ->
                if (index > 0) OwnerDivider()
                OwnerCategoryRow(
                    category = entry.key,
                    items = entry.value,
                    visible = entry.key !in hiddenCategories,
                    onToggleVisible = { onToggleCategory(entry.key, it) },
                    onClick = { onOpenSection(AdminSection.PRODUCTS) }
                )
            }
        }

        // الواجهة والمظهر
        Text("الواجهة والمظهر", color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        OwnerPanel {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OwnerPill(text = "معاينة للزبون", onClick = { onOpenSection(AdminSection.INTERFACE_SETTINGS) })
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("تصميم ومظهر المتجر", color = OwnerInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("الألوان والخلفيات والشعار", color = OwnerMuted, fontSize = 12.sp)
                }
            }
        }

        // التشغيل والعمليات
        Text("التشغيل والعمليات", color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OwnerOperation("الحجوزات", "إدارة الحجوزات", Modifier.weight(1f)) { onOpenSection(AdminSection.RESERVATIONS) }
            OwnerOperation("الطلبات الحية", "${salesStats.todayOrders} اليوم", Modifier.weight(1f)) { onOpenSection(AdminSection.ORDERS) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OwnerOperation("أرشيف الطلبات والمبيعات", "السجل الكامل", Modifier.weight(1f)) { onOpenSection(AdminSection.ARCHIVE) }
            OwnerOperation("الأجهزة المرتبطة", "شاشة ROYAL TV", Modifier.weight(1f)) { onOpenSection(AdminSection.ROYAL_TV_DEVICES) }
        }
        OwnerOperation("الحاسبة السريعة", "حساب سريع للفواتير", Modifier.fillMaxWidth()) { calculatorOpen = true }

        // الإعدادات
        Text("الإعدادات", color = OwnerInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        OwnerPanel {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OwnerPill(text = "فتح", onClick = { onOpenSection(AdminSection.ACCOUNT_SETTINGS) })
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("معلومات المتجر", color = OwnerInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("الاسم، الحساب، وكلمة المرور", color = OwnerMuted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (calculatorOpen) {
        OwnerCalculatorDialog(onDismiss = { calculatorOpen = false })
    }
}

@Composable
private fun ownerSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = OwnerGreen,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = Color(0xFFD5DAD6),
    uncheckedBorderColor = Color.Transparent
)

private fun ownerInitial(name: String): String = name.trim().firstOrNull()?.toString() ?: "م"

@Composable
private fun OwnerCategoryRow(category: String, items: List<Product>, visible: Boolean, onToggleVisible: (Boolean) -> Unit, onClick: () -> Unit) {
    val allUnavailable = items.all { it.isUnavailable }
    val anyLimited = items.any { it.availability == "limited" && !it.isUnavailable }
    val anyNew = items.any { it.isNewNow }
    val maxDiscount = items.filter { it.discountEnabled && it.discountPercent in 1..90 }.maxOfOrNull { it.discountPercent }

    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(OwnerChipBg),
            contentAlignment = Alignment.Center
        ) {
            RoyalAnimatedIcon(
                iconRes = royalFoodIconResource(category),
                contentDescription = category,
                modifier = Modifier.size(26.dp),
                royalIcon = royalFoodTintIcon(category),
                useUnifiedVariant = false
            )
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(category, color = OwnerInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("${items.size} منتجاً", color = OwnerMuted, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (anyNew) OwnerChip("جديد", OwnerNewBg, OwnerNewText)
            if (maxDiscount != null) OwnerChip("خصم $maxDiscount%", OwnerChipRedBg, OwnerChipRedText)
            when {
                allUnavailable -> OwnerChip("غير متوفر", OwnerChipRedBg, OwnerChipRedText)
                anyLimited -> OwnerChip("محدود", OwnerChipAmberBg, OwnerChipAmberText)
                else -> OwnerChip("متوفر", OwnerChipGreenBg, OwnerChipGreenText)
            }
        }
        Spacer(Modifier.width(6.dp))
        Switch(checked = visible, onCheckedChange = onToggleVisible, colors = ownerSwitchColors())
    }
}

@Composable
private fun OwnerStat(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(OwnerCard)
            .border(1.dp, OwnerLine, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(label, color = OwnerMuted, fontSize = 11.sp, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Text(value, color = OwnerInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
        Text(title, color = OwnerInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle, color = OwnerMuted, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun OwnerPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OwnerCard)
            .border(1.dp, OwnerLine, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        content()
    }
}

@Composable
private fun OwnerDivider() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(OwnerLine))
}

@Composable
private fun OwnerChip(text: String, bg: Color, fg: Color) {
    Text(
        text = text,
        color = fg,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun OwnerPill(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = OwnerInk,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(OwnerChipBg).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun OwnerFilledPill(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(OwnerGreen).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/* حاسبة بسيطة: + − × ÷ = و C */
@Composable
private fun OwnerCalculatorDialog(onDismiss: () -> Unit) {
    var display by remember { mutableStateOf("0") }
    var accumulator by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetNext by remember { mutableStateOf(false) }

    fun apply(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) 0.0 else a / b
        else -> b
    }

    fun press(key: String) {
        when (key) {
            "C" -> {
                display = "0"; accumulator = null; pendingOp = null; resetNext = false
            }
            "=" -> {
                val a = accumulator
                val op = pendingOp
                if (a != null && op != null) {
                    display = formatCalc(apply(a, display.toDoubleOrNull() ?: 0.0, op))
                }
                accumulator = null; pendingOp = null; resetNext = true
            }
            "+", "−", "×", "÷" -> {
                val current = display.toDoubleOrNull() ?: 0.0
                val a = accumulator
                val op = pendingOp
                val result = if (a != null && op != null && !resetNext) apply(a, current, op) else current
                accumulator = result
                display = formatCalc(result)
                pendingOp = key
                resetNext = true
            }
            "." -> {
                if (resetNext) { display = "0."; resetNext = false }
                else if (!display.contains('.')) display += "."
            }
            else -> {
                display = if (resetNext || display == "0") key else display + key
                resetNext = false
            }
        }
    }

    val operators = listOf("+", "−", "×", "÷", "=")
    val rows = listOf(
        listOf("C", "÷", "×", "−"),
        listOf("7", "8", "9", "+"),
        listOf("4", "5", "6", "="),
        listOf("1", "2", "3", ""),
        listOf("0", ".", "", "")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Text("إغلاق", color = OwnerGreen, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onDismiss() }.padding(8.dp))
        },
        title = { Text("الحاسبة السريعة", color = OwnerInk, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    display,
                    color = OwnerInk,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            key.isEmpty() -> Color.Transparent
                                            key in operators -> OwnerGreen
                                            else -> OwnerChipBg
                                        }
                                    )
                                    .clickable(enabled = key.isNotEmpty()) { press(key) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (key.isNotEmpty()) {
                                    Text(
                                        key,
                                        color = if (key in operators) Color.White else OwnerInk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

private fun formatCalc(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString()
    else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

fun copyJoinCodeToClipboard(context: android.content.Context, code: String) {
    if (code.isBlank()) return
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("join_code", code))
}
