package com.almalaki.cafe

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Customer-only appearance preferences. These are deliberately stored outside
 * restaurant_interface_settings so a customer's choices can never overwrite
 * the store owner's shared branding.
 */
data class RoyalCustomerAppearance(
    val backgroundPath: String = "",
    val backgroundPreset: String? = null,
    val accentColor: Long? = null,
    val overlayAlpha: Float? = null,
    val backgroundFit: String? = null,
    val backgroundPosition: String? = null
)

private fun customerAppearanceKey(customerId: String): String {
    val source = customerId.ifBlank { "guest" }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(source.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return digest.take(32)
}

fun loadRoyalCustomerAppearance(context: Context, customerId: String): RoyalCustomerAppearance {
    val key = customerAppearanceKey(customerId)
    val prefs = context.getSharedPreferences("royal_customer_appearance_$key", Context.MODE_PRIVATE)
    val path = prefs.getString("background_path", "").orEmpty()
    val safePath = path.takeIf { it.isNotBlank() && File(it).isFile && File(it).canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator) }.orEmpty()
    return RoyalCustomerAppearance(
        backgroundPath = safePath,
        backgroundPreset = prefs.getString("background_preset", null)?.takeIf { it in setOf("default", "texture", "banner", "top_banner") },
        accentColor = prefs.getLong("accent_color", 0L).takeIf { it != 0L },
        overlayAlpha = prefs.getFloat("overlay_alpha", -1f).takeIf { it >= 0f }?.coerceIn(0f, 0.75f),
        backgroundFit = prefs.getString("background_fit", null)?.takeIf { it in setOf("crop", "fit", "fill") },
        backgroundPosition = prefs.getString("background_position", null)?.takeIf { it in setOf("top", "center", "bottom") }
    )
}

fun saveRoyalCustomerAppearance(context: Context, customerId: String, appearance: RoyalCustomerAppearance) {
    val key = customerAppearanceKey(customerId)
    val prefs = context.getSharedPreferences("royal_customer_appearance_$key", Context.MODE_PRIVATE)
    val previousPath = prefs.getString("background_path", "").orEmpty()
    prefs.edit()
        .putString("background_path", appearance.backgroundPath)
        .apply {
            if (appearance.backgroundPreset == null) remove("background_preset") else putString("background_preset", appearance.backgroundPreset)
            if (appearance.accentColor == null) remove("accent_color") else putLong("accent_color", appearance.accentColor)
            if (appearance.overlayAlpha == null) remove("overlay_alpha") else putFloat("overlay_alpha", appearance.overlayAlpha.coerceIn(0f, 0.75f))
            if (appearance.backgroundFit == null) remove("background_fit") else putString("background_fit", appearance.backgroundFit)
            if (appearance.backgroundPosition == null) remove("background_position") else putString("background_position", appearance.backgroundPosition)
        }
        .apply()
    if (previousPath.isNotBlank() && previousPath != appearance.backgroundPath) {
        runCatching {
            val accountDir = File(context.filesDir, "customer_appearance/$key").canonicalPath + File.separator
            val oldFile = File(previousPath)
            if (oldFile.canonicalPath.startsWith(accountDir)) oldFile.delete()
        }
    }
}

/** Copy a selected gallery image into private app storage and downscale it. */
fun copyRoyalCustomerBackground(context: Context, customerId: String, uri: Uri): String? = runCatching {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    require(options.outWidth > 0 && options.outHeight > 0)
    var sample = 1
    while (options.outWidth / sample > 1920 || options.outHeight / sample > 1920) sample *= 2
    val bitmap = BitmapFactory.Options().run {
        inSampleSize = sample
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, this) }
    } ?: error("تعذر قراءة الصورة")
    val key = customerAppearanceKey(customerId)
    val directory = File(context.filesDir, "customer_appearance/$key").apply { mkdirs() }
    val destination = File(directory, "background_${UUID.randomUUID()}.jpg")
    destination.outputStream().use { output ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 86, output)
    }
    bitmap.recycle()
    destination.absolutePath
}.getOrNull()


fun royalCustomerBackgroundResource(preset: String?): Int = when (preset) {
    "texture" -> R.drawable.royal_product_card_bg
    "banner" -> R.drawable.royal_customer_banner
    "top_banner" -> R.drawable.royal_customer_top_banner
    else -> R.drawable.royal_customer_background
}

