package com.almalaki.royaltv

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val PairGold = Color(0xFFE7C36B)
private val PairPearl = Color(0xFFF4EBD0)

/** بيانات الاقتران التي يحملها رمز QR للشاشة الأساسية. */
internal data class RoyalTVPairPayload(
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val port: Int
) {
    fun encode(): String = Uri.Builder()
        .scheme("royaltv")
        .authority("pair")
        .appendQueryParameter("host", host)
        .appendQueryParameter("port", port.toString())
        .appendQueryParameter("id", deviceId)
        .appendQueryParameter("name", deviceName.take(80))
        .build()
        .toString()

    companion object {
        /** يقرأ نص الرمز ويعيد null إن لم يكن رمز اقتران صالحاً. */
        fun decode(text: String): RoyalTVPairPayload? {
            val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
            if (uri.scheme != "royaltv" || uri.authority != "pair") return null
            val host = uri.getQueryParameter("host")?.takeIf { it.isNotBlank() } ?: return null
            val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val id = uri.getQueryParameter("id").orEmpty()
            val name = uri.getQueryParameter("name").orEmpty()
            return RoyalTVPairPayload(deviceId = id, deviceName = name, host = host, port = port)
        }
    }
}

internal fun royalTVPairQrBitmap(content: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            pixels[y * size + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

/** بطاقة QR تعرضها الشاشة الأساسية كي تمسحها الشاشة التابعة (أو الهاتف). */
@Composable
internal fun RoyalTVPairQrCard(context: Context) {
    val host = remember { RoyalTVStoreUploadServer.localAddress() }
    val payload = remember(host) {
        host?.let {
            RoyalTVPairPayload(
                deviceId = RoyalTVDeviceIdentity.getDeviceId(context),
                deviceName = RoyalTVDeviceIdentity.getDeviceName(context),
                host = it,
                port = 39875
            ).encode()
        }
    }
    if (payload == null) {
        Text("لا يوجد اتصال شبكة محلية. اربط الشاشة بالشبكة ثم أعد فتح هذه النافذة.", color = PairPearl)
        return
    }
    val qr = remember(payload) { royalTVPairQrBitmap(payload, 480).asImageBitmap() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Image(
            bitmap = qr,
            contentDescription = "رمز الاقتران",
            modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp))
        )
        Text("امسح هذا الرمز من الشاشة التابعة لاقترانها.", color = PairPearl, fontSize = 12.sp)
    }
}

/** ماسح QR بالكاميرا يعيد نص أول رمز اقتران صالح يقرؤه. */
@OptIn(ExperimentalGetImage::class)
@Composable
internal fun RoyalTVPairScanner(onScanned: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var denied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        denied = !granted
    }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val delivered = remember { AtomicBoolean(false) }
    val currentOnScanned = androidx.compose.runtime.rememberUpdatedState(onScanned)

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    DisposableEffect(hasPermission) {
        var provider: ProcessCameraProvider? = null
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { useCase ->
                        useCase.setAnalyzer(analysisExecutor) { proxy ->
                            try {
                                if (!delivered.get()) {
                                    val text = decodeQr(proxy)
                                    if (text != null && delivered.compareAndSet(false, true)) {
                                        mainHandler.post { currentOnScanned.value(text) }
                                    }
                                }
                            } finally {
                                proxy.close()
                            }
                        }
                    }
                provider?.unbindAll()
                provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            provider?.unbindAll()
        }
    }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    Box(modifier = modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(12.dp))) {
        if (hasPermission) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().height(300.dp))
        } else {
            Text(
                if (denied) "لم يُمنح إذن الكاميرا. فعّله من إعدادات التطبيق ثم أعد المحاولة." else "بانتظار إذن الكاميرا...",
                color = PairPearl,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

private fun decodeQr(proxy: androidx.camera.core.ImageProxy): String? {
    val image = proxy.image ?: return null
    val plane = image.planes[0]
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val width = proxy.width
    val height = proxy.height
    val data = ByteArray(width * height)
    for (y in 0 until height) {
        val rowOffset = y * rowStride
        for (x in 0 until width) {
            data[y * width + x] = buffer.get(rowOffset + x)
        }
    }
    val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
    val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
    }
    return try {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
    } catch (_: NotFoundException) {
        null
    } finally {
        reader.reset()
    }
}
