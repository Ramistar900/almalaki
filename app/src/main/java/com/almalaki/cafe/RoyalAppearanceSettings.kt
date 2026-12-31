package com.almalaki.cafe

import android.content.Context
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Slider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Shared appearance contract. Owner values are tenant-scoped and published;
 * customer overrides are stored separately and never modify the store identity.
 */
val LocalRoyalAppearanceSettings = staticCompositionLocalOf { RoyalAppearanceSettings() }

data class RoyalAppearanceSettings(
    val backgroundMode: String = "current_image",
    val backgroundPreset: String = "royal_black",
    val backgroundStart: Int = 0xFF08070B.toInt(),
    val backgroundEnd: Int = 0xFF172A25.toInt(),
    val overlayAlpha: Float = 0.08f,
    val cardColor: Int = 0xFF111111.toInt(),
    val textColor: Int = 0xFFF5F0E5.toInt(),
    val buttonColor: Int = 0xFFD4AF37.toInt(),
    val borderColor: Int = 0xFFD4AF37.toInt(),
    val iconColor: Int = 0xFFD4AF37.toInt(),
    val iconStyle: String = "line",
    val iconVariants: Map<String, String> = emptyMap(),
    val iconColors: Map<String, Int> = emptyMap(),
    val cardShape: String = "rounded",
    /** نمط بطاقة المنتج: cream_gold (كريمي ذهبي) أو emerald_gold (زمردي ذهبي). */
    val productCardStyle: String = "cream_gold",
    /** عملة الأساس التي تُحفظ بها الأسعار (SYP أو TRY أو USD أو EUR). */
    val baseCurrencyCode: String = "SYP",
    /** كم وحدة من كل عملة تساوي وحدة واحدة من عملة الأساس. */
    val currencyRates: Map<String, Double> = emptyMap(),
    val cardMotion: String = "none",
    val menuTitle: String = "القائمة",
    val menuSubtitle: String = "طعمٌ يستحقُ التجربة",
    val clockLabel: String = "",
    val buyButtonText: String = "شراء",
    val currencyLabel: String = "ل.س",
    val backgroundImagePath: String = "",
    val backgroundRemotePath: String = "",
    val backgroundFit: String = "crop",
    val paletteId: String = "gold_ivory",
    val backgroundLibraryId: String = "ivory",
    val isDarkTheme: Boolean = false,
    val searchFollowsTheme: Boolean = true,
    val hiddenCategories: List<String> = emptyList(),
    val showBadges: Boolean = true
) {
    fun toJson(includeLocalPath: Boolean = false): JSONObject = JSONObject().apply {
        put("background_mode", backgroundMode)
        put("background_preset", backgroundPreset)
        put("background_start", backgroundStart)
        put("background_end", backgroundEnd)
        put("overlay_alpha", overlayAlpha.coerceIn(0f, 0.55f).toDouble())
        put("card_color", cardColor)
        put("text_color", textColor)
        put("button_color", buttonColor)
        put("border_color", borderColor)
        put("icon_color", iconColor)
        put("icon_style", iconStyle)
        put("icon_variants", JSONObject().apply { iconVariants.forEach { (key, value) -> if (key in RoyalIcon.values().map { it.name } && value in ROYAL_ICON_STYLES) put(key, value) } })
        put("icon_colors", JSONObject().apply { iconColors.forEach { (key, value) -> if (key in RoyalIcon.values().map { it.name }) put(key, value) } })
        put("card_shape", cardShape)
        put("product_card_style", productCardStyle)
        put("base_currency_code", baseCurrencyCode)
        put(
            "currency_rates",
            JSONObject().also { obj -> currencyRates.forEach { (code, rate) -> obj.put(code, rate) } }
        )
        put("card_motion", cardMotion)
        put("menu_title", menuTitle.take(40))
        put("menu_subtitle", menuSubtitle.take(80))
        put("clock_label", clockLabel.take(30))
        put("buy_button_text", buyButtonText.take(24))
        put("currency_label", currencyLabel.take(12))
        put("background_remote_path", backgroundRemotePath.take(220))
        if (includeLocalPath && backgroundImagePath.isNotBlank()) put("background_image_path", backgroundImagePath.take(320))
        put("background_fit", backgroundFit)
        put("palette_id", paletteId)
        put("background_library_id", backgroundLibraryId)
        put("is_dark_theme", isDarkTheme)
        put("search_follows_theme", searchFollowsTheme)
        put("hidden_categories", org.json.JSONArray(hiddenCategories))
        put("show_badges", showBadges)
    }

    companion object {
        fun fromJson(json: JSONObject?): RoyalAppearanceSettings {
            if (json == null) return RoyalAppearanceSettings()
            val defaults = RoyalAppearanceSettings()
            val mode = json.optString("background_mode", defaults.backgroundMode)
                .takeIf { it in setOf("current_image", "preset", "gradient", "custom_image", "library_solid", "library_gradient", "library_image") } ?: defaults.backgroundMode
            val preset = json.optString("background_preset", defaults.backgroundPreset)
                .takeIf { it in ROYAL_BACKGROUND_PRESETS } ?: defaults.backgroundPreset
            val shape = json.optString("card_shape", defaults.cardShape)
                .takeIf { it in setOf("rounded", "soft", "square", "pill") } ?: defaults.cardShape
            val motion = json.optString("card_motion", defaults.cardMotion)
                .takeIf { it in setOf("none", "glow", "float") } ?: defaults.cardMotion
            val fit = json.optString("background_fit", defaults.backgroundFit)
                .takeIf { it in setOf("crop", "fit", "fill") } ?: defaults.backgroundFit
            return RoyalAppearanceSettings(
                backgroundMode = mode,
                backgroundPreset = preset,
                backgroundStart = json.optInt("background_start", defaults.backgroundStart),
                backgroundEnd = json.optInt("background_end", defaults.backgroundEnd),
                overlayAlpha = json.optDouble("overlay_alpha", defaults.overlayAlpha.toDouble())
                    .toFloat().coerceIn(0f, 0.55f),
                cardColor = json.optInt("card_color", defaults.cardColor),
                textColor = json.optInt("text_color", defaults.textColor),
                buttonColor = json.optInt("button_color", defaults.buttonColor),
                borderColor = json.optInt("border_color", defaults.borderColor),
                iconColor = json.optInt("icon_color", defaults.iconColor),
                iconStyle = json.optString("icon_style", defaults.iconStyle).takeIf { it in ROYAL_ICON_STYLES } ?: defaults.iconStyle,
                iconVariants = json.optJSONObject("icon_variants")?.let { obj ->
                    buildMap { val keys = obj.keys(); while (keys.hasNext()) { val key = keys.next(); val value = obj.optString(key); if (key in RoyalIcon.values().map { it.name } && value in ROYAL_ICON_STYLES) put(key, value) } }
                } ?: emptyMap(),
                iconColors = json.optJSONObject("icon_colors")?.let { obj ->
                    buildMap { val keys = obj.keys(); while (keys.hasNext()) { val key = keys.next(); if (key in RoyalIcon.values().map { it.name }) put(key, obj.optInt(key)) } }
                } ?: emptyMap(),
                cardShape = shape,
                productCardStyle = json.optString("product_card_style", defaults.productCardStyle)
                    .takeIf { it in setOf("cream_gold", "emerald_gold") } ?: defaults.productCardStyle,
                baseCurrencyCode = json.optString("base_currency_code", defaults.baseCurrencyCode)
                    .takeIf { code -> RoyalCurrencyManager.all.any { it.code == code } } ?: defaults.baseCurrencyCode,
                currencyRates = json.optJSONObject("currency_rates")?.let { obj ->
                    obj.keys().asSequence()
                        .associateWith { key -> obj.optDouble(key, 0.0) }
                        .filterValues { it > 0.0 }
                } ?: emptyMap(),
                cardMotion = motion,
                menuTitle = json.optString("menu_title", defaults.menuTitle).take(40),
                menuSubtitle = json.optString("menu_subtitle", defaults.menuSubtitle).take(80),
                clockLabel = json.optString("clock_label", defaults.clockLabel).take(30),
                buyButtonText = json.optString("buy_button_text", defaults.buyButtonText).take(24),
                currencyLabel = json.optString("currency_label", defaults.currencyLabel).take(12),
                backgroundRemotePath = json.optString("background_remote_path", "").take(220),
                backgroundImagePath = json.optString("background_image_path", "").take(320),
                backgroundFit = fit,
                paletteId = json.optString("palette_id", defaults.paletteId).takeIf { ThemeLibrary.palettes.any { palette -> palette.id == it } } ?: defaults.paletteId,
                backgroundLibraryId = json.optString("background_library_id", defaults.backgroundLibraryId).takeIf { ThemeLibrary.backgrounds.any { background -> background.id == it } } ?: defaults.backgroundLibraryId,
                isDarkTheme = json.optBoolean("is_dark_theme", defaults.isDarkTheme),
                searchFollowsTheme = json.optBoolean("search_follows_theme", defaults.searchFollowsTheme),
                hiddenCategories = json.optJSONArray("hidden_categories")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                } ?: emptyList(),
                showBadges = json.optBoolean("show_badges", true)
            )
        }
    }
}

