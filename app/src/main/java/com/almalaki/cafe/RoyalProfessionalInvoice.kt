package com.almalaki.cafe

import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// ألوان الفاتورة الفاتحة (مطابقة لنظام واجهة المالك)
private val InvoicePage = Color(0xFFF4F6F8)
private val InvoiceCard = Color(0xFFFFFFFF)
private val InvoiceInk = Color(0xFF1E293B)
private val InvoiceMuted = Color(0xFF64748B)
private val InvoiceLine = Color(0xFFE2E8F0)
private val InvoiceSoft = Color(0xFFF8FAFC)
private val InvoiceTotalBg = Color(0xFFF0FDFA)
private val InvoiceBrand = OwnerGreen
private val InvoiceBadgeBg = Color(0xFFFEF3C7)
private val InvoiceBadgeText = Color(0xFF92400E)

data class RoyalInvoiceItem(
    val name: String,
    val quantity: Int,
    val unitPrice: Double
) {
    val total: Double
        get() = unitPrice * quantity
}

@Composable
fun RoyalProfessionalInvoice(
    orderNumber: String,
    customerName: String,
    customerPhone: String,
    fulfillmentType: String,
    deliveryAddress: String,
    items: List<RoyalInvoiceItem>,
    totalAmount: Double,
    onClose: () -> Unit,
    isOwner: Boolean = false
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(InvoicePage, RoundedCornerShape(24.dp))
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ===== شريط علوي: عنوان + زر إغلاق =====
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("تفاصيل الفاتورة", color = InvoiceInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("رقم الطلب: $orderNumber", color = InvoiceMuted, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(38.dp)
                        .background(InvoiceCard, CircleShape)
                        .border(1.dp, InvoiceLine, CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = InvoiceInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }

            // ===== بطاقة الفاتورة =====
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(InvoiceCard, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // هوية المتجر
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(48.dp)
                            .background(InvoiceBrand, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("♛", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("ROYAL COFFEE", color = InvoiceInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("فاتورة الطلب", color = InvoiceMuted, fontSize = 11.sp)
                }

                InvoiceDivider()

                // حالة الدفع
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(InvoiceBadgeBg, RoundedCornerShape(8.dp))
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "💵 الدفع نقداً عند الاستلام",
                        color = InvoiceBadgeText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // رقم الطلب والتاريخ
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("رقم الطلب: #$orderNumber", color = InvoiceMuted, fontSize = 11.sp)
                    RoyalDateTime(
                        language = "ar",
                        style = TextStyle(color = InvoiceMuted, fontSize = 11.sp)
                    )
                }

                // معلومات العميل
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(InvoiceSoft, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    InvoiceInfoRow(label = "العميل", value = customerName.ifBlank { "غير محدد" })
                    if (customerPhone.isNotBlank()) {
                        InvoiceInfoRow(label = "الهاتف", value = customerPhone)
                    }
                    InvoiceInfoRow(label = "نوع الطلب", value = fulfillmentType)
                    if (fulfillmentType == "توصيل إلى المنزل" && deliveryAddress.isNotBlank()) {
                        InvoiceInfoRow(label = "العنوان", value = deliveryAddress)
                    }
                }

                // جدول المنتجات
                Row(modifier = Modifier.fillMaxWidth()) {
                    InvoiceHeaderCell("المنتج", Modifier.weight(1.6f), TextAlign.Start)
                    InvoiceHeaderCell("الكمية", Modifier.weight(0.6f), TextAlign.Center)
                    InvoiceHeaderCell("السعر", Modifier.weight(0.9f), TextAlign.End)
                    InvoiceHeaderCell("الإجمالي", Modifier.weight(0.95f), TextAlign.End)
                }
                InvoiceLineDivider()

                items.forEach { item ->
                    InvoiceItemRow(item = item)
                    InvoiceLineDivider()
                }

                // الملخص
                InvoiceSummaryRow("عدد المنتجات", items.sumOf { it.quantity }.toString())
                InvoiceSummaryRow("المجموع الفرعي", formatPrice(items.sumOf { it.total }))

                // الإجمالي النهائي
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(InvoiceTotalBg, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الإجمالي النهائي", color = InvoiceBrand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(formatPrice(totalAmount), color = InvoiceBrand, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "شكرًا لاختيارك Royal Coffee ♛",
                    modifier = Modifier.fillMaxWidth(),
                    color = InvoiceMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }

            // ===== الأزرار =====
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isOwner) {
                    OutlinedButton(
                        onClick = { printInvoice(context, orderNumber, customerName, customerPhone, fulfillmentType, deliveryAddress, items, totalAmount) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("🖨️ طباعة", color = InvoiceInk, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { shareInvoice(context, orderNumber, customerName, customerPhone, fulfillmentType, deliveryAddress, items, totalAmount) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("🔗 مشاركة", color = InvoiceInk, fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InvoiceBrand,
                    contentColor = Color.White
                )
            ) {
                Text("العودة للرئيسية", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun printInvoice(
    context: android.content.Context,
    orderNumber: String,
    customerName: String,
    customerPhone: String,
    fulfillmentType: String,
    deliveryAddress: String,
    items: List<RoyalInvoiceItem>,
    totalAmount: Double
) {
    val printManager =
        context.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager

    val webView = android.webkit.WebView(context)

    val html = buildString {
        append("<html dir=\"rtl\"><body>")
        append("<h1>ROYAL COFFEE</h1>")
        append("<h2>فاتورة الطلب</h2>")
        append("<p><b>رقم الطلب:</b> $orderNumber</p>")
        append("<p><b>العميل:</b> $customerName</p>")

        if (customerPhone.isNotBlank()) {
            append("<p><b>الهاتف:</b> $customerPhone</p>")
        }

        append("<p><b>نوع الطلب:</b> $fulfillmentType</p>")

        if (deliveryAddress.isNotBlank()) {
            append("<p><b>العنوان:</b> $deliveryAddress</p>")
        }

        append("<hr>")
        append("<h3>المنتجات</h3>")

        items.forEach { item ->
            append("<p>${item.name} × ${item.quantity} = ${formatPrice(item.total)}</p>")
        }

        append("<hr>")
        append("<h2>الإجمالي: ${formatPrice(totalAmount)}</h2>")
        append("</body></html>")
    }

    webView.webViewClient = object : android.webkit.WebViewClient() {
        override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
            val adapter = webView.createPrintDocumentAdapter("Royal_Coffee_$orderNumber")
            printManager.print("Royal Coffee - $orderNumber", adapter, null)
        }
    }

    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}

private fun shareInvoice(
    context: android.content.Context,
    orderNumber: String,
    customerName: String,
    customerPhone: String,
    fulfillmentType: String,
    deliveryAddress: String,
    items: List<RoyalInvoiceItem>,
    totalAmount: Double
) {
    val shareText = buildString {
        appendLine("👑 ROYAL COFFEE")
        appendLine("🧾 فاتورة الطلب")
        appendLine("رقم الطلب: $orderNumber")
        appendLine("العميل: $customerName")

        if (customerPhone.isNotBlank()) {
            appendLine("الهاتف: $customerPhone")
        }

        appendLine("النوع: $fulfillmentType")

        if (deliveryAddress.isNotBlank()) {
            appendLine("العنوان: $deliveryAddress")
        }

        appendLine()
        appendLine("المنتجات:")

        items.forEach { item ->
            appendLine("${item.name} × ${item.quantity} = ${formatPrice(item.total)}")
        }

        appendLine()
        appendLine("💰 الإجمالي: ${formatPrice(totalAmount)}")
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }

    context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة"))
}

@Composable
private fun InvoiceInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = InvoiceMuted,
            fontSize = 11.sp,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = value,
            color = InvoiceInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun InvoiceHeaderCell(
    text: String,
    modifier: Modifier,
    align: TextAlign
) {
    Text(
        text = text,
        color = InvoiceMuted,
        fontSize = 11.sp,
        textAlign = align,
        modifier = modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun InvoiceItemRow(
    item: RoyalInvoiceItem
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.name,
            color = InvoiceInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.6f)
        )
        Text(
            text = "${item.quantity}×",
            color = InvoiceInk,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.6f)
        )
        Text(
            text = formatPrice(item.unitPrice),
            color = InvoiceInk,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = formatPrice(item.total),
            color = InvoiceInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.95f)
        )
    }
}

@Composable
private fun InvoiceSummaryRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = InvoiceMuted, fontSize = 12.sp)
        Text(text = value, color = InvoiceInk, fontSize = 12.sp)
    }
}

@Composable
private fun InvoiceLineDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(InvoiceLine)
    )
}

@Composable
private fun InvoiceDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(InvoiceLine)
    )
}