@Composable
fun RoyalCustomerAppearanceSection(
    customerId: String,
    isDarkMode: Boolean,
    onAppearanceChanged: (RoyalCustomerAppearance) -> Unit
) {
    val context = LocalContext.current
    var appearance by remember(customerId) {
        mutableStateOf(loadRoyalCustomerAppearance(context, customerId))
    }
    var draft by remember(customerId) { mutableStateOf(appearance) }
    val previewBitmap = remember(draft.backgroundPath) {
        draft.backgroundPath.takeIf { it.isNotBlank() }
            ?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() }
    }
    var message by remember { mutableStateOf("") }
    val palette = listOf(
        0xFFD4AF37L to "ذهبي",
        0xFF20B8A8L to "فيروزي",
        0xFF2E9B63L to "أخضر",
        0xFF3985D6L to "أزرق",
        0xFF8B62C9L to "بنفسجي",
        0xFFB94A55L to "أحمر",
        0xFFF1F1F1L to "أبيض"
    )
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val path = copyRoyalCustomerBackground(context, customerId, uri)
            if (path != null) {
                draft = draft.copy(backgroundPath = path)
                message = "هذه معاينة فقط؛ اضغط تطبيق لحفظها لحسابك."
            } else {
                message = "تعذر حفظ الصورة المختارة."
            }
        }
    }
    val card = if (isDarkMode) Color(0xFF171717) else Color.White
    val foreground = if (isDarkMode) Color.White else Color(0xFF222222)
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(card, RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFFD4AF37).copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RoyalCustomerText("🎨 تخصيص مظهرك الشخصي", color = Color(0xFFD4AF37), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        RoyalCustomerText("هذه الخيارات محفوظة لحسابك وحدك ولا تغيّر مظهر المتجر أو بقية العملاء.", color = foreground.copy(alpha = 0.78f), fontSize = 12.sp)
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = "معاينة الخلفية الشخصية",
                modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(id = royalCustomerBackgroundResource(draft.backgroundPreset)),
                contentDescription = "الخلفية الجاهزة المختارة",
                modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { picker.launch("image/*") }, modifier = Modifier.weight(1f)) {
                RoyalCustomerText("🖼️ اختيار صورة من المعرض")
            }
            Button(onClick = {
                draft = RoyalCustomerAppearance()
                message = "ستعود إلى مظهر المتجر عند الضغط على تطبيق."
            }) { RoyalCustomerText("استعادة") }
        }
        RoyalCustomerText("مكتبة الخلفيات الجاهزة", color = foreground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "default" to "الملكية",
                "texture" to "ملمس فاخر",
                "banner" to "بنر ملكي",
                "top_banner" to "علوي"
            ).forEach { (key, label) ->
                Button(onClick = { draft = draft.copy(backgroundPath = "", backgroundPreset = key) }, modifier = Modifier.weight(1f)) {
                    RoyalCustomerText(if ((draft.backgroundPreset ?: "default") == key && draft.backgroundPath.isBlank()) "✓ $label" else label, fontSize = 9.sp)
                }
            }
        }
        RoyalCustomerText("لون الواجهة", color = foreground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            palette.forEach { (value, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(
                        Modifier
                            .background(Color(value), CircleShape)
                            .border(if (draft.accentColor == value) 3.dp else 1.dp, if (draft.accentColor == value) Color.White else Color.Gray, CircleShape)
                            .size(28.dp)
                            .clickable {
                                draft = draft.copy(accentColor = value)
                            }
                    )
                    RoyalCustomerText(label, color = foreground.copy(alpha = 0.7f), fontSize = 9.sp)
                }
            }
        }
        RoyalCustomerText("ملاءمة الصورة", color = foreground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("crop" to "ملء الشاشة", "fit" to "إظهار كاملة", "fill" to "تمديد").forEach { (key, label) ->
                Button(onClick = { draft = draft.copy(backgroundFit = key) }, modifier = Modifier.weight(1f)) {
                    RoyalCustomerText(if ((draft.backgroundFit ?: "crop") == key) "✓ $label" else label, fontSize = 10.sp)
                }
            }
        }
        RoyalCustomerText("موضع الصورة", color = foreground, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("top" to "أعلى", "center" to "وسط", "bottom" to "أسفل").forEach { (key, label) ->
                Button(onClick = { draft = draft.copy(backgroundPosition = key) }, modifier = Modifier.weight(1f)) {
                    RoyalCustomerText(if ((draft.backgroundPosition ?: "center") == key) "✓ $label" else label, fontSize = 10.sp)
                }
            }
        }
        RoyalCustomerText("تعتيم الخلفية: ${((draft.overlayAlpha ?: 0.08f) * 100).toInt()}%", color = foreground, fontSize = 12.sp)
        Slider(
            value = draft.overlayAlpha ?: 0.08f,
            onValueChange = { draft = draft.copy(overlayAlpha = it) },
            valueRange = 0f..0.75f
        )
        Button(
            onClick = {
                appearance = draft
                saveRoyalCustomerAppearance(context, customerId, draft)
                onAppearanceChanged(draft)
                message = "تم تطبيق المظهر على حسابك فقط ✓"
            },
            modifier = Modifier.fillMaxWidth()
        ) { RoyalCustomerText("تطبيق المظهر الشخصي") }
        if (message.isNotBlank()) RoyalCustomerText(message, color = Color(0xFF2E9B63), fontSize = 12.sp)
    }
}