val ROYAL_ICON_STYLES = setOf("line", "solid", "crystal")

val ROYAL_BACKGROUND_PRESETS = setOf(
    "royal_black", "gold", "navy", "emerald", "purple", "pearl"
)

fun royalBackgroundPresetColors(preset: String): Pair<Color, Color> = when (preset) {
    "gold" -> Color(0xFF241A08) to Color(0xFF72521A)
    "navy" -> Color(0xFF071426) to Color(0xFF173B67)
    "emerald" -> Color(0xFF061E18) to Color(0xFF12634B)
    "purple" -> Color(0xFF170D25) to Color(0xFF563078)
    "pearl" -> Color(0xFFF5F0E5) to Color(0xFFD8CDB8)
    else -> Color(0xFF050505) to Color(0xFF151515)
}

private const val ROYAL_APPEARANCE_PREFS = "royal_appearance_settings"
private fun appearancePrefs(context: Context, restaurantId: String) =
    context.getSharedPreferences("${ROYAL_APPEARANCE_PREFS}_${restaurantId}", Context.MODE_PRIVATE)

fun loadRoyalAppearanceSettings(context: Context, restaurantId: String): RoyalAppearanceSettings {
    val raw = appearancePrefs(context, restaurantId).getString("owner_appearance_json", null)
    return runCatching { RoyalAppearanceSettings.fromJson(raw?.let(::JSONObject)) }
        .getOrDefault(RoyalAppearanceSettings())
}

