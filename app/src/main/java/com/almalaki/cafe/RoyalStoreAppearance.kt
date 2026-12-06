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
import androidx.compose.ui.draw.clip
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import org.json.JSONObject

/**
 * Store-wide appearance controlled only by the verified owner.
 * The background's local path is device-private; the storage path is tenant-scoped.
 */
data class RoyalStoreAppearance(
    val backgroundPath: String = "",
    val backgroundPreset: String = "default",
    val backgroundStoragePath: String = "",
    val backgroundFit: String = "crop",
    val backgroundPosition: String = "center",
    val overlayAlpha: Float = 0.08f,
    val cardRadiusDp: Int = 10,
    val cardAnimation: String = "fade",
    val buttonColor: Long = 0xFFD4AF37,
    val customTexts: Map<String, String> = emptyMap()
) {
    fun toJson(remoteBackgroundPath: String = backgroundStoragePath): JSONObject = JSONObject().apply {
        put("background_path", remoteBackgroundPath.ifBlank { JSONObject.NULL })
        put("background_preset", backgroundPreset.takeIf { it in setOf("default", "texture", "banner", "top_banner") } ?: "default")
        put("background_fit", backgroundFit.takeIf { it in setOf("crop", "fit", "fill") } ?: "crop")
        put("background_position", backgroundPosition.takeIf { it in setOf("top", "center", "bottom") } ?: "center")
        put("overlay_alpha", overlayAlpha.coerceIn(0f, 0.75f).toDouble())
        put("card_radius_dp", cardRadiusDp.coerceIn(4, 28))
        put("card_animation", cardAnimation.takeIf { it in setOf("none", "fade", "lift") } ?: "fade")
        put("button_color", "#%08X".format(buttonColor))
        put("custom_texts", JSONObject().apply {
            customTexts.entries.take(20).forEach { (key, value) ->
                put(key.take(50), value.take(240))
            }
        })
    }

    companion object {
        fun fromJson(json: JSONObject?): RoyalStoreAppearance {
            if (json == null) return RoyalStoreAppearance()
            val color = runCatching {
                android.graphics.Color.parseColor(json.optString("button_color", "#FFD4AF37")).toLong() and 0xFFFFFFFFL
            }.getOrDefault(0xFFD4AF37)
            val texts = mutableMapOf<String, String>()
            json.optJSONObject("custom_texts")?.let { obj ->
                obj.keys().forEach { key -> texts[key] = obj.optString(key).take(240) }
            }
            return RoyalStoreAppearance(
                backgroundPreset = json.optString("background_preset", "default").takeIf { it in setOf("default", "texture", "banner", "top_banner") } ?: "default",
                backgroundStoragePath = json.optString("background_path").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                backgroundFit = json.optString("background_fit", "crop").takeIf { it in setOf("crop", "fit", "fill") } ?: "crop",
                backgroundPosition = json.optString("background_position", "center").takeIf { it in setOf("top", "center", "bottom") } ?: "center",
                overlayAlpha = json.optDouble("overlay_alpha", 0.08).toFloat().coerceIn(0f, 0.75f),
                cardRadiusDp = json.optInt("card_radius_dp", 10).coerceIn(4, 28),
                cardAnimation = json.optString("card_animation", "fade").takeIf { it in setOf("none", "fade", "lift") } ?: "fade",
                buttonColor = color,
                customTexts = texts
            )
        }
    }
}

private fun storeAppearancePrefsName(restaurantId: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(restaurantId.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return "royal_store_appearance_${digest.take(32)}"
}

fun loadRoyalStoreAppearance(context: Context, restaurantId: String): RoyalStoreAppearance {
    val prefs = context.getSharedPreferences(storeAppearancePrefsName(restaurantId), Context.MODE_PRIVATE)
    val path = prefs.getString("background_path", "").orEmpty()
    val safePath = path.takeIf {
        it.isNotBlank() && File(it).isFile &&
            File(it).canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)
    }.orEmpty()
    val texts = runCatching {
        val json = JSONObject(prefs.getString("custom_texts", "{}").orEmpty())
        buildMap { json.keys().forEach { key -> put(key, json.optString(key).take(240)) } }
    }.getOrDefault(emptyMap())
    return RoyalStoreAppearance(
        backgroundPath = safePath,
        backgroundPreset = prefs.getString("background_preset", "default").orEmpty().takeIf { it in setOf("default", "texture", "banner", "top_banner") } ?: "default",
        backgroundStoragePath = prefs.getString("background_storage_path", "").orEmpty(),
        backgroundFit = prefs.getString("background_fit", "crop").orEmpty().takeIf { it in setOf("crop", "fit", "fill") } ?: "crop",
        backgroundPosition = prefs.getString("background_position", "center").orEmpty().takeIf { it in setOf("top", "center", "bottom") } ?: "center",
        overlayAlpha = prefs.getFloat("overlay_alpha", 0.08f).coerceIn(0f, 0.75f),
        cardRadiusDp = prefs.getInt("card_radius_dp", 10).coerceIn(4, 28),
        cardAnimation = prefs.getString("card_animation", "fade").orEmpty().takeIf { it in setOf("none", "fade", "lift") } ?: "fade",
        buttonColor = prefs.getLong("button_color", 0xFFD4AF37),
        customTexts = texts
    )
}

