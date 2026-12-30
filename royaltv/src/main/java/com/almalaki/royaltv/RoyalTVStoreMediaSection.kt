package com.almalaki.royaltv

import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val StoreGold = Color(0xFFE7C36B)
private val StorePearl = Color(0xFFF4EBD0)

/** قسم المتجر في المربع الكبير: صور وفيديوهات إعلانية تتناوب؛ الصورة 15 ثانية، والفيديو ينتقل للتالي عند انتهائه. */
@Composable
fun RoyalTVStoreMediaSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by RoyalTVStoreMedia.items.collectAsState()
    var index by remember { mutableIntStateOf(0) }
    var manageOpen by remember { mutableStateOf(false) }
    var qrOpen by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { RoyalTVStoreMedia.initialize(context) }

    val safeIndex = if (items.isEmpty()) 0 else index.coerceIn(0, items.lastIndex)
    val current = items.getOrNull(safeIndex)
    val next: () -> Unit = {
        if (items.isNotEmpty()) index = (safeIndex + 1) % items.size
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty() && RoyalTVPeerPairing.isSecondary(context)) {
            scope.launch {
                message = "جارٍ الإرسال إلى التلفاز..."
                val count = withContext(Dispatchers.IO) {
                    runCatching { RoyalTVStoreRemoteUpload.uploadToPrimary(context, uris) }.getOrDefault(0)
                }
                message = if (count > 0) {
                    "تم إرسال $count ملف إلى التلفاز"
                } else {
                    "تعذر الإرسال إلى التلفاز. تأكد من أنه متصل بالشبكة نفسها."
                }
            }
        } else if (uris.isNotEmpty()) {
            scope.launch {
                message = "جارٍ الإضافة..."
                val count = withContext(Dispatchers.IO) { uris.count { RoyalTVStoreMedia.importUri(context, it) } }
                message = "تمت إضافة $count ملف"
            }
        }
    }
    val pickFromDevice = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF05070A))
    ) {
        if (current == null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("المتجر", color = StoreGold, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("أضف صوراً أو فيديوهات إعلانية لتظهر هنا", color = StorePearl, fontSize = 15.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoyalDialogButton("إضافة من الجهاز", primary = true, onClick = pickFromDevice)
                    RoyalDialogButton("رفع من الهاتف (QR)", onClick = { qrOpen = true })
                }
            }
        } else if (current.isVideo) {
            key(current.path) {
                StoreVideo(path = current.path, onDone = next)
            }
        } else {
            key(current.path) {
                StoreImage(path = current.path, onDone = next)
            }
        }

        if (current != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xB3000000))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("${safeIndex + 1} / ${items.size}", color = StorePearl, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xCC181B22))
                .border(1.dp, Color(0x99D4AF37), RoundedCornerShape(14.dp))
                .clickable { manageOpen = true }
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text("إدارة المحتوى", color = StoreGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (manageOpen) {
        RoyalTVDialogFrame(
            onDismiss = { manageOpen = false },
            title = "إدارة محتوى المتجر",
            subtitle = "${items.size} عنصر في القائمة",
            footer = {
                RoyalDialogButton("إغلاق", primary = true, onClick = { manageOpen = false })
                RoyalDialogButton("حذف الكل", onClick = {
                    RoyalTVStoreMedia.clear(context)
                    index = 0
                    message = "تم حذف كل العناصر"
                })
            }
        ) {
            RoyalDialogButton("إضافة من الجهاز", primary = true, onClick = {
                manageOpen = false
                pickFromDevice()
            })
            RoyalDialogButton("رفع من الهاتف عبر QR", onClick = {
                manageOpen = false
                qrOpen = true
            })
            if (message.isNotBlank()) {
                Text(message, color = StorePearl, fontSize = 12.sp)
            }
        }
    }

    if (qrOpen) {
        RoyalTVStoreQrDialog(onDismiss = { qrOpen = false })
    }
}

@Composable
private fun StoreImage(path: String, onDone: () -> Unit) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
        }
    }
    LaunchedEffect(path) {
        delay(15_000L)
        onDone()
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun StoreVideo(path: String, onDone: () -> Unit) {
    AndroidView(
        factory = { viewContext ->
            VideoView(viewContext).apply {
                setVideoPath(path)
                setOnPreparedListener { player ->
                    player.isLooping = false
                    start()
                }
                setOnCompletionListener { onDone() }
                setOnErrorListener { _, _, _ ->
                    onDone()
                    true
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun RoyalTVStoreQrDialog(onDismiss: () -> Unit) {
    val address = remember { RoyalTVStoreUploadServer.localAddress() }
    val url = address?.let { "http://$it:${RoyalTVStoreUploadServer.PORT}" }
    val context = LocalContext.current
    val started = remember { mutableStateOf(false) }

    DisposableEffect(url) {
        started.value = url != null && RoyalTVStoreUploadServer.ensureStarted(context)
        RoyalTVStoreUploadServer.browserUploadOpen = true
        onDispose { RoyalTVStoreUploadServer.browserUploadOpen = false }
    }

    RoyalTVDialogFrame(
        onDismiss = onDismiss,
        title = "رفع من الهاتف",
        subtitle = "امسح الرمز بهاتفك واختر الصور والفيديوهات",
        footer = {
            RoyalDialogButton("إغلاق", primary = true, onClick = onDismiss)
        }
    ) {
        when {
            url == null -> Text("لا يوجد اتصال شبكة محلية على التلفاز.", color = StorePearl)
            !started.value -> Text("تعذر تشغيل خادم الرفع. أغلق أي تطبيق آخر يستخدم المنفذ ${RoyalTVStoreUploadServer.PORT} وحاول مجدداً.", color = StorePearl)
            else -> {
                val qr = remember(url) { qrBitmap(url, 480).asImageBitmap() }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        bitmap = qr,
                        contentDescription = "رمز QR للرفع",
                        modifier = Modifier.size(240.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
                Text(url, color = StoreGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("الملفات المرفوعة تُضاف تلقائياً إلى قسم المتجر.", color = StorePearl, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

private fun qrBitmap(content: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            pixels[y * size + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