fun saveRoyalAppearanceSettings(
    context: Context,
    restaurantId: String,
    settings: RoyalAppearanceSettings
) {
    require(restaurantId.matches(Regex("^[0-9a-fA-F-]{36}$")))
    appearancePrefs(context, restaurantId).edit()
        .putString("owner_appearance_json", settings.toJson(includeLocalPath = true).toString())
        .apply()
}

fun cacheRemoteRoyalAppearanceSettings(
    context: Context,
    restaurantId: String,
    settings: RoyalAppearanceSettings
) = saveRoyalAppearanceSettings(context, restaurantId, settings)

private fun customerAppearancePrefs(context: Context, customerKey: String) =
    context.getSharedPreferences("royal_customer_appearance_${customerKey}", Context.MODE_PRIVATE)

fun loadRoyalCustomerAppearanceOverride(context: Context, customerKey: String): RoyalAppearanceSettings? {
    if (customerKey.isBlank()) return null
    val raw = customerAppearancePrefs(context, customerKey).getString("override_json", null) ?: return null
    return runCatching { RoyalAppearanceSettings.fromJson(JSONObject(raw)) }.getOrNull()
}

fun saveRoyalCustomerAppearanceOverride(
    context: Context,
    customerKey: String,
    settings: RoyalAppearanceSettings?
) {
    if (customerKey.isBlank()) return
    val editor = customerAppearancePrefs(context, customerKey).edit()
    if (settings == null) editor.remove("override_json")
    else editor.putString("override_json", settings.toJson(includeLocalPath = true).toString())
    editor.apply()
}