fun saveRoyalStoreAppearance(context: Context, restaurantId: String, appearance: RoyalStoreAppearance) {
    val prefs = context.getSharedPreferences(storeAppearancePrefsName(restaurantId), Context.MODE_PRIVATE)
    val previousPath = prefs.getString("background_path", "").orEmpty()
    val texts = JSONObject().apply { appearance.customTexts.forEach { (key, value) -> put(key.take(50), value.take(240)) } }
    prefs.edit()
        .putString("background_path", appearance.backgroundPath)
        .putString("background_preset", appearance.backgroundPreset)
        .putString("background_storage_path", appearance.backgroundStoragePath)
        .putString("background_fit", appearance.backgroundFit)
        .putString("background_position", appearance.backgroundPosition)
        .putFloat("overlay_alpha", appearance.overlayAlpha.coerceIn(0f, 0.75f))
        .putInt("card_radius_dp", appearance.cardRadiusDp.coerceIn(4, 28))
        .putString("card_animation", appearance.cardAnimation)
        .putLong("button_color", appearance.buttonColor)
        .putString("custom_texts", texts.toString())
        .apply()
    if (previousPath.isNotBlank() && previousPath != appearance.backgroundPath) {
        runCatching {
            val tenantDir = File(context.filesDir, "store_appearance/$restaurantId").canonicalPath + File.separator
            val oldFile = File(previousPath)
            if (oldFile.canonicalPath.startsWith(tenantDir)) oldFile.delete()
        }
    }
}

fun copyRoyalStoreBackground(context: Context, restaurantId: String, uri: Uri): String? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    var sample = 1
    while (bounds.outWidth / sample > 1920 || bounds.outHeight / sample > 1920) sample *= 2
    val bitmap = BitmapFactory.Options().run {
        inSampleSize = sample
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, this) }
    } ?: error("تعذر قراءة الصورة")
    val dir = File(context.filesDir, "store_appearance/${restaurantId}").apply { mkdirs() }
    val file = File(dir, "background_${UUID.randomUUID()}.jpg")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    bitmap.recycle()
    file.absolutePath
}.getOrNull()

