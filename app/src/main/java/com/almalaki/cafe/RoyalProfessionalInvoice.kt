package com.almalaki.cafe

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

// ألوان الفاتورة (مطابقة للتصميم المعتمد)
private val InvoiceSuccessBg = Color(0xFFDCFCE7)
private val InvoiceSuccessText = Color(0xFF166534)
private val InvoiceWarnBg = Color(0xFFFEF3C7)
private val InvoiceWarnText = Color(0xFF92400E)
private val InvoiceDangerBg = Color(0xFFFEE2E2)
private val InvoiceDangerText = Color(0xFF991B1B)

data class RoyalInvoiceItem(
    val name: String,
    val quantity: Int,
    val unitPrice: Double
) {
    val total: Double
        get() = unitPrice * quantity
}

/** تسمية حالة الطلب كما تظهر للزبون والمالك. */
private fun invoiceStatusLabel(status: String): String = when (status) {
    "new" -> "طلب جديد"
    "preparing" -> "جاري التجهيز"
    "ready" -> "جاهز للاستلام"
    "completed" -> "تم التسليم"
    "cancelled" -> "ملغي"
    else -> "بانتظار التأكيد"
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
    isOwner: Boolean = false,
    orderStatus: String = "new",
    storeName: String = ""
) {
    val brandName = storeName.ifBlank { "المتجر" }
    val c = rememberAdaptiveSurfaceColors()
    val context = LocalContext.current
    val isPaid = orderStatus == "completed"
    val isCancelled = orderStatus == "cancelled"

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
                .background(c.page, RoundedCornerShape(24.dp))
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ===== العنوان وحالة الطلب =====
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(36.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("تفاصيل الفاتورة", color = c.pageInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (isPaid) {
                        Text("✓ تم الدفع بنجاح", color = InvoiceSuccessText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text(invoiceStatusLabel(orderStatus), color = c.pageInk.copy(alpha = 0.62f), fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(c.card, CircleShape)
                        .border(1.dp, c.line, CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            // ===== بطاقة الإيصال (حافة مسننة في الأسفل) =====
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        c.card,
                        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // هوية المتجر
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(c.brand, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("♛", color = c.onBrand, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(brandName, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                InvoiceDashedDivider()

                // شارة الحالة المالية
                val badgeBg = when {
                    isPaid -> InvoiceSuccessBg
                    isCancelled -> InvoiceDangerBg
                    else -> InvoiceWarnBg
                }
                val badgeText = when {
                    isPaid -> "✓ مدفوعة (نقداً)"
                    isCancelled -> "ملغي - لم يتم الدفع"
                    else -> "غير مدفوعة - الدفع عند الاستلام"
                }
                val badgeColor = when {
                    isPaid -> InvoiceSuccessText
                    isCancelled -> InvoiceDangerText
                    else -> InvoiceWarnText
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(badgeBg, RoundedCornerShape(8.dp))
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(badgeText, color = badgeColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                // رقم الفاتورة والتاريخ
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("رقم الفاتورة: #$orderNumber", color = c.muted, fontSize = 11.sp)
                    RoyalDateTime(
                        language = "ar",
                        style = TextStyle(color = c.muted, fontSize = 11.sp)
                    )
                }

                // معلومات العميل
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.soft, RoundedCornerShape(10.dp))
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
                InvoiceSummaryRow("المجموع الفرعي", formatPrice(items.sumOf { it.total }))

                // الإجمالي النهائي
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.brandTint, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الإجمالي النهائي:", color = c.brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(formatPrice(totalAmount), color = c.brand, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }

                // رمز QR للطلبات المدفوعة فقط
                if (isPaid) {
                    val qrBitmap = remember(orderNumber) { buildInvoiceQr(orderNumber) }
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "رمز الفاتورة",
                                modifier = Modifier.size(110.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "شكراً لتسوقكم معنا نسعد بخدمتكم دائماً",
                    modifier = Modifier.fillMaxWidth(),
                    color = c.muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }

            // حافة الإيصال المسننة أسفل البطاقة
            ReceiptZigzagEdge(color = c.card)

            // ===== الأزرار =====
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isOwner) {
                    OutlinedButton(
                        onClick = { printInvoice(context, brandName, orderNumber, customerName, customerPhone, fulfillmentType, deliveryAddress, items, totalAmount) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("🖨️ طباعة", color = c.ink, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { shareInvoice(context, brandName, orderNumber, customerName, customerPhone, fulfillmentType, deliveryAddress, items, totalAmount) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("🔗 مشاركة", color = c.ink, fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.brand,
                    contentColor = c.onBrand
                )
            ) {
                Text("العودة للرئيسية", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

/** حافة إيصال مسننة: شريط أبيض ينتهي بأسنان لأسفل فوق خلفية الصفحة. */
@Composable
private fun ReceiptZigzagEdge(color: Color) {
    val c = rememberAdaptiveSurfaceColors()
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val teeth = 18
        val step = size.width / teeth
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height * 0.2f)
            for (i in 0 until teeth) {
                val xTip = size.width - (i + 1) * step
                lineTo(xTip + step / 2f, size.height)
                lineTo(xTip, size.height * 0.2f)
            }
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun InvoiceDashedDivider() {
    val c = rememberAdaptiveSurfaceColors()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(40) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(c.line)
            )
        }
    }
}

private fun buildInvoiceQr(content: String): Bitmap? {
    return runCatching {
        val size = 480
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val pixels = IntArray(size * size) { index ->
            val x = index % size
            val y = index / size
            if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }.getOrNull()
}

private fun printInvoice(
    context: android.content.Context,
    brandName: String,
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
        append("<h1>${brandName}</h1>")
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
            printManager.print("$brandName - $orderNumber", adapter, null)
        }
    }

    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}

private fun shareInvoice(
    context: android.content.Context,
    brandName: String,
    orderNumber: String,
    customerName: String,
    customerPhone: String,
    fulfillmentType: String,
    deliveryAddress: String,
    items: List<RoyalInvoiceItem>,
    totalAmount: Double
) {
    val shareText = buildString {
        appendLine("👑 $brandName")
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
    val c = rememberAdaptiveSurfaceColors()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = c.muted,
            fontSize = 11.sp,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = value,
            color = c.ink,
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
    val c = rememberAdaptiveSurfaceColors()
    Text(
        text = text,
        color = c.muted,
        fontSize = 11.sp,
        textAlign = align,
        modifier = modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun InvoiceItemRow(
    item: RoyalInvoiceItem
) {
    val c = rememberAdaptiveSurfaceColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.name,
            color = c.ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.6f)
        )
        Text(
            text = "${item.quantity}×",
            color = c.ink,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.6f)
        )
        Text(
            text = formatPrice(item.unitPrice),
            color = c.ink,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = formatPrice(item.total),
            color = c.ink,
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
    val c = rememberAdaptiveSurfaceColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = c.muted, fontSize = 12.sp)
        Text(text = value, color = c.ink, fontSize = 12.sp)
    }
}

@Composable
private fun InvoiceLineDivider() {
    val c = rememberAdaptiveSurfaceColors()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(c.line)
    )
}