@Composable
fun AdminRoyalAppearanceSettings(
    settings: RoyalAppearanceSettings,
    onChange: (RoyalAppearanceSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var appearanceTab by remember { mutableStateOf(0) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val extension = when (mime.lowercase()) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    else -> "jpg"
                }
                val file = File(context.filesDir, "royal_store_background_${UUID.randomUUID()}.$extension")
                context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
                    ?: throw IllegalStateException("تعذر قراءة الصورة")
                onChange(settings.copy(backgroundMode = "custom_image", backgroundImagePath = file.absolutePath, backgroundRemotePath = ""))
            }
        }
    }
    val presets = listOf(
        "royal_black" to "أسود ملكي",
        "gold" to "ذهبي متدرج",
        "navy" to "كحلي وأزرق",
        "emerald" to "أخضر زمردي",
        "purple" to "بنفسجي ملكي",
        "pearl" to "أبيض لؤلؤي"
    )
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("نظام مظهر المتجر", fontSize = 19.sp, color = AdminGold)
            Text("هذه الإعدادات تخص هذا المتجر وتتم مزامنتها للزبائن.", color = AdminCream, fontSize = 12.sp)
            TabRow(selectedTabIndex = appearanceTab) {
                Tab(selected = appearanceTab == 0, onClick = { appearanceTab = 0 }, text = { Text("الخلفيات والألوان") })
                Tab(selected = appearanceTab == 1, onClick = { appearanceTab = 1 }, text = { Text("الأيقونات") })
                Tab(selected = appearanceTab == 2, onClick = { appearanceTab = 2 }, text = { Text("البطاقات والنصوص") })
            }
            if (appearanceTab == 0) {
            Text("لون الثيم", color = AdminGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("اختر اللون العام للواجهة. هذا الاختيار لا يغيّر الخلفية أو لون الأيقونات.", color = AdminCream, fontSize = 11.sp)
            ThemeLibrary.palettes.chunked(4).forEach { paletteRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    paletteRow.forEach { palette ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp)
                                    .background(palette.primary, CircleShape)
                                    .border(
                                        if (settings.paletteId == palette.id) 3.dp else 1.dp,
                                        if (settings.paletteId == palette.id) AdminGold else Color.Gray.copy(alpha = 0.65f),
                                        CircleShape
                                    )
                                    .clickable { onChange(settings.applyLibraryPalette(palette)) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (settings.paletteId == palette.id) {
                                    Text("✓", color = palette.onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                palette.name,
                                color = AdminCream,
                                fontSize = 10.sp,
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    repeat(4 - paletteRow.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("خلفيات المكتبة", color = AdminGold)
            ThemeLibrary.backgrounds.chunked(3).forEach { backgroundRow ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    backgroundRow.forEach { background ->
                        val swatches = when (background) {
                            is AppBackground.Solid -> listOf(background.color, background.color)
                            is AppBackground.Gradient -> background.colors
                            is AppBackground.Image -> listOf(Color(0xFF172A25), Color(0xFF071F19))
                        }
                        Column(
                            modifier = Modifier.weight(1f)
                                .background(androidx.compose.ui.graphics.Brush.linearGradient(swatches), RoundedCornerShape(9.dp))
                                .border(if (settings.backgroundLibraryId == background.id) 3.dp else 1.dp, if (settings.backgroundLibraryId == background.id) AdminGold else Color.Gray, RoundedCornerShape(9.dp))
                                .clickable { onChange(settings.applyLibraryBackground(background)) }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (background is AppBackground.Image) {
                                Image(
                                    painter = painterResource(background.resId),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxWidth().height(38.dp),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Text(background.name, color = Color.White, fontSize = 10.sp)
                        }
                    }
                    repeat(3 - backgroundRow.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(false to "الوضع الفاتح", true to "الوضع الداكن").forEach { (dark, label) ->
                    Button(
                        onClick = { onChange(settings.copy(isDarkTheme = dark)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.isDarkTheme == dark) AdminGold else Color.DarkGray,
                            contentColor = if (settings.isDarkTheme == dark) Color.Black else Color.White
                        )
                    ) { Text(label, fontSize = 11.sp) }
                }
            }
            Text("الخلفية الرئيسية", color = AdminGold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("current_image" to "الصورة الحالية", "preset" to "لون ثابت", "gradient" to "تدرج", "custom_image" to "صورة مخصصة").forEach { (mode, label) ->
                    Button(
                        onClick = { onChange(settings.copy(backgroundMode = mode)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.backgroundMode == mode) AdminGold else Color.DarkGray,
                            contentColor = if (settings.backgroundMode == mode) Color.Black else Color.White
                        )
                    ) { Text(label, fontSize = 11.sp) }
                }
            }
            if (settings.backgroundMode == "preset" || settings.backgroundMode == "gradient") {
                presets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        pair.forEach { (key, label) ->
                            val colors = royalBackgroundPresetColors(key)
                            Column(
                                modifier = Modifier.weight(1f)
                                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(colors.first, colors.second)), RoundedCornerShape(12.dp))
                                    .border(if (settings.backgroundPreset == key) 2.dp else 1.dp, AdminGold, RoundedCornerShape(12.dp))
                                    .clickable { onChange(settings.copy(backgroundPreset = key)) }
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) { Text(label, color = Color.White, fontSize = 12.sp) }
                        }
                    }
                }
            }
            if (settings.backgroundMode == "custom_image") {
                Button(onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.backgroundImagePath.isBlank()) "اختيار صورة خلفية من الجهاز" else "تغيير صورة الخلفية")
                }
                Text(if (settings.backgroundImagePath.isNotBlank()) "تم اختيار صورة الخلفية ✓" else "اختر صورة قبل الحفظ", color = AdminCream, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("crop" to "ملء الشاشة", "fit" to "إظهار كاملة", "fill" to "تمديد").forEach { (fit, label) ->
                        Button(
                            onClick = { onChange(settings.copy(backgroundFit = fit)) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (settings.backgroundFit == fit) AdminGold else Color.DarkGray,
                                contentColor = if (settings.backgroundFit == fit) Color.Black else Color.White
                            )
                        ) { Text(label, fontSize = 10.sp) }
                    }
                }
            }
            if (settings.backgroundMode == "gradient" || settings.backgroundMode == "custom_image" || settings.backgroundMode == "current_image") {
                Text("شفافية طبقة التعتيم: ${(settings.overlayAlpha * 100).toInt()}%", color = AdminCream)
                Slider(
                    value = settings.overlayAlpha,
                    onValueChange = { onChange(settings.copy(overlayAlpha = it)) },
                    valueRange = 0f..0.55f
                )
            }
            }

            if (appearanceTab == 1) {
            Spacer(Modifier.height(3.dp))
            Text("نمط بطاقة المنتج", color = AdminGold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("cream_gold" to "كريمي ذهبي", "emerald_gold" to "زمردي ذهبي").forEach { (key, label) ->
                    Button(
                        onClick = { onChange(settings.copy(productCardStyle = key)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.productCardStyle == key) AdminGold else Color.DarkGray,
                            contentColor = if (settings.productCardStyle == key) Color.Black else Color.White
                        )
                    ) { Text(label, fontSize = 10.sp) }
                }
            }
            Text("شكل البطاقات", color = AdminGold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("rounded" to "ناعم", "soft" to "مستدير", "square" to "مربع", "pill" to "كبسولة").forEach { (key, label) ->
                    Button(
                        onClick = { onChange(settings.copy(cardShape = key)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.cardShape == key) AdminGold else Color.DarkGray,
                            contentColor = if (settings.cardShape == key) Color.Black else Color.White
                        )
                    ) { Text(label, fontSize = 10.sp) }
                }
            }
            Text("حركة البطاقات", color = AdminGold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("none" to "ثابتة", "glow" to "توهج", "float" to "طفو").forEach { (key, label) ->
                    Button(
                        onClick = { onChange(settings.copy(cardMotion = key)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.cardMotion == key) AdminGold else Color.DarkGray,
                            contentColor = if (settings.cardMotion == key) Color.Black else Color.White
                        )
                    ) { Text(label, fontSize = 11.sp) }
                }
            }
            Text("نمط الأيقونات الرسومية", color = AdminGold)
            Text("ثلاثة أشكال مختلفة، ولكل شكل حركة خاصة به.", color = AdminCream, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("line" to "ملكي خطّي", "solid" to "ممتلئ نابض", "crystal" to "كريستالي").forEach { (style, label) ->
                    Column(
                        modifier = Modifier.weight(1f)
                            .background(if (settings.iconStyle == style) Color(0xFF243C32) else Color(0xFF171717), RoundedCornerShape(12.dp))
                            .border(if (settings.iconStyle == style) 2.dp else 1.dp, if (settings.iconStyle == style) AdminGold else Color.Gray, RoundedCornerShape(12.dp))
                            .clickable { onChange(settings.copy(iconStyle = style)) }
                            .padding(horizontal = 5.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CompositionLocalProvider(LocalRoyalAppearanceSettings provides settings.copy(iconStyle = style)) {
                                RoyalAnimatedIcon(
                                    iconRes = R.drawable.royal_customer_nav_cart_animated,
                                    contentDescription = label,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(label, color = AdminCream, fontSize = 10.sp, maxLines = 1)
                        Text(if (settings.iconStyle == style) "محدد ✓" else "اختيار", color = if (settings.iconStyle == style) AdminGold else Color.LightGray, fontSize = 9.sp)
                    }
                }
            }
            Text("لون الأيقونات", color = AdminGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("لون مستقل عن الثيم والخلفية، ويُطبّق على الأيقونات التي لا تملك لوناً مخصصاً.", color = AdminCream, fontSize = 11.sp)
            val iconColorChoices = listOf(
                0xFFD4AF37.toInt() to "ذهبي",
                0xFF20A889.toInt() to "فيروزي",
                0xFF3979C8.toInt() to "أزرق",
                0xFF8B55B8.toInt() to "بنفسجي",
                0xFFF5F0E5.toInt() to "لؤلؤي",
                0xFFEF5350.toInt() to "أحمر",
                0xFF1B5E20.toInt() to "أخضر",
                0xFF808080.toInt() to "رمادي"
            )
            iconColorChoices.chunked(4).forEach { colorRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    colorRow.forEach { (value, label) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp)
                                    .background(Color(value), CircleShape)
                                    .border(
                                        if (settings.iconColor == value) 3.dp else 1.dp,
                                        if (settings.iconColor == value) AdminGold else Color.Gray.copy(alpha = 0.65f),
                                        CircleShape
                                    )
                                    .clickable { onChange(settings.copy(iconColor = value)) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (settings.iconColor == value) {
                                    Text("✓", color = if (value == 0xFFF5F0E5.toInt()) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(label, color = AdminCream, fontSize = 10.sp)
                        }
                    }
                    repeat(4 - colorRow.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("تخصيص كل أيقونة على حدة", color = AdminGold)
            Text("اختر شكلاً ولوناً مستقلاً لكل رمز؛ اتركه على الافتراضي لاستخدام إعدادات الثيم العامة.", color = AdminCream, fontSize = 11.sp)
            RoyalIcon.values().forEach { icon ->
                val key = icon.name
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .background(Color(0xFF171717), RoundedCornerShape(10.dp)).padding(8.dp)
                ) {
                    Text(key.replace('_', ' '), color = AdminCream, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("line" to "خطي", "solid" to "ممتلئ", "crystal" to "كريستالي").forEach { (variant, label) ->
                            Button(
                                onClick = { onChange(settings.copy(iconVariants = settings.iconVariants + (key to variant))) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if ((settings.iconVariants[key] ?: settings.iconStyle) == variant) AdminGold else Color.DarkGray,
                                    contentColor = if ((settings.iconVariants[key] ?: settings.iconStyle) == variant) Color.Black else Color.White
                                )
                            ) { Text(label, fontSize = 9.sp) }
                        }
                    }
                    var customHex by remember(key, settings.iconColors[key], settings.iconColor) {
                        mutableStateOf("%06X".format((settings.iconColors[key] ?: settings.iconColor) and 0xFFFFFF))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(0xFFD4AF37.toInt(), 0xFF20A889.toInt(), 0xFF3979C8.toInt(), 0xFF8B55B8.toInt(), 0xFFF5F0E5.toInt(), 0xFFEF5350.toInt()).forEach { value ->
                            Box(
                                modifier = Modifier.size(25.dp).background(Color(value), RoundedCornerShape(50))
                                    .border(if ((settings.iconColors[key] ?: settings.iconColor) == value) 3.dp else 1.dp, AdminGold, RoundedCornerShape(50))
                                    .clickable { onChange(settings.copy(iconColors = settings.iconColors + (key to value))) }
                            )
                        }
                        Button(onClick = { onChange(settings.copy(iconVariants = settings.iconVariants - key, iconColors = settings.iconColors - key)) }) {
                            Text("افتراضي", fontSize = 9.sp)
                        }
                    }
                    OutlinedTextField(
                        value = customHex,
                        onValueChange = { raw ->
                            customHex = raw.removePrefix("#").filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }.take(6).uppercase()
                            if (customHex.length == 6) {
                                customHex.toLongOrNull(16)?.let { rgb ->
                                    onChange(settings.copy(iconColors = settings.iconColors + (key to (0xFF000000L or rgb).toInt())))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("لون مخصص HEX (#RRGGBB)") },
                        singleLine = true
                    ,
                        colors = royalOutlinedTextFieldColors()
                    )
                }
            }
            }

            if (appearanceTab == 2) {
            Text("شريط البحث", color = AdminGold)
            Text(
                "يحافظ شريط البحث على تصميمه الأساسي، وتتغير ألوانه تلقائياً مع الثيم المختار.",
                color = AdminCream,
                fontSize = 11.sp
            )
            Button(
                onClick = { onChange(settings.copy(searchFollowsTheme = true)) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("إعادة ضبط شريط البحث") }
            val palettes = listOf(
                0xFF111111.toInt() to "أسود",
                0xFF173B67.toInt() to "أزرق",
                0xFF12634B.toInt() to "زمردي",
                0xFF563078.toInt() to "بنفسجي",
                0xFFF5F0E5.toInt() to "لؤلؤي",
                0xFF72521A.toInt() to "ذهبي"
            )
            Text("لون البطاقات", color = AdminCream, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                palettes.forEach { (value, label) ->
                    Column(
                        modifier = Modifier.weight(1f)
                            .background(Color(value), RoundedCornerShape(9.dp))
                            .border(if (settings.cardColor == value) 3.dp else 1.dp, AdminGold, RoundedCornerShape(9.dp))
                            .clickable {
                                val readableText = if (value == 0xFFF5F0E5.toInt()) 0xFF171717.toInt() else 0xFFF5F0E5.toInt()
                                onChange(settings.copy(cardColor = value, textColor = readableText))
                            }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { Text(label, color = if (value == 0xFFF5F0E5.toInt()) Color.Black else Color.White, fontSize = 9.sp) }
                }
            }
            Text("لون النصوص", color = AdminCream, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0xFFF5F0E5.toInt() to "فاتح", 0xFF171717.toInt() to "داكن", 0xFFFFE9A3.toInt() to "ذهبي").forEach { (value, label) ->
                    Button(
                        onClick = { onChange(settings.copy(textColor = value)) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(value), contentColor = if (value == 0xFF171717.toInt()) Color.White else Color.Black)
                    ) { Text(if (settings.textColor == value) "✓ $label" else label, fontSize = 10.sp) }
                }
            }
            Text("لون الأزرار والإطارات", color = AdminCream, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0xFFD4AF37.toInt() to "ذهبي", 0xFF20A889.toInt() to "فيروزي", 0xFF3979C8.toInt() to "أزرق", 0xFF8B55B8.toInt() to "بنفسجي").forEach { (value, label) ->
                    Button(
                        onClick = { onChange(settings.copy(buttonColor = value, borderColor = value)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(value),
                            contentColor = if (value == 0xFFD4AF37.toInt() || value == 0xFF20A889.toInt()) Color.Black else Color.White
                        )
                    ) { Text(if (settings.buttonColor == value) "✓ $label" else label, fontSize = 10.sp) }
                }
            }
            Text("النصوص التي يتحكم بها المالك", color = AdminGold)
            OutlinedTextField(
                value = settings.menuTitle,
                onValueChange = { onChange(settings.copy(menuTitle = it.take(40))) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("عنوان بنر القائمة") },
                singleLine = true
            ,
                colors = royalOutlinedTextFieldColors()
            )
            OutlinedTextField(
                value = settings.menuSubtitle,
                onValueChange = { onChange(settings.copy(menuSubtitle = it.take(80))) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("النص أسفل العنوان") },
                singleLine = true
            ,
                colors = royalOutlinedTextFieldColors()
            )
            OutlinedTextField(
                value = settings.clockLabel,
                onValueChange = { onChange(settings.copy(clockLabel = it.take(30))) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("اسم المنطقة فوق الوقت (للوضع العمودي)") },
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = settings.buyButtonText,
                    onValueChange = { onChange(settings.copy(buyButtonText = it.take(24))) },
                    modifier = Modifier.weight(1f),
                    label = { Text("زر الشراء") },
                    singleLine = true
                ,
                    colors = royalOutlinedTextFieldColors()
                )
                OutlinedTextField(
                    value = settings.currencyLabel,
                    onValueChange = { onChange(settings.copy(currencyLabel = it.take(12))) },
                    modifier = Modifier.weight(1f),
                    label = { Text("رمز العملة") },
                    singleLine = true
                ,
                    colors = royalOutlinedTextFieldColors()
                )
            }
            Text("عملة الأسعار (الأساس)", color = AdminGold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoyalCurrencyManager.all.forEach { currency ->
                    Button(
                        onClick = {
                            onChange(settings.copy(baseCurrencyCode = currency.code, currencyLabel = currency.symbol))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.baseCurrencyCode == currency.code) AdminGold else Color.DarkGray,
                            contentColor = if (settings.baseCurrencyCode == currency.code) Color.Black else Color.White
                        )
                    ) { Text(currency.code, fontSize = 10.sp) }
                }
            }
            val baseCurrency = RoyalCurrencyManager.fromCode(settings.baseCurrencyCode)
            Text(
                "سعر الصرف: كم وحدة من العملة تساوي 1 ${baseCurrency.symbol}. اتركه فارغاً لإخفاء العملة عن الزبائن.",
                color = AdminCream,
                fontSize = 11.sp
            )
            RoyalCurrencyManager.all.filter { it.code != baseCurrency.code }.forEach { currency ->
                val rate = settings.currencyRates[currency.code]
                OutlinedTextField(
                    value = rate?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "",
                    onValueChange = { text ->
                        val parsed = text.replace(",", ".").toDoubleOrNull()
                        val updated = settings.currencyRates.toMutableMap()
                        if (parsed != null && parsed > 0.0) updated[currency.code] = parsed else updated.remove(currency.code)
                        onChange(settings.copy(currencyRates = updated))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("سعر ${currency.arabicName} (${currency.code})") },
                    singleLine = true,
                    colors = royalOutlinedTextFieldColors()
                )
            }
            Text("معاينة فورية", color = AdminGold)
            val previewColors = if (settings.backgroundMode == "library_solid" || settings.backgroundMode == "library_gradient") {
                Color(settings.backgroundStart) to Color(settings.backgroundEnd)
            } else if (settings.backgroundMode == "preset" || settings.backgroundMode == "gradient") {
                royalBackgroundPresetColors(settings.backgroundPreset)
            } else if (settings.backgroundMode == "gradient") {
                Color(settings.backgroundStart) to Color(settings.backgroundEnd)
            } else {
                Color(0xFF101010) to Color(0xFF252525)
            }
            val libraryImage = (ThemeLibrary.backgroundById(settings.backgroundLibraryId) as? AppBackground.Image)
            val previewBitmap = remember(settings.backgroundImagePath) {
                runCatching {
                    if (settings.backgroundImagePath.isBlank()) null
                    else BitmapFactory.decodeFile(settings.backgroundImagePath)?.asImageBitmap()
                }.getOrNull()
            }
            val previewShape = when (settings.cardShape) {
                "soft" -> RoundedCornerShape(18.dp)
                "square" -> RoundedCornerShape(3.dp)
                "pill" -> RoundedCornerShape(28.dp)
                else -> RoundedCornerShape(10.dp)
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(112.dp)
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(previewColors.first, previewColors.second)), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (settings.backgroundMode == "library_image" && libraryImage != null) {
                    Image(
                        painter = painterResource(libraryImage.resId),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else if (settings.backgroundMode == "custom_image" && previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = when (settings.backgroundFit) {
                            "fit" -> ContentScale.Fit
                            "fill" -> ContentScale.FillBounds
                            else -> ContentScale.Crop
                        }
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth(0.82f)
                        .background(Color(settings.cardColor), previewShape)
                        .border(1.dp, Color(settings.borderColor), previewShape)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(settings.menuTitle.ifBlank { "القائمة" }, color = Color(settings.textColor), fontSize = 15.sp)
                    Text(settings.menuSubtitle.ifBlank { "طعمٌ يستحق التجربة" }, color = Color(settings.textColor).copy(alpha = .75f), fontSize = 10.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ThemedIcon(R.drawable.ic_cart, "السلة", tint = Color(settings.iconColor))
                        ThemedIcon(R.drawable.ic_heart, "المفضلة", tint = BrandColors.Red)
                        Text(settings.buyButtonText.ifBlank { "شراء" }, color = Color(settings.buttonColor), fontSize = 12.sp)
                    }
                }
            }
            }

            Button(
                onClick = { onChange(RoyalAppearanceSettings()) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray, contentColor = Color.White)
            ) { Text("استعادة المظهر الملكي الافتراضي") }
        }
    }
}