@Composable
fun RoyalStoreAppearanceEditor(
    context: Context,
    restaurantId: String,
    onChanged: (RoyalStoreAppearance) -> Unit
) {
    var appearance by remember(restaurantId) { mutableStateOf(loadRoyalStoreAppearance(context, restaurantId)) }
    var message by remember { mutableStateOf("") }
    val previewBitmap = remember(appearance.backgroundPath) { appearance.backgroundPath.takeIf { it.isNotBlank() }?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() } }
    val colors = listOf(
        0xFFD4AF37L to "ذهبي", 0xFF20B8A8L to "فيروزي", 0xFF2E9B63L to "أخضر",
        0xFF3985D6L to "أزرق", 0xFF8B62C9L to "بنفسجي", 0xFFB94A55L to "أحمر"
    )
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val path = copyRoyalStoreBackground(context, restaurantId, uri)
            if (path != null) {
                appearance = appearance.copy(backgroundPath = path, backgroundPreset = "default", backgroundStoragePath = "")
                saveRoyalStoreAppearance(context, restaurantId, appearance)
                onChanged(appearance)
                message = "تم اختيار خلفية المتجر؛ ستُنشر مع حفظ الإعدادات."
            } else message = "تعذر حفظ الصورة."
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF151515), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFD4AF37).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("🎨 مظهر واجهة العميل — إعدادات المالك", color = Color(0xFFD4AF37), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("تُطبّق هذه الهوية على جميع عملاء هذا المتجر فقط.", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = "معاينة خلفية المتجر",
                modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(id = royalCustomerBackgroundResource(appearance.backgroundPreset)),
                contentDescription = "معاينة الخلفية الجاهزة",
                modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch("image/*") }, modifier = Modifier.weight(1f)) { Text("🖼️ اختيار خلفية") }
            Button(onClick = {
                appearance = appearance.copy(backgroundPath = "", backgroundPreset = "default", backgroundStoragePath = "")
                saveRoyalStoreAppearance(context, restaurantId, appearance)
                onChanged(appearance)
                message = "سيعود العملاء إلى الخلفية الافتراضية."
            }) { Text("الافتراضية") }
        }
        Text("مكتبة الخلفيات الجاهزة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("default" to "الملكية", "texture" to "ملمس فاخر", "banner" to "بنر ملكي", "top_banner" to "علوي").forEach { (key, label) ->
                Button(onClick = {
                    appearance = appearance.copy(backgroundPath = "", backgroundStoragePath = "", backgroundPreset = key)
                    saveRoyalStoreAppearance(context, restaurantId, appearance)
                    onChanged(appearance)
                }, modifier = Modifier.weight(1f)) {
                    Text(if (appearance.backgroundPreset == key && appearance.backgroundPath.isBlank()) "✓ $label" else label, fontSize = 9.sp)
                }
            }
        }
        Text("لون الأزرار والهوية", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            colors.forEach { (value, name) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.size(28.dp).background(Color(value), CircleShape)
                        .border(if (appearance.buttonColor == value) 3.dp else 1.dp, Color.White, CircleShape)
                        .clickable {
                            appearance = appearance.copy(buttonColor = value)
                            saveRoyalStoreAppearance(context, restaurantId, appearance)
                            onChanged(appearance)
                        })
                    Text(name, color = Color.White, fontSize = 9.sp)
                }
            }
        }
        Text("ملاءمة الخلفية", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("crop" to "ملء الشاشة", "fit" to "إظهار كاملة", "fill" to "تمديد").forEach { (key, label) ->
                Button(onClick = {
                    appearance = appearance.copy(backgroundFit = key)
                    saveRoyalStoreAppearance(context, restaurantId, appearance)
                    onChanged(appearance)
                }, modifier = Modifier.weight(1f)) {
                    Text(if (appearance.backgroundFit == key) "✓ $label" else label, fontSize = 10.sp)
                }
            }
        }
        Text("موضع الصورة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("top" to "أعلى", "center" to "وسط", "bottom" to "أسفل").forEach { (key, label) ->
                Button(onClick = {
                    appearance = appearance.copy(backgroundPosition = key)
                    saveRoyalStoreAppearance(context, restaurantId, appearance)
                    onChanged(appearance)
                }, modifier = Modifier.weight(1f)) {
                    Text(if (appearance.backgroundPosition == key) "✓ $label" else label, fontSize = 10.sp)
                }
            }
        }
        Text("تعتيم الخلفية: ${(appearance.overlayAlpha * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
        Slider(value = appearance.overlayAlpha, onValueChange = {
            appearance = appearance.copy(overlayAlpha = it)
        }, onValueChangeFinished = {
            saveRoyalStoreAppearance(context, restaurantId, appearance)
            onChanged(appearance)
        }, valueRange = 0f..0.75f)
        OutlinedTextField(
            value = appearance.customTexts["menu_title"] ?: "القائمة",
            onValueChange = { value ->
                appearance = appearance.copy(customTexts = appearance.customTexts + ("menu_title" to value.take(40)))
                saveRoyalStoreAppearance(context, restaurantId, appearance)
                onChanged(appearance)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("عنوان قائمة المنتجات") },
            singleLine = true
        )
        OutlinedTextField(
            value = appearance.customTexts["menu_subtitle"] ?: "طعمٌ يستحقُ التجربة",
            onValueChange = { value ->
                appearance = appearance.copy(customTexts = appearance.customTexts + ("menu_subtitle" to value.take(80)))
                saveRoyalStoreAppearance(context, restaurantId, appearance)
                onChanged(appearance)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("النص أسفل العنوان") },
            singleLine = true
        )
        Text("استدارة البطاقات: ${appearance.cardRadiusDp}", color = Color.White, fontSize = 12.sp)
        Slider(value = appearance.cardRadiusDp.toFloat(), onValueChange = {
            appearance = appearance.copy(cardRadiusDp = it.toInt().coerceIn(4, 28))
        }, onValueChangeFinished = {
            saveRoyalStoreAppearance(context, restaurantId, appearance)
            onChanged(appearance)
        }, valueRange = 4f..28f)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("none" to "ثابت", "fade" to "ظهور ناعم", "lift" to "ارتفاع").forEach { (key, label) ->
                Button(onClick = {
                    appearance = appearance.copy(cardAnimation = key)
                    saveRoyalStoreAppearance(context, restaurantId, appearance)
                    onChanged(appearance)
                }, modifier = Modifier.weight(1f)) {
                    Text(if (appearance.cardAnimation == key) "✓ $label" else label, fontSize = 11.sp)
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = Color(0xFF78D69A), fontSize = 11.sp)
    }
}
