package com.almalaki.cafe

import android.content.Intent
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import java.io.File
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
            var showActions by remember { mutableStateOf(false) }
            var pendingSaveFile by remember { mutableStateOf<File?>(null) }
            val invoiceFileName = "Invoice-$orderNumber"
            val pdfQr = remember(orderNumber) { buildInvoiceQr(orderNumber) }
            val makePdf = {
                createInvoicePdf(
                    context, brandName, orderNumber, customerName, customerPhone,
                    fulfillmentType, deliveryAddress, items, totalAmount,
                    if (isPaid) pdfQr else null, invoiceFileName
                )
            }
            val saveLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/pdf")
            ) { uri ->
                val file = pendingSaveFile
                if (uri != null && file != null) {
                    val saved = runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            file.inputStream().use { input -> input.copyTo(out) }
                        }
                    }.isSuccess
                    Toast.makeText(
                        context,
                        if (saved) "تم حفظ ملف PDF" else "تعذر حفظ الملف",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            OutlinedButton(
                onClick = { showActions = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("🖨️ طباعة / PDF", color = c.ink, fontWeight = FontWeight.Bold)
            }

            if (showActions) {
                AlertDialog(
                    onDismissRequest = { showActions = false },
                    containerColor = c.card,
                    title = {
                        Text("خيارات الفاتورة", color = c.ink, fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isOwner) {
                                OutlinedButton(
                                    onClick = {
                                        showActions = false
                                        printInvoiceHtml(
                                            context,
                                            buildInvoiceHtml(
                                                brandName, orderNumber, customerName, customerPhone,
                                                fulfillmentType, deliveryAddress, items, totalAmount
                                            ),
                                            invoiceFileName
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("🖨️ طباعة على جهاز الطباعة", color = c.ink)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    showActions = false
                                    runCatching { makePdf() }
                                        .onSuccess { file ->
                                            pendingSaveFile = file
                                            saveLauncher.launch("$invoiceFileName.pdf")
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "تعذر إنشاء ملف PDF", Toast.LENGTH_SHORT).show()
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("💾 تحميل ملف PDF", color = c.ink)
                            }
                            OutlinedButton(
                                onClick = {
                                    showActions = false
                                    runCatching { makePdf() }
                                        .onSuccess { file -> sharePdf(context, file) }
                                        .onFailure {
                                            Toast.makeText(context, "تعذر إنشاء ملف PDF", Toast.LENGTH_SHORT).show()
                                        }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("📤 إرسال ملف PDF", color = c.ink)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showActions = false }) {
                            Text("إلغاء", color = c.muted)
                        }
                    }
                )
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

private fun buildInvoiceHtml(
    brandName: String,
    orderNumber: String,
    customerName: String,
    customerPhone: String,
    fulfillmentType: String,
    deliveryAddress: String,
    items: List<RoyalInvoiceItem>,
    totalAmount: Double
): String = buildString {
    append("<html dir=\"rtl\" lang=\"ar\"><head><meta charset=\"UTF-8\"><style>")
    append("body{font-family:sans-serif;direction:rtl;padding:18px;color:#1E293B}")
    append("h1{text-align:center;margin:0;font-size:22px}")
    append("h2{text-align:center;margin:4px 0 12px;font-size:15px;color:#64748B;font-weight:normal}")
    append("table{width:100%;border-collapse:collapse;font-size:13px}")
    append("th{text-align:right;color:#64748B;font-weight:normal;border-bottom:1px solid #E2E8F0;padding:6px 0}")
    append("td{padding:6px 0;border-bottom:1px solid #EEF2F6}")
    append(".total{font-size:17px;font-weight:bold;color:#1A5F63;text-align:left;margin-top:12px}")
    append("</style></head><body>")
    append("<h1>${brandName.htmlEscape()}</h1>")
    append("<h2>فاتورة الطلب</h2>")
    append("<p><b>رقم الفاتورة:</b> ${orderNumber.htmlEscape()}</p>")
    append("<p><b>العميل:</b> ${customerName.htmlEscape()}</p>")
    if (customerPhone.isNotBlank()) {
        append("<p><b>الهاتف:</b> ${customerPhone.htmlEscape()}</p>")
    }
    append("<p><b>نوع الطلب:</b> ${fulfillmentType.htmlEscape()}</p>")
    if (fulfillmentType == "توصيل إلى المنزل" && deliveryAddress.isNotBlank()) {
        append("<p><b>العنوان:</b> ${deliveryAddress.htmlEscape()}</p>")
    }
    append("<table><tr><th>المنتج</th><th>الكمية</th><th>السعر</th><th>الإجمالي</th></tr>")
    items.forEach { item ->
        append("<tr><td>${item.name.htmlEscape()}</td><td>${item.quantity}×</td>")
        append("<td>${formatPrice(item.unitPrice)}</td><td>${formatPrice(item.total)}</td></tr>")
    }
    append("</table>")
    append("<div class=\"total\">الإجمالي النهائي: ${formatPrice(totalAmount)}</div>")
    append("<p style=\"text-align:center;color:#64748B;margin-top:24px\">شكراً لتسوقكم معنا نسعد بخدمتكم دائماً</p>")
    append("</body></html>")
}

private fun String.htmlEscape(): String = this
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")

private fun printInvoiceHtml(context: Context, html: String, jobName: String) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    val webView = WebView(context)
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
            val adapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}

/** يحوّل الفاتورة إلى ملف PDF حقيقي داخل التخزين المؤقت للتطبيق ويعيد الملف. */
private fun createInvoicePdf(
    context: Context,
    brandName: String,
    orderNumber: String,
    customerName: String,
    customerPhone: String,
    fulfillmentType: String,
    deliveryAddress: String,
    items: List<RoyalInvoiceItem>,
    totalAmount: Double,
    qr: Bitmap?,
    baseName: String
): File {
    val doc = android.graphics.pdf.PdfDocument()
    val page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val canvas = page.canvas
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val left = 40f
    val right = 555f
    val teal = android.graphics.Color.parseColor("#1A5F63")
    val ink = android.graphics.Color.parseColor("#1E293B")
    val muted = android.graphics.Color.parseColor("#64748B")
    val line = android.graphics.Color.parseColor("#E2E8F0")

    var y = 60f
    paint.color = teal
    paint.textSize = 26f
    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
    paint.textAlign = android.graphics.Paint.Align.CENTER
    canvas.drawText(brandName, 297f, y, paint)
    y += 24f
    paint.color = muted
    paint.textSize = 13f
    paint.typeface = android.graphics.Typeface.DEFAULT
    canvas.drawText("فاتورة الطلب", 297f, y, paint)
    y += 30f

    paint.color = ink
    paint.textSize = 12f
    paint.textAlign = android.graphics.Paint.Align.RIGHT
    val infoLines = buildList {
        add("رقم الفاتورة: $orderNumber")
        add("العميل: $customerName")
        if (customerPhone.isNotBlank()) add("الهاتف: $customerPhone")
        add("نوع الطلب: $fulfillmentType")
        if (fulfillmentType == "توصيل إلى المنزل" && deliveryAddress.isNotBlank()) {
            add("العنوان: $deliveryAddress")
        }
    }
    infoLines.forEach { text ->
        canvas.drawText(text, right, y, paint)
        y += 18f
    }
    y += 12f

    // رأس الجدول
    paint.color = muted
    paint.textSize = 11f
    paint.textAlign = android.graphics.Paint.Align.RIGHT
    canvas.drawText("المنتج", right, y, paint)
    paint.textAlign = android.graphics.Paint.Align.CENTER
    canvas.drawText("الكمية", 380f, y, paint)
    canvas.drawText("السعر", 300f, y, paint)
    paint.textAlign = android.graphics.Paint.Align.LEFT
    canvas.drawText("الإجمالي", left, y, paint)
    y += 8f
    paint.color = line
    paint.strokeWidth = 1f
    canvas.drawLine(left, y, right, y, paint)
    y += 18f

    // الصفوف
    paint.color = ink
    paint.textSize = 12f
    items.forEach { item ->
        paint.textAlign = android.graphics.Paint.Align.RIGHT
        canvas.drawText(item.name, right, y, paint)
        paint.textAlign = android.graphics.Paint.Align.CENTER
        canvas.drawText("${item.quantity}×", 380f, y, paint)
        canvas.drawText(formatPrice(item.unitPrice), 300f, y, paint)
        paint.textAlign = android.graphics.Paint.Align.LEFT
        canvas.drawText(formatPrice(item.total), left, y, paint)
        y += 22f
    }
    y += 6f
    paint.color = line
    canvas.drawLine(left, y, right, y, paint)
    y += 26f

    // الإجمالي
    paint.color = teal
    paint.textSize = 16f
    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
    paint.textAlign = android.graphics.Paint.Align.RIGHT
    canvas.drawText("الإجمالي النهائي: ${formatPrice(totalAmount)}", right, y, paint)
    paint.typeface = android.graphics.Typeface.DEFAULT
    y += 30f

    if (qr != null) {
        canvas.drawBitmap(qr, null, android.graphics.RectF(left, y, left + 120f, y + 120f), null)
        y += 120f
    }

    paint.color = muted
    paint.textSize = 12f
    paint.textAlign = android.graphics.Paint.Align.CENTER
    canvas.drawText("شكراً لتسوقكم معنا نسعد بخدمتكم دائماً", 297f, y + 40f, paint)

    doc.finishPage(page)
    val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
    val file = File(dir, "$baseName.pdf")
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    return file
}

/** يطبع الفاتورة عبر حوار الطباعة في النظام، ويعرض كل أجهزة الطباعة المتاحة. */
/** يرسل ملف PDF عبر أي تطبيق يقبله (واتساب، بريد، تخزين...). */
private fun sharePdf(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "إرسال الفاتورة"))
}

/** الاسم الإنجليزي للمتجر من إعدادات شعاره، أو فارغ إن لم يكن لاتينياً. */
fun englishStoreName(context: Context, restaurantId: String): String {
    val text = RoyalTextLogoSettings.load(context, restaurantId).text.trim()
    return if (text.isNotEmpty() && text.all { it.code < 0x0600 }) text else ""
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
