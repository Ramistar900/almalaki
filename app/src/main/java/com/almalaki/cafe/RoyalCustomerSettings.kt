package com.almalaki.cafe

import android.content.Intent
import android.net.Uri

import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.UUID

/**
 * ============================================================
 * إعدادات العميل — خط النظام
 * ============================================================
 *
 * هذه الشاشة مسؤولة عن اختيار الخط الافتراضي للنظام.
 *
 * ملاحظة:
 * التطبيق الفعلي للخط على جميع الواجهات سيتم ربطه
 * لاحقًا مع Theme / CompositionLocal الخاص بالتطبيق.
 *
 * هنا نختار الخط ونحفظه فقط عبر RoyalFontManager.
 */
@Composable
fun RoyalCustomerSettings(
    isDarkMode: Boolean,
    onBack: () -> Unit,
    onAccountClick: () -> Unit = {},
    onOrdersClick: () -> Unit = {},
    onThemeToggle: () -> Unit = {},
    customerId: String = "guest",
    onAppearanceChanged: (RoyalCustomerAppearance) -> Unit = {},
    appearanceSettings: RoyalAppearanceSettings = RoyalAppearanceSettings(),
    customerAppearanceOverride: RoyalAppearanceSettings? = null,
    onAppearanceOverrideChange: (RoyalAppearanceSettings?) -> Unit = {}
) {

    /*
     * --------------------------------------------------------
     * الخط العربي الحالي المحفوظ.
     * --------------------------------------------------------
     */
    val savedArabicFont =
        RoyalFontManager.arabicFont.value

    /*
     * --------------------------------------------------------
     * الخط الإنجليزي الحالي المحفوظ.
     * --------------------------------------------------------
     */
    val savedEnglishFont =
        RoyalFontManager.englishFont.value

    /*
     * --------------------------------------------------------
     * الاختيار المؤقت داخل الشاشة.
     *
     * لا يتم الحفظ إلا عند الضغط على "تطبيق".
     * --------------------------------------------------------
     */
    var selectedArabicFont by remember(savedArabicFont) {
        mutableStateOf(savedArabicFont)
    }

    var selectedEnglishFont by remember(savedEnglishFont) {
        mutableStateOf(savedEnglishFont)
    }

    var expandedSection by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val customerBackgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val extension = when (mime.lowercase()) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    else -> "jpg"
                }
                val file = File(context.filesDir, "royal_customer_background_${UUID.randomUUID()}.$extension")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("تعذر قراءة الصورة")
                onAppearanceOverrideChange(
                    appearanceSettings.copy(
                        backgroundMode = "custom_image",
                        backgroundImagePath = file.absolutePath,
                        backgroundRemotePath = ""
                    )
                )
            }
        }
    }
    var developerEmail by remember { mutableStateOf<String?>(null) }
    var emailLoaded by remember { mutableStateOf(false) }
    var showContactInfo by remember { mutableStateOf(false) }
    var contactInfoMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        developerEmail = runCatching { fetchDeveloperContactEmail() }.getOrNull()
        emailLoaded = true
    }

    /*
     * --------------------------------------------------------
     * ألوان واجهة ROYAL.
     * --------------------------------------------------------
     */
    val background =
        if (isDarkMode) {
            Color(0xFF050505)
        } else {
            Color(0xFFF5F0E5)
        }

    val cardColor =
        if (isDarkMode) {
            Color(0xFF111111)
        } else {
            Color.White
        }

    val primaryText =
        if (isDarkMode) {
            Color.White
        } else {
            Color(0xFF171717)
        }

    val secondaryText =
        if (isDarkMode) {
            Color(0xFFBDBDBD)
        } else {
            Color(0xFF555555)
        }

    val gold =
        Color(0xFFD4AF37)

    val goldLight =
        Color(0xFFFFE9A3)

    /*
     * --------------------------------------------------------
     * قائمة الخطوط العربية.
     * --------------------------------------------------------
     */
    val arabicFonts =
        remember {
            RoyalFontManager.getArabicFonts()
        }

    /*
     * --------------------------------------------------------
     * قائمة الخطوط الإنجليزية.
     * --------------------------------------------------------
     */
    val englishFonts =
        remember {
            RoyalFontManager.getEnglishFonts()
        }

    /*
     * --------------------------------------------------------
     * الشاشة.
     * --------------------------------------------------------
     */
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(background)
    ) {

        /*
         * ====================================================
         * الشريط العلوي
         * ====================================================
         */
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 10.dp,
                        vertical = 10.dp
                    ),

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            IconButton(
                onClick = onBack
            ) {

                RoyalIconButton(
                    icon = RoyalIcon.BACK,
                    contentDescription = "رجوع",
                    size = 24.dp,
                    onClick = {},
                    interactive = false,
                    tint = gold
                )
            }

            Spacer(
                modifier =
                    Modifier.width(8.dp)
            )

            Column {

                RoyalCustomerText(
                    text = "إعدادات الملكي",

                    color = gold,

                    fontSize = 21.sp,

                    fontWeight =
                        FontWeight.Bold
                )

                Spacer(
                    modifier =
                        Modifier.height(2.dp)
                )

                RoyalCustomerText(
                    text =
                        "حسابك وطلباتك وتفضيلاتك في مكان واحد",

                    color = secondaryText,

                    fontSize = 12.sp
                )
            }
        }

        /*
         * ====================================================
         * المحتوى
         * ====================================================
         */
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            item {
                RoyalCustomerLanguageSection(customerId = customerId)
            }
            item {
                RoyalSettingsCompactRow(
                    title = "حسابي",
                    glyph = "👤",
                    isDarkMode = isDarkMode,
                    expanded = false,
                    onClick = {
                        onBack()
                        onAccountClick()
                    }
                )
            }
            item {
                RoyalSettingsCompactRow(
                    title = "طلباتي وفواتيري",
                    glyph = "🧾",
                    isDarkMode = isDarkMode,
                    expanded = false,
                    onClick = {
                        onBack()
                        onOrdersClick()
                    }
                )
            }
            item {
                RoyalSettingsCompactRow(
                    title = if (isDarkMode) "الوضع الفاتح" else "الوضع الليلي",
                    glyph = if (isDarkMode) "☀️" else "🌙",
                    isDarkMode = isDarkMode,
                    expanded = false,
                    onClick = onThemeToggle
                )
            }
            item {
                RoyalSettingsCompactRow(
                    title = "خلفية وألوان التطبيق",
                    glyph = "🎨",
                    isDarkMode = isDarkMode,
                    expanded = expandedSection == "appearance",
                    onClick = {
                        expandedSection = if (expandedSection == "appearance") null else "appearance"
                    }
                )
            }
            if (expandedSection == "appearance") {
                item {
                    RoyalSettingsInfoCard(
                        glyph = "🎨",
                        title = "تخصيص الخلفية",
                        message = "اختيارك شخصي على حسابك ولا يغيّر مظهر المتجر عند بقية الزبائن.",
                        isDarkMode = isDarkMode
                    )
                }
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(cardColor, RoundedCornerShape(16.dp))
                            .border(1.dp, gold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onAppearanceOverrideChange(null) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (customerAppearanceOverride == null) gold else Color.DarkGray,
                                contentColor = if (customerAppearanceOverride == null) Color.Black else Color.White
                            )
                        ) {
                            Text("استخدام خلفية المتجر الافتراضية")
                        }
                        Button(
                            onClick = { customerBackgroundPicker.launch("image/*") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color.Black)
                        ) {
                            Text("اختيار صورة خلفية من الجهاز")
                        }
                        Text("الثيمات المعتمدة", color = gold, fontWeight = FontWeight.Bold)
                        ThemeLibrary.themes.chunked(2).forEach { themeRow ->
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                themeRow.forEach { theme ->
                                    val selected = (customerAppearanceOverride ?: appearanceSettings).paletteId == theme.palette.id &&
                                        (customerAppearanceOverride ?: appearanceSettings).backgroundLibraryId == theme.background.id
                                    Column(
                                        modifier = Modifier.weight(1f)
                                            .background(theme.palette.primary, RoundedCornerShape(10.dp))
                                            .border(if (selected) 2.dp else 1.dp, if (selected) gold else Color.Transparent, RoundedCornerShape(10.dp))
                                            .clickable {
                                                onAppearanceOverrideChange(
                                                    (customerAppearanceOverride ?: appearanceSettings).applyLibraryTheme(theme)
                                                )
                                            }
                                            .padding(9.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(theme.palette.name, color = theme.palette.onPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        Text(if (theme.isDark) "ليلي" else "نهاري", color = theme.palette.onPrimary, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                        Text("خلفيات إضافية", color = gold, fontWeight = FontWeight.Bold)
                        ThemeLibrary.backgrounds.chunked(3).forEach { backgroundRow ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                backgroundRow.forEach { background ->
                                    val selected = (customerAppearanceOverride ?: appearanceSettings).backgroundLibraryId == background.id
                                    val swatches = when (background) {
                                        is AppBackground.Solid -> listOf(background.color, background.color)
                                        is AppBackground.Gradient -> background.colors
                                        is AppBackground.Image -> listOf(Color(0xFF172A25), Color(0xFF071F19))
                                    }
                                    Box(
                                        modifier = Modifier.weight(1f).height(42.dp)
                                            .background(androidx.compose.ui.graphics.Brush.linearGradient(swatches), RoundedCornerShape(9.dp))
                                            .border(if (selected) 2.dp else 1.dp, if (selected) gold else Color.Transparent, RoundedCornerShape(9.dp))
                                            .clickable {
                                                onAppearanceOverrideChange(
                                                    (customerAppearanceOverride ?: appearanceSettings).applyLibraryBackground(background)
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (background is AppBackground.Image) {
                                            Image(
                                                painter = painterResource(background.resId),
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                        Text(background.name, color = if (background is AppBackground.Image) Color.White else Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf(false to "فاتح", true to "داكن").forEach { (dark, label) ->
                                Button(
                                    onClick = {
                                        onAppearanceOverrideChange(
                                            (customerAppearanceOverride ?: appearanceSettings).copy(isDarkTheme = dark)
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if ((customerAppearanceOverride ?: appearanceSettings).isDarkTheme == dark) gold else Color.DarkGray,
                                        contentColor = if ((customerAppearanceOverride ?: appearanceSettings).isDarkTheme == dark) Color.Black else Color.White
                                    )
                                ) { Text(label, fontSize = 11.sp) }
                            }
                        }
                        listOf(
                            "royal_black" to "أسود ملكي",
                            "gold" to "ذهبي متدرج",
                            "navy" to "كحلي وأزرق",
                            "emerald" to "أخضر زمردي",
                            "purple" to "بنفسجي ملكي",
                            "pearl" to "أبيض لؤلؤي"
                        ).forEach { (preset, label) ->
                            val selected = customerAppearanceOverride?.backgroundPreset == preset
                            val colors = royalBackgroundPresetColors(preset)
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(listOf(colors.first, colors.second)),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(if (selected) 2.dp else 1.dp, if (selected) gold else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable {
                                        onAppearanceOverrideChange(
                                            appearanceSettings.copy(
                                                backgroundMode = "preset",
                                                backgroundPreset = preset
                                            )
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (selected) "✓  $label" else label, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item {
                RoyalSettingsCompactRow(
                    title = "خط التطبيق",
                    glyph = "🔤",
                    isDarkMode = isDarkMode,
                    expanded = expandedSection == "fonts",
                    onClick = {
                        expandedSection = if (expandedSection == "fonts") null else "fonts"
                    }
                )
            }
            if (expandedSection == "fonts") {
                item {
                    RoyalFontSettingsInfoCard(
                        cardColor = cardColor,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        gold = gold,
                        goldLight = goldLight
                    )
                }
                item {
                    RoyalCustomerText(
                        text = "الخط العربي",
                        modifier = Modifier.padding(top = 3.dp, bottom = 1.dp),
                        color = gold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(items = arabicFonts, key = { "ar_${it.id.name}" }) { font ->
                    RoyalFontChoiceCard(
                        font = font,
                        selected = selectedArabicFont == font.id,
                        isDarkMode = isDarkMode,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        gold = gold,
                        goldLight = goldLight,
                        onClick = { selectedArabicFont = font.id }
                    )
                }
                item {
                    RoyalCustomerText(
                        text = "الخط الإنجليزي",
                        modifier = Modifier.padding(top = 5.dp, bottom = 1.dp),
                        color = gold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(items = englishFonts, key = { "en_${it.id.name}" }) { font ->
                    RoyalFontChoiceCard(
                        font = font,
                        selected = selectedEnglishFont == font.id,
                        isDarkMode = isDarkMode,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        gold = gold,
                        goldLight = goldLight,
                        onClick = { selectedEnglishFont = font.id }
                    )
                }
                item {
                    Button(
                        onClick = {
                            RoyalFontManager.saveCustomerFonts(context, customerId, selectedArabicFont, selectedEnglishFont)
                            expandedSection = null
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gold,
                            contentColor = Color.Black
                        )
                    ) {
                        RoyalCustomerText("💾  حفظ الخطوط", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                RoyalCustomerAppearanceSection(
                    customerId = customerId,
                    isDarkMode = isDarkMode,
                    onAppearanceChanged = onAppearanceChanged
                )
            }
            item {
                RoyalSettingsCompactRow(
                    title = "الأخبار والإشعارات",
                    glyph = "🔔",
                    isDarkMode = isDarkMode,
                    expanded = expandedSection == "news",
                    onClick = {
                        expandedSection = if (expandedSection == "news") null else "news"
                    }
                )
            }
            if (expandedSection == "news") {
                item {
                    RoyalSettingsInfoCard(
                        glyph = "🔔",
                        title = "أخبار المتجر",
                        message = "تظهر رسائل وأخبار المتجر عبر الشريط الإخباري في الواجهة الرئيسية.",
                        isDarkMode = isDarkMode
                    )
                }
            }
            item {
                RoyalSettingsCompactRow(
                    title = "معلومات التطبيق ومشاركته",
                    glyph = "ℹ️",
                    isDarkMode = isDarkMode,
                    expanded = expandedSection == "sharing",
                    onClick = {
                        expandedSection = if (expandedSection == "sharing") null else "sharing"
                    }
                )
            }
            if (expandedSection == "sharing") {
                item {
                    RoyalSettingsInfoCard(
                        glyph = "ℹ️",
                        title = "تطبيق الملكي",
                        message = "واجهة العميل لعرض قائمة المتجر وإرسال الطلبات ومتابعة سجلها.",
                        isDarkMode = isDarkMode
                    )
                }
                item {
                    CustomerAppSharing(isDarkMode = isDarkMode)
                }
            }
            item {
                RoyalSettingsActionCard(
                    glyph = "🔒",
                    title = "سياسة الخصوصية",
                    subtitle = "تعرف على البيانات التي يستخدمها التطبيق وكيفية التعامل معها",
                    isDarkMode = isDarkMode,
                    onClick = {
                        expandedSection = if (expandedSection == "privacy") null else "privacy"
                    }
                )
            }
            if (expandedSection == "privacy") {
                item {
                    RoyalSettingsInfoCard(
                        glyph = "👤",
                        title = "المعلومات التي قد نستخدمها",
                        message = "قد نعالج بيانات الحساب التي تقدمها مثل الاسم ورقم الهاتف والعنوان، وبيانات المتجر الذي تختاره، ومعلومات الطلبات والفواتير اللازمة لتقديم الخدمة.",
                        isDarkMode = isDarkMode
                    )
                }
                item {
                    RoyalSettingsInfoCard(
                        glyph = "📋",
                        title = "لماذا نستخدم بياناتك؟",
                        message = "نستخدمها لإنشاء الحساب وربطه بالمتجر، واستقبال الطلبات وتنفيذها ومتابعتها، وإظهار سجل الطلبات، وتقديم المساعدة عند الحاجة.",
                        isDarkMode = isDarkMode
                    )
                }
                item {
                    RoyalSettingsInfoCard(
                        glyph = "🤝",
                        title = "مشاركة المعلومات",
                        message = "تُشارك تفاصيل الطلب مع المتجر الذي اخترته بالقدر اللازم لتنفيذه. وقد تُعالج بعض البيانات عبر مزودي الخدمات التقنية اللازمة لتشغيل التطبيق. لا نبيع بيانات المستخدمين ولا نؤجرها.",
                        isDarkMode = isDarkMode
                    )
                }
                item {
                    RoyalSettingsInfoCard(
                        glyph = "🛡️",
                        title = "حماية بياناتك والتحكم بها",
                        message = "نعمل على قصر استخدام البيانات على أغراض تشغيل التطبيق وتقديم الخدمة، ونتخذ إجراءات تقنية وتنظيمية مناسبة لحمايتها. يمكنك مراجعة معلومات حسابك وتحديث المتاح منها من داخل التطبيق. لا توجد وسيلة نقل أو تخزين إلكتروني تضمن الحماية المطلقة.",
                        isDarkMode = isDarkMode
                    )
                }
                item {
                    RoyalSettingsInfoCard(
                        glyph = "✉️",
                        title = "الاستفسارات والخصوصية",
                        message = "للاستفسار عن الخصوصية أو طلب المساعدة، استخدم خيار «تواصل مع المطوّر» أسفل هذه الصفحة.",
                        isDarkMode = isDarkMode
                    )
                }
            }
            item {
                RoyalSettingsActionCard(
                    glyph = "✉️",
                    title = "تواصل مع المطوّر",
                    subtitle = if (developerEmail.isNullOrBlank()) {
                        "سيظهر البريد هنا بعد إضافته من قسم المطوّر"
                    } else {
                        "إرسال رسالة إلى فريق تطبيق الملكي"
                    },
                    isDarkMode = isDarkMode,
                    onClick = {
                        val email = developerEmail?.trim().orEmpty()
                        if (!emailLoaded || email.isBlank()) {
                            contactInfoMessage = "لم يضف المطوّر عنوان Gmail بعد. يمكن إضافته أو تغييره لاحقاً من قسم المطوّر."
                            showContactInfo = true
                        } else {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$email")
                                putExtra(Intent.EXTRA_SUBJECT, "رسالة إلى مطوّر تطبيق الملكي")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "مرحباً،\n\nأرغب بالتواصل بخصوص تطبيق الملكي.\n\n"
                                )
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(mailIntent, "التواصل مع مطوّر الملكي")
                                )
                            }.onFailure {
                                contactInfoMessage = "تعذر فتح تطبيق البريد على هذا الجهاز. تأكد من وجود تطبيق بريد مثبت."
                                showContactInfo = true
                            }
                        }
                    }
                )
            }
            item {
                Spacer(Modifier.height(12.dp))
                RoyalCustomerText(
                    text = "الملكي — تجربة تسوّق وطلب أكثر سهولة",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    color = secondaryText,
                    fontSize = 11.sp
                )
            }
        }
    }

    if (showContactInfo) {
        AlertDialog(
            onDismissRequest = { showContactInfo = false },
            title = { RoyalCustomerText("التواصل مع المطوّر", color = gold) },
            text = { RoyalCustomerText(contactInfoMessage, color = primaryText) },
            confirmButton = {
                Button(
                    onClick = { showContactInfo = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold,
                        contentColor = Color.Black
                    )
                ) {
                    RoyalCustomerText("حسناً")
                }
            },
            containerColor = cardColor
        )
    }
}


/**
 * ============================================================
 * بطاقة تعريف نظام الخط
 * ============================================================
 */
@Composable
private fun RoyalFontSettingsInfoCard(
    cardColor: Color,
    primaryText: Color,
    secondaryText: Color,
    gold: Color,
    goldLight: Color
) {

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    color = cardColor,
                    shape = RoundedCornerShape(18.dp)
                )
                .border(
                    width = 1.dp,
                    color =
                        gold.copy(
                            alpha = 0.45f
                        ),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(16.dp)
    ) {

        RoyalCustomerText(
            text = "خط النظام",

            color = gold,

            fontSize = 17.sp,

            fontWeight =
                FontWeight.Bold
        )

        Spacer(
            modifier =
                Modifier.height(7.dp)
        )

        RoyalCustomerText(
            text =
                "اختر الخط الذي تريد استخدامه كخط افتراضي للتطبيق. " +
                    "يمكن إضافة خطوط جديدة لاحقًا إلى النظام.",

            color = secondaryText,

            fontSize = 13.sp,

            lineHeight = 21.sp
        )

        Spacer(
            modifier =
                Modifier.height(10.dp)
        )

        RoyalCustomerText(
            text =
                "سيتم حفظ اختيارك على الجهاز.",

            color =
                goldLight.copy(
                    alpha = 0.85f
                ),

            fontSize = 12.sp
        )
    }
}


/**
 * ============================================================
 * بطاقة اختيار الخط
 * ============================================================
 */
@Composable
private fun RoyalFontChoiceCard(
    font: RoyalFontDefinition,
    selected: Boolean,
    isDarkMode: Boolean,
    primaryText: Color,
    secondaryText: Color,
    gold: Color,
    goldLight: Color,
    onClick: () -> Unit
) {

    val cardBackground =
        if (selected) {

            if (isDarkMode) {
                Color(0xFF211B0A)
            } else {
                Color(0xFFFFF8DE)
            }

        } else {

            if (isDarkMode) {
                Color(0xFF111111)
            } else {
                Color.White
            }
        }

    val borderColor =
        if (selected) {
            gold
        } else {
            gold.copy(alpha = 0.22f)
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    color = cardBackground,
                    shape =
                        RoundedCornerShape(16.dp)
                )
                .border(
                    width =
                        if (selected) {
                            1.5.dp
                        } else {
                            1.dp
                        },
                    color = borderColor,
                    shape =
                        RoundedCornerShape(16.dp)
                )
                .clickable(
                    onClick = onClick
                )
                .padding(
                    horizontal = 15.dp,
                    vertical = 13.dp
                ),

        verticalAlignment =
            Alignment.CenterVertically
    ) {

        /*
         * ----------------------------------------------------
         * علامة الاختيار
         * ----------------------------------------------------
         */
        Box(
            modifier =
                Modifier
                    .width(28.dp)
                    .height(28.dp)
                    .background(
                        color =
                            if (selected) {
                                gold
                            } else {
                                Color.Transparent
                            },
                        shape =
                            RoundedCornerShape(50)
                    )
                    .border(
                        width = 1.dp,
                        color =
                            if (selected) {
                                gold
                            } else {
                                gold.copy(
                                    alpha = 0.5f
                                )
                            },
                        shape =
                            RoundedCornerShape(50)
                    ),

            contentAlignment =
                Alignment.Center
        ) {

            if (selected) {

                RoyalCustomerText(
                    text = "✓",

                    color = Color.Black,

                    fontSize = 16.sp,

                    fontWeight =
                        FontWeight.Bold
                )
            }
        }

        Spacer(
            modifier =
                Modifier.width(13.dp)
        )

        /*
         * ----------------------------------------------------
         * اسم الخط + المعاينة
         * ----------------------------------------------------
         */
        Column(
            modifier =
                Modifier.weight(1f)
        ) {

            RoyalCustomerText(
                text = font.name,

                color =
                    if (selected) {
                        gold
                    } else {
                        primaryText
                    },

                fontSize = 15.sp,

                fontWeight =
                    FontWeight.Bold
            )

            Spacer(
                modifier =
                    Modifier.height(5.dp)
            )

            RoyalCustomerText(
    text =
        if (
            font.language ==
                RoyalFontLanguage.ARABIC
        ) {
            "سحر الشرق يبدأ من دمشق"
        } else {
            "The Magic of the East Begins in Damascus"
        },

    color =
        if (selected) {
            goldLight
        } else {
            secondaryText
        },

    fontFamily =
        font.family,

    fontSize = 17.sp,

    maxLines = 1
)
        }
    }
}


@Composable
private fun RoyalSettingsCompactRow(
    title: String,
    glyph: String,
    isDarkMode: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val gold = Color(0xFFD4AF37)
    val cardColor = if (isDarkMode) Color(0xFF111111) else Color.White
    val primaryText = if (isDarkMode) Color.White else Color(0xFF171717)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardColor, RoundedCornerShape(16.dp))
            .border(1.dp, gold.copy(alpha = if (expanded) 0.75f else 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(38.dp)
                .background(Color(0xFF123529), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            RoyalCustomerText(
                text = glyph,
                color = Color(0xFFFFE9A3),
                fontSize = if (glyph == "Aa") 16.sp else 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        RoyalCustomerText(
            text = title,
            modifier = Modifier.weight(1f),
            color = primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        RoyalCustomerText(
            text = if (expanded) "⌃" else "‹",
            color = gold,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RoyalSettingsSectionHeading(
    title: String,
    subtitle: String,
    glyph: String = "✦"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(42.dp)
                .background(
                    Color(0xFF123529),
                    RoundedCornerShape(14.dp)
                )
                .border(
                    1.dp,
                    Color(0xFFD4AF37).copy(alpha = 0.45f),
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            RoyalCustomerText(
                text = glyph,
                color = Color(0xFFFFE9A3),
                fontSize = if (glyph == "Aa") 16.sp else 21.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(11.dp))
        Column {
            RoyalCustomerText(
                text = title,
                color = Color(0xFFD4AF37),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            RoyalCustomerText(
                text = subtitle,
                color = Color(0xFF8C877B),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun RoyalSettingsActionCard(
    glyph: String,
    title: String,
    subtitle: String,
    isDarkMode: Boolean,
    onClick: () -> Unit
) {
    val gold = Color(0xFFD4AF37)
    val cardColor = if (isDarkMode) Color(0xFF111111) else Color.White
    val primaryText = if (isDarkMode) Color.White else Color(0xFF171717)
    val secondaryText = if (isDarkMode) Color(0xFFBDBDBD) else Color(0xFF555555)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardColor, RoundedCornerShape(17.dp))
            .border(1.dp, gold.copy(alpha = 0.42f), RoundedCornerShape(17.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(43.dp)
                .height(43.dp)
                .background(
                    if (isDarkMode) Color(0xFF18372C) else Color(0xFFFFF3CD),
                    RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            RoyalCustomerText(
                text = glyph,
                color = gold,
                fontSize = if (glyph == "Aa") 17.sp else 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            RoyalCustomerText(
                text = title,
                color = primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            RoyalCustomerText(
                text = subtitle,
                color = secondaryText,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        RoyalCustomerText(
            text = "‹",
            color = gold,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RoyalSettingsInfoCard(
    glyph: String,
    title: String,
    message: String,
    isDarkMode: Boolean
) {
    val gold = Color(0xFFD4AF37)
    val cardColor = if (isDarkMode) Color(0xFF111111) else Color.White
    val primaryText = if (isDarkMode) Color.White else Color(0xFF171717)
    val secondaryText = if (isDarkMode) Color(0xFFBDBDBD) else Color(0xFF555555)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardColor, RoundedCornerShape(17.dp))
            .border(1.dp, gold.copy(alpha = 0.28f), RoundedCornerShape(17.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(38.dp)
                .background(
                    if (isDarkMode) Color(0xFF18372C) else Color(0xFFFFF3CD),
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            RoyalCustomerText(
                text = glyph,
                color = gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            RoyalCustomerText(
                text = title,
                color = primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(5.dp))
            RoyalCustomerText(
                text = message,
                color = secondaryText,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }
    }
}
