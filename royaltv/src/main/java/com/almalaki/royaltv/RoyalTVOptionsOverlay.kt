package com.almalaki.royaltv

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import com.almalaki.royalsounds.RoyalUiSound
import com.almalaki.royalsounds.RoyalUiSounds
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility

private val OptionsGold: Color get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF8A6500) else Color(0xFFD4AF37)
private val OptionsBlack: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFF7F9FB) else Color(0xFF080C12)
private val OptionsCard: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFFE8EEF2) else Color(0xFF171B23)
private val OptionsText: Color
    get() = if (RoyalTVAppearanceSettings.isDayMode) Color(0xFF17232B) else Color(0xFFDCE5EE)
private val OptionsFieldGreen = Color(0xFF087653)
private val OptionsButtonText = Color(0xFF080C12)
private val OptionsFieldBorder = Color(0xFF36B879)

private const val HOME_SCREEN_BROADCAST_TITLE =
"بث الشاشة إلى ROYAL TV"

private data class RoyalOption(
val icon: String,
val title: String,
val description: String
)

private val royalOptions = listOf(
RoyalOption(
icon = "bluetooth",
title = "البلوتوث",
description = "فتح إعدادات Bluetooth في Android لإقران الأجهزة وإدارتها"
),
RoyalOption(
icon = "wifi",
title = "Wi-Fi و Wi-Fi Direct",
description = "الاتصال المحلي والمباشر بين الأجهزة"
),
RoyalOption(
icon = "security",
title = "أذونات الاتصال",
description = "متابعة أذونات البلوتوث والشبكة"
),
RoyalOption(
icon = "tv",
title = "إدارة الشاشات",
description = "إعداد الأجهزة وأسماء الشاشات"
),
RoyalOption(
icon = "sync",
title = "الاتصال التلقائي",
description = "إعادة المحاولة تلقائيًا عند فتح إدارة الشاشات"
),
RoyalOption(
icon = "tune",
title = "إعدادات القناة",
description = "تغيير شعار البث والوقت والمنطقة ونص الشريط الإخباري"
),
RoyalOption(
icon = "backup",
title = "الحفظ والاستعادة",
description = "خيارات حفظ إعدادات ROYAL TV"
),
RoyalOption(
icon = "sleep",
title = "مؤقت النوم",
description = "إغلاق تطبيق ROYAL TV تلقائيًا بعد مدة محددة"
),
RoyalOption(
icon = "tune",
title = "الأصوات والإشعارات",
description = "تخفيف أصوات الأزرار والتنبيهات أو إيقافها وضبط مستواها"
),
RoyalOption(
icon = "appearance",
title = "وضع الليل والنهار",
description = "اختيار المظهر الليلي أو النهاري أو التبديل التلقائي"
),
RoyalOption(
    icon = "tv",
    title = HOME_SCREEN_BROADCAST_TITLE,
    description = "بث الشاشة مباشرة إلى شاشة ROYAL TV المتصلة عبر Wi-Fi Direct"
),
RoyalOption(
    icon = "store",
    title = "تنشيط المتجر وربط التلفاز",
    description = "أدخل رمز المالك لفتح الطلبات والعروض وجديدنا"
),
RoyalOption(
    icon = "store",
    title = "بيانات المتجر",
    description = "عرض بيانات المتجر المتصل بـ ROYAL TV"
),
RoyalOption(
    icon = "tv",
    title = "ربط الشاشات",
    description = "ربط هذه الشاشة بشاشات ROYAL TV الأخرى"
),
RoyalOption(
    icon = "share",
    title = "مشاركة التطبيق",
    description = "شارك رابط تنزيل ROYAL TV الرسمي"
)
)

@Composable
fun RoyalTVOptionsOverlay(
modifier: Modifier = Modifier,
onRequestHomeScreenBroadcast: () -> Unit = {},
onRequestStoreActivation: () -> Unit = {},
onRequestStoreDashboard: () -> Unit = {},
onRequestPeerSetup: () -> Unit = {},
storeActivated: Boolean = false,
onStartSleepTimer: (Long) -> Unit = {},
onCancelSleepTimer: () -> Unit = {},
onRequestExit: () -> Unit = {}
) {
var menuOpen by remember {
mutableStateOf(false)
}
val context = LocalContext.current
LaunchedEffect(context) {
    RoyalTVBroadcastSettings.initialize(context)
    RoyalTVTickerManager.initialize(context)
}
var showBroadcastSettings by remember { mutableStateOf(false) }
var showScreenManager by remember { mutableStateOf(false) }
var showAutoConnect by remember { mutableStateOf(false) }
var showBackupRestore by remember { mutableStateOf(false) }
var showSleepTimer by remember { mutableStateOf(false) }
var showAppearance by remember { mutableStateOf(false) }
var showSoundSettings by remember { mutableStateOf(false) }
var soundsEnabled by remember { mutableStateOf(RoyalUiSounds.isEnabled(context)) }
var soundsVolume by remember { mutableStateOf(RoyalUiSounds.getVolume(context)) }

val backupExportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
) { uri ->
    if (uri != null) {
        val saved = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(RoyalTVOptionsBackup.export(context).toByteArray(Charsets.UTF_8))
            } ?: error("تعذر فتح ملف النسخة الاحتياطية")
        }.isSuccess
        Toast.makeText(context, if (saved) "تم حفظ نسخة الإعدادات" else "تعذر حفظ النسخة الاحتياطية", Toast.LENGTH_LONG).show()
    }
}
val backupImportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
) { uri ->
    if (uri != null) {
        val restored = runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("تعذر قراءة الملف")
            RoyalTVOptionsBackup.import(context, raw)
        }.getOrDefault(false)
        Toast.makeText(context, if (restored) "تمت استعادة إعدادات ROYAL TV" else "الملف غير صالح أو تعذرت استعادته", Toast.LENGTH_LONG).show()
    }
}

var selectedOption by remember {
    mutableStateOf<RoyalOption?>(null)
}

val rotation by animateFloatAsState(
    targetValue = if (menuOpen) 180f else 0f,
    animationSpec = tween(320),
    label = "royal_options_rotation"
)

val buttonScale = remember {
    Animatable(1f)
}

val scope = rememberCoroutineScope()

Box(
    modifier = modifier.fillMaxSize()
) {
    if (menuOpen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.Black.copy(alpha = 0.58f)
                )
                .clickable {
                    menuOpen = false
                }
        )
    }

    AnimatedVisibility(
        visible = menuOpen,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .fillMaxHeight()
            .fillMaxWidth(0.86f)
            .widthIn(max = 340.dp),
        enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(320)
        ) + fadeIn(
            animationSpec = tween(240)
        ),
        exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(260)
        ) + fadeOut(
            animationSpec = tween(180)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    color = OptionsBlack,
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        bottomStart = 18.dp
                    )
                )
                .border(
                    width = 1.dp,
                    color = OptionsGold.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        bottomStart = 18.dp
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ROYAL TV",
                        color = OptionsGold,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        text = "خيارات القناة والاتصال",
                        color = OptionsText.copy(alpha = 0.85f),
                        fontSize = 12.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, OptionsGold.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                            .clickable { menuOpen = false }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("خيارات", color = OptionsGold, fontSize = 13.sp)
                        RoyalTVIcon(name = "settings", tint = OptionsGold, modifier = Modifier.size(16.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.dp, OptionsGold.copy(alpha = 0.5f), CircleShape)
                            .clickable { menuOpen = false },
                        contentAlignment = Alignment.Center
                    ) {
                        RoyalTVIcon(name = "close", tint = OptionsText, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightOneDp()
                    .background(
                        OptionsGold.copy(alpha = 0.65f)
                    )
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(
                        rememberScrollState()
                    )
                    .padding(top = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                royalOptions.forEach { option ->
                    val isSelected = selectedOption == option

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(
                                RoundedCornerShape(12.dp)
                            )
                            .background(
                                if (isSelected) {
                                    OptionsGold.copy(alpha = 0.14f)
                                } else {
                                    OptionsCard
                                }
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    OptionsGold
                                } else {
                                    OptionsGold.copy(alpha = 0.24f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedOption = option

                                menuOpen = false
                                when (option.title) {
                                    HOME_SCREEN_BROADCAST_TITLE -> onRequestHomeScreenBroadcast()
                                     "تنشيط المتجر وربط التلفاز" -> onRequestStoreActivation()
                                    "بيانات المتجر" -> onRequestStoreDashboard()
                                    "ربط الشاشات" -> onRequestPeerSetup()
                                    "إعدادات القناة" -> showBroadcastSettings = true
                                    "البلوتوث" -> openRoyalSystemSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                                    "Wi-Fi و Wi-Fi Direct" -> openRoyalSystemSettings(context, Settings.ACTION_WIFI_SETTINGS)
                                    "أذونات الاتصال" -> openRoyalSystemSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                    "إدارة الشاشات" -> showScreenManager = true
                                    "الاتصال التلقائي" -> showAutoConnect = true
                                    "الحفظ والاستعادة" -> showBackupRestore = true
                                    "مؤقت النوم" -> showSleepTimer = true
                                    "وضع الليل والنهار" -> showAppearance = true
                                    "الأصوات والإشعارات" -> showSoundSettings = true
                                    "مشاركة التطبيق" -> {
                                        val downloadUrl = "https://github.com/Ramistar900/almalaki/releases/latest"
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "تنزيل ROYAL TV")
                                            putExtra(Intent.EXTRA_TEXT, "حمّل تطبيق ROYAL TV من الرابط الرسمي:\n$downloadUrl")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة ROYAL TV"))
                                    }
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(OptionsGold.copy(alpha = 0.12f))
                                .border(1.5.dp, OptionsGold.copy(alpha = if (isSelected) 1f else 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            RoyalTVIcon(
                                name = option.icon,
                                tint = OptionsGold,
                                modifier = Modifier.size(24.dp),
                                contentDescription = option.title
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = option.title,
                                color = if (isSelected) OptionsGold else OptionsText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = option.description,
                                color = OptionsText.copy(alpha = 0.75f),
                                fontSize = 12.sp
                            )
                        }

                        RoyalTVIcon(
                            name = "chevron",
                            tint = OptionsGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OptionsCard)
                    .border(1.dp, OptionsGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val selected = selectedOption
                if (selected == null) {
                    Text("اختر قسمًا لعرض خياراته.", color = OptionsText, fontSize = 12.sp)
                } else {
                    Text(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            withStyle(androidx.compose.ui.text.SpanStyle(color = OptionsGold, fontWeight = FontWeight.Bold)) {
                                append("تم اختيار: ")
                            }
                            withStyle(androidx.compose.ui.text.SpanStyle(color = OptionsText, fontWeight = FontWeight.Bold)) {
                                append(selected.title)
                            }
                        },
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (selected.title == HOME_SCREEN_BROADCAST_TITLE) {
                            "تم طلب فتح إذن مشاركة الشاشة."
                        } else {
                            "تم فتح الوظيفة المرتبطة بهذا الخيار."
                        },
                        color = OptionsText.copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
            .graphicsLayer {
                scaleX = buttonScale.value
                scaleY = buttonScale.value
            }
            .clip(RoundedCornerShape(14.dp))
            .background(OptionsBlack)
            .border(
                width = 1.5.dp,
                color = OptionsGold,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable {
                scope.launch {
                    buttonScale.animateTo(
                        targetValue = 0.88f,
                        animationSpec = tween(75)
                    )
                    buttonScale.animateTo(
                        targetValue = 1.08f,
                        animationSpec = tween(110)
                    )
                    buttonScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(130)
                    )
                }

                menuOpen = !menuOpen
            }
            .padding(
                horizontal = 10.dp,
                vertical = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        RoyalTVIcon(
            name = "settings",
            tint = OptionsGold,
            modifier = Modifier.size(22.dp).graphicsLayer {
                rotationZ = rotation
            }
        )

        Text(
            text = "خيارات",
            color = OptionsGold,
            fontSize = 12.sp
        )
    }

    // زر خروج مستقل عن قائمة الخيارات.
    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(OptionsBlack)
            .border(
                width = 1.5.dp,
                color = OptionsGold,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable {
                onRequestExit()
            }
            .padding(
                horizontal = 12.dp,
                vertical = 9.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RoyalTVIcon(
            name = "exit",
            tint = OptionsGold,
            modifier = Modifier.size(22.dp),
            contentDescription = "الخروج من القناة"
        )
        Text(
            text = "خروج",
            color = OptionsGold,
            fontSize = 12.sp
        )
    }

    if (showSleepTimer) {
        var minutes by remember { mutableIntStateOf(30) }
        RoyalTVDialogFrame(
            onDismiss = { showSleepTimer = false },
            title = "مؤقت النوم",
            subtitle = "إغلاق ROYAL TV تلقائيًا بعد مدة محددة",
            footer = {
                RoyalDialogButton("بدء المؤقت", primary = true, onClick = {
                    onStartSleepTimer(minutes.toLong())
                    showSleepTimer = false
                    Toast.makeText(context, "تم ضبط مؤقت النوم لمدة $minutes دقيقة", Toast.LENGTH_LONG).show()
                })
                RoyalDialogButton("إلغاء المؤقت", onClick = {
                    onCancelSleepTimer()
                    Toast.makeText(context, "تم إلغاء مؤقت النوم", Toast.LENGTH_SHORT).show()
                })
                RoyalDialogButton("إعدادات سكون الشاشة", onClick = {
                    showSleepTimer = false
                    openRoyalSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS)
                })
            }
        ) {
            RoyalDialogCard {
                Text("مدة الإغلاق: $minutes دقيقة", color = OptionsGold, fontWeight = FontWeight.Bold)
                androidx.compose.material3.Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = (it.toInt() / 5 * 5).coerceIn(5, 240) },
                    valueRange = 5f..240f,
                    steps = 46
                )
            }
            Text(
                "عند انتهاء المؤقت سيغلق التطبيق ويترك الشاشة للنظام. إطفاء الجهاز بالكامل يحتاج صلاحية نظام لا يملكها التطبيق العادي.",
                color = OptionsText.copy(alpha = 0.82f),
                fontSize = 11.sp
            )
        }
    }
    if (showSoundSettings) {
        RoyalTVDialogFrame(
            onDismiss = { showSoundSettings = false },
            title = "الأصوات والإشعارات",
            subtitle = "تحكّم في أصوات الأزرار والتنقل والتنبيهات",
            footer = {
                RoyalDialogButton("إغلاق", primary = true, onClick = { showSoundSettings = false })
                RoyalDialogButton("معاينة الصوت", onClick = {
                    if (soundsEnabled) RoyalUiSounds.play(RoyalUiSound.NAV_SELECT)
                })
            }
        ) {
            RoyalDialogCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("أصوات التطبيق", color = OptionsGold, fontWeight = FontWeight.Bold)
                        Text("إيقاف هذا المفتاح يكتم أصوات الأزرار والتنقل والتنبيهات داخل ROYAL TV", color = OptionsText, fontSize = 11.sp)
                    }
                    Switch(checked = soundsEnabled, onCheckedChange = {
                        soundsEnabled = it
                        RoyalUiSounds.setEnabled(context, it)
                    })
                }
                Text("مستوى الصوت: ${(soundsVolume * 100).toInt()}%", color = OptionsGold, fontWeight = FontWeight.Bold)
                Slider(
                    value = soundsVolume,
                    onValueChange = { value ->
                        soundsVolume = value.coerceIn(0f, 1f)
                        RoyalUiSounds.setVolume(context, soundsVolume)
                    },
                    valueRange = 0f..1f,
                    enabled = soundsEnabled
                )
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("هادئ", color = OptionsText, fontSize = 11.sp)
                    Text("مرتفع", color = OptionsText, fontSize = 11.sp)
                }
            }
            Text("يمكنك اختيار 0% لكتم الصوت تماماً، أو إيقاف المفتاح لإلغاء جميع مؤثرات التطبيق.", color = OptionsText.copy(alpha = 0.78f), fontSize = 11.sp)
        }
    }
    if (showAppearance) {
        RoyalTVDialogFrame(
            onDismiss = { showAppearance = false },
            title = "مظهر ROYAL TV",
            subtitle = "اختر الشكل المناسب لشاشتك",
            footer = {
                RoyalDialogButton("تم", primary = true, onClick = { showAppearance = false })
            }
        ) {
            RoyalDialogCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        Triple("night", "الوضع الليلي", "ألوان داكنة مريحة للمشاهدة مساءً"),
                        Triple("day", "الوضع النهاري", "ألوان لؤلؤية واضحة في الإضاءة"),
                        Triple("auto", "تلقائي", "نهاري 06:00 – ليلي 18:00")
                    ).forEach { (mode, label, description) ->
                        val selected = RoyalTVAppearanceSettings.mode == mode
                        val previewBackground = when (mode) {
                            "night" -> Color(0xFF080C12)
                            "day" -> Color(0xFFF7F9FB)
                            else -> Color(0xFF66747C)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) OptionsGold.copy(alpha = 0.12f) else OptionsCard)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) OptionsGold else OptionsGold.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { RoyalTVAppearanceSettings.setMode(context, mode) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 58.dp, height = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(previewBackground)
                                    .border(1.dp, OptionsGold.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mode == "auto") {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF080C12)))
                                        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFFF7F9FB)))
                                    }
                                }
                                Text(
                                    text = when (mode) {
                                        "night" -> "ليل"
                                        "day" -> "نهار"
                                        else -> "06–18"
                                    },
                                    color = if (mode == "day") Color(0xFF26343B) else Color(0xFFD4AF37),
                                    fontSize = if (mode == "auto") 10.sp else 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(label, color = if (selected) OptionsGold else OptionsText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(description, color = OptionsText.copy(alpha = 0.72f), fontSize = 11.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) OptionsGold else Color.Transparent)
                                    .border(1.5.dp, OptionsGold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Text("✓", color = OptionsBlack, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                    Text(
                        text = "المحدد الآن: " + when (RoyalTVAppearanceSettings.mode) {
                            "day" -> "الوضع النهاري"
                            "auto" -> "التبديل التلقائي"
                            else -> "الوضع الليلي"
                        },
                        color = OptionsGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
    if (showBroadcastSettings) {
        RoyalTVBroadcastIdentitySettingsDialog(onDismiss = { showBroadcastSettings = false })
    }
    if (showScreenManager) RoyalTVScreenManagerDialog(onDismiss = { showScreenManager = false })
    if (showAutoConnect) RoyalTVAutoConnectDialog(onDismiss = { showAutoConnect = false })
    if (showBackupRestore) {
        RoyalTVDialogFrame(
            onDismiss = { showBackupRestore = false },
            title = "الحفظ والاستعادة",
            subtitle = "نسخ احتياطي لإعدادات ROYAL TV",
            footer = {
                RoyalDialogButton("حفظ نسخة", primary = true, onClick = {
                    showBackupRestore = false
                    backupExportLauncher.launch("royal-tv-settings-backup.json")
                })
                RoyalDialogButton("استعادة نسخة", onClick = {
                    showBackupRestore = false
                    backupImportLauncher.launch(arrayOf("application/json", "text/json", "*/*"))
                })
                RoyalDialogButton("إغلاق", onClick = { showBackupRestore = false })
            }
        ) {
            RoyalDialogCard {
                Text(
                    "احفظ إعدادات الهوية والشعار ونصوص الشريط وخيارات الاتصال في ملف JSON، ثم استعدها على هذا الجهاز أو جهاز آخر.",
                    color = OptionsText
                )
            }
        }
    }
}

}

@Composable
private fun RoyalTVBroadcastIdentitySettingsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val identityEnabled by RoyalTVBroadcastSettings.identityEnabled.collectAsState()
    val logoEnabled by RoyalTVBroadcastSettings.logoEnabled.collectAsState()
    val clockEnabled by RoyalTVBroadcastSettings.clockEnabled.collectAsState()
    val dateEnabled by RoyalTVBroadcastSettings.dateEnabled.collectAsState()
    val liveEnabled by RoyalTVBroadcastSettings.liveEnabled.collectAsState()
    val tickerEnabled by RoyalTVBroadcastSettings.tickerEnabled.collectAsState()
    val liveText by RoyalTVBroadcastSettings.liveText.collectAsState()
    val tickerText by RoyalTVTickerManager.text.collectAsState()
    val regionLabel by RoyalTVBroadcastSettings.regionLabel.collectAsState()
    val logoUri by RoyalTVBroadcastSettings.logoUri.collectAsState()
    val logoSize by RoyalTVBroadcastSettings.logoSizePercent.collectAsState()
    val tickerSize by RoyalTVBroadcastSettings.tickerSizePercent.collectAsState()
    val tickerSpeed by RoyalTVBroadcastSettings.tickerSpeedPercent.collectAsState()
    val tickerMotionMode by RoyalTVBroadcastSettings.tickerMotionMode.collectAsState()
    val logoMotionMode by RoyalTVBroadcastSettings.logoMotionMode.collectAsState()
    val barStyle by RoyalTVBroadcastSettings.barStyle.collectAsState()

    var tickerDraft by remember(tickerText) { mutableStateOf(tickerText) }
    var regionDraft by remember(regionLabel) { mutableStateOf(regionLabel) }
    var liveDraft by remember(liveText) { mutableStateOf(liveText) }
    val timeZoneId by RoyalTVBroadcastSettings.timeZoneId.collectAsState()
    var timeZoneDraft by remember(timeZoneId) { mutableStateOf(timeZoneId) }
    var timeZoneError by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            RoyalTVBroadcastSettings.setLogoUri(context, uri.toString())
            RoyalTVBroadcastSettings.setLogoEnabled(context, true)
        }
    }

    fun saveIdentityChanges() {
        if (!RoyalTVBroadcastSettings.setTimeZoneId(context, timeZoneDraft)) {
            timeZoneError = true
            return
        }
        timeZoneError = false
        RoyalTVBroadcastSettings.setRegionLabel(context, regionDraft)
        RoyalTVBroadcastSettings.setLiveText(context, liveDraft)
        RoyalTVTickerManager.setText(context, tickerDraft)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = { },
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = OptionsBlack,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "إعدادات الهوية العائمة",
                    color = OptionsGold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, Color(0x99D4AF37), RoundedCornerShape(20.dp))
                        .clickable { saveIdentityChanges() }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("حفظ", color = OptionsGold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // معاينة مباشرة للشريط المختار، تتحدث فور تغيير أي إعداد.
                Text("معاينة", color = OptionsGold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0B0F14))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (barStyle == "gold") {
                        RoyalTVGoldBar(modifier = Modifier.fillMaxWidth())
                    } else {
                        RoyalTVBroadcastIdentity(modifier = Modifier.fillMaxWidth().height(56.dp))
                    }
                }
                @Composable
                fun settingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = OptionsGold, modifier = Modifier.weight(1f))
                        Switch(checked = checked, onCheckedChange = onChange)
                    }
                }

                settingToggle("تشغيل الهوية العائمة", identityEnabled) {
                    RoyalTVBroadcastSettings.setIdentityEnabled(context, it)
                }
                settingToggle("إظهار الشعار", logoEnabled) {
                    RoyalTVBroadcastSettings.setLogoEnabled(context, it)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { logoPicker.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = OptionsGold
                        )
                    ) { Text(if (logoUri == null) "اختيار شعار" else "تغيير الشعار") }
                    if (logoUri != null) {
                        TextButton(
                            onClick = { RoyalTVBroadcastSettings.setLogoUri(context, null) }
                        ) { Text("إزالة الشعار", color = OptionsText) }
                    }
                }

                Text("حجم الشعار: $logoSize%", color = OptionsText)
                androidx.compose.material3.Slider(
                    value = logoSize.toFloat(),
                    onValueChange = {
                        RoyalTVBroadcastSettings.setLogoSizePercent(context, it.toInt())
                    },
                    valueRange = 60f..160f
                )

                settingToggle("إظهار الساعة", clockEnabled) {
                    RoyalTVBroadcastSettings.setClockEnabled(context, it)
                }
                settingToggle("إظهار التاريخ", dateEnabled) {
                    RoyalTVBroadcastSettings.setDateEnabled(context, it)
                }
                OutlinedTextField(
                    value = regionDraft,
                    onValueChange = { regionDraft = it.take(32) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OptionsFieldGreen,
                        unfocusedContainerColor = OptionsFieldGreen,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = OptionsFieldBorder,
                        unfocusedBorderColor = OptionsFieldBorder
                    ),
                    label = { Text("المدينة / النص أسفل الساعة", color = Color.White) },
                    supportingText = {
                        Text(
                            "اتركه كما هو أو امسحه ليُعرض اسم دولة الجهاز تلقائيًا",
                            color = OptionsText.copy(alpha = 0.8f),
                            fontSize = 11.sp
                        )
                    }
                )
                OutlinedTextField(
                    value = timeZoneDraft,
                    onValueChange = { timeZoneDraft = it.take(64); timeZoneError = false },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = timeZoneError,
                    textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OptionsFieldGreen,
                        unfocusedContainerColor = OptionsFieldGreen,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = OptionsFieldBorder,
                        unfocusedBorderColor = OptionsFieldBorder
                    ),
                    label = { Text("المنطقة الزمنية (مثل Asia/Riyadh)", color = Color.White) },
                    supportingText = {
                        Text(
                            if (timeZoneError) "اسم المنطقة غير معروف. مثال: Asia/Riyadh أو Europe/Istanbul"
                            else "اتركه فارغًا لاستخدام توقيت الجهاز تلقائيًا",
                            color = if (timeZoneError) Color(0xFFFF8A80) else OptionsText.copy(alpha = 0.8f),
                            fontSize = 11.sp
                        )
                    }
                )

                settingToggle("إظهار مؤشر مباشر", liveEnabled) {
                    RoyalTVBroadcastSettings.setLiveEnabled(context, it)
                }
                OutlinedTextField(
                    value = liveDraft,
                    onValueChange = { liveDraft = it.take(32) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OptionsFieldGreen,
                        unfocusedContainerColor = OptionsFieldGreen,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = OptionsFieldBorder,
                        unfocusedBorderColor = OptionsFieldBorder
                    ),
                    label = { Text("نص مؤشر البث", color = Color.White) }
                )

                settingToggle("إظهار الشريط الإخباري", tickerEnabled) {
                    RoyalTVBroadcastSettings.setTickerEnabled(context, it)
                }
                OutlinedTextField(
                    value = tickerDraft,
                    onValueChange = { tickerDraft = it.take(240) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    textStyle = TextStyle(color = Color.White, fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OptionsFieldGreen,
                        unfocusedContainerColor = OptionsFieldGreen,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = OptionsFieldBorder,
                        unfocusedBorderColor = OptionsFieldBorder
                    ),
                    label = { Text("نص الشريط الإخباري", color = Color.White) }
                )
                Text(
                    "اكتب كل خبر في سطر مستقل. في الوضع الأفقي تمر الأخبار بالتتابع المستمر، وفي الوضع العمودي تنتقل الرسائل واحدة تلو الأخرى.",
                    color = OptionsText.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
                Text("طريقة حركة الشريط", color = OptionsGold)
                DialogSegmentedPill(
                    options = listOf("horizontal" to "أفقي متحرك", "vertical" to "عمودي"),
                    selected = tickerMotionMode,
                    onSelect = { RoyalTVBroadcastSettings.setTickerMotionMode(context, it) }
                )
                Text(
                    if (tickerMotionMode == "horizontal")
                        "تتحرك الرسالة أفقيًا باستمرار من اليمين إلى اليسار."
                    else
                        "تدخل كل رسالة من أسفل الشريط وتخرج من أعلاه.",
                    color = OptionsText.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
                Text("شكل الشريط السفلي", color = OptionsGold)
                DialogBarStyleCard(
                    style = barStyle,
                    onToggle = {
                        RoyalTVBroadcastSettings.setBarStyle(context, if (barStyle == "gold") "identity" else "gold")
                    }
                )
                Text(
                    "يبدّل الشريط السفلي في الواجهة الرئيسية بين الشكلين. خدمة الهوية العائمة لا تتأثر.",
                    color = OptionsText.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
                Text("حركة الشعار", color = OptionsGold)
                DialogLogoMotionGrid(
                    selected = logoMotionMode,
                    onSelect = { RoyalTVBroadcastSettings.setLogoMotionMode(context, it) }
                )
                DialogSliderRow(
                    label = "سرعة الشريط",
                    value = tickerSpeed,
                    range = 50f..200f,
                    onChange = { RoyalTVBroadcastSettings.setTickerSpeedPercent(context, it) }
                )
                DialogSliderRow(
                    label = "حجم الشريط",
                    value = tickerSize,
                    range = 60f..160f,
                    onChange = { RoyalTVBroadcastSettings.setTickerSizePercent(context, it) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { saveIdentityChanges() },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DialogGoldSolid,
                    contentColor = Color(0xFF1A1206)
                )
            ) { Text("حفظ التغييرات", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0x66D4AF37)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = OptionsText)
            ) { Text("إغلاق") }
        }
    )
}

private val DialogGoldSolid = Color(0xFFE7C36B)
private val DialogCardBg = Color(0xFF161C26)
private val DialogCardBorder = Color(0x33D4AF37)

@Composable
private fun DialogSegmentedPill(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(DialogCardBg)
            .border(1.dp, DialogCardBorder, RoundedCornerShape(24.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) DialogGoldSolid else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (isSelected) Color(0xFF1A1206) else OptionsText,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun DialogBarStyleCard(style: String, onToggle: () -> Unit) {
    val isGold = style == "gold"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DialogCardBg)
            .border(1.dp, DialogCardBorder, RoundedCornerShape(16.dp))
            .clickable { onToggle() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0B0F14))
                .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isGold) {
                Box(modifier = Modifier.fillMaxWidth().height(10.dp).background(DialogGoldSolid))
            } else {
                Box(modifier = Modifier.size(14.dp).clip(RoundedCornerShape(7.dp)).background(DialogGoldSolid))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (isGold) "الشريط الذهبي" else "الهوية العائمة",
                color = OptionsText,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (isGold) "ساعة وتاريخ وإقليم وشريط أخبار ومؤشر مباشر"
                else "الشريط الافتراضي بالشعار والساعة وشريط الأخبار",
                color = OptionsText.copy(alpha = 0.8f),
                fontSize = 11.sp
            )
        }
        Text("⌄", color = OptionsGold, fontSize = 18.sp)
    }
}

@Composable
private fun DialogLogoMotionGrid(selected: String, onSelect: (String) -> Unit) {
    val items = listOf(
        Triple("none", "بدون حركة", Icons.Filled.Pause),
        Triple("shine", "لمعة تمر", Icons.Filled.Star),
        Triple("glow", "توهج ذهبي", Icons.Filled.WbSunny),
        Triple("flip", "قلب ثلاثي الأبعاد", Icons.Filled.Refresh),
        Triple("reveal", "ظهور وتلاشٍ", Icons.Filled.Visibility)
    )
    items.chunked(2).forEach { pair ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            pair.forEach { (mode, label, icon) ->
                val isSelected = mode == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) Color(0xFF2A2412) else DialogCardBg)
                        .border(
                            1.dp,
                            if (isSelected) DialogGoldSolid else DialogCardBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(mode) }
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = OptionsGold)
                    Text(
                        label,
                        color = if (isSelected) OptionsGold else OptionsText,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
            if (pair.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DialogSliderRow(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = OptionsText)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(DialogCardBg)
                .border(1.dp, DialogCardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            Text("$value%", color = OptionsGold, fontSize = 12.sp)
        }
    }
    androidx.compose.material3.Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.toInt()) },
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = DialogGoldSolid,
            activeTrackColor = DialogGoldSolid,
            inactiveTrackColor = Color(0xFF2A3140)
        )
    )
}

private fun Modifier.heightOneDp(): Modifier {
return this.size(
width = 1.dp,
height = 1.dp
)
}


private fun openRoyalSystemSettings(context: android.content.Context, action: String, data: Uri? = null) {
    val intent = Intent(action).apply { if (data != null) this.data = data }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "لا تتوفر صفحة الإعدادات المطلوبة على هذا الجهاز", Toast.LENGTH_LONG).show() }
}

@Composable
private fun RoyalTVAutoConnectDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("royal_tv_options", android.content.Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(RoyalTVConnectionSettings.isAutoReconnectEnabled(context)) }
    val lastDevice = prefs.getString("last_wifi_direct_device", null)
    RoyalTVDialogFrame(
        onDismiss = onDismiss,
        title = "الاتصال التلقائي",
        subtitle = "إعادة المحاولة عند فتح إدارة الشاشات",
        footer = {
            RoyalDialogButton("تم", primary = true, onClick = onDismiss)
        }
    ) {
        RoyalDialogCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("إعادة الاتصال بالجهاز المحفوظ عند البحث", color = OptionsText, modifier = Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    RoyalTVConnectionSettings.setAutoReconnectEnabled(context, it)
                })
            }
            Text(if (lastDevice.isNullOrBlank()) "لم يتم حفظ شاشة بعد. افتح إدارة الشاشات واتصل بجهاز أولًا." else "الجهاز المحفوظ: $lastDevice", color = OptionsText.copy(alpha = 0.8f))
        }
        Text("تتم إعادة المحاولة عند فتح إدارة الشاشات وبدء البحث. لا يستطيع Android ضمان الاتصال في الخلفية إذا أوقف النظام التطبيق أو Wi-Fi Direct.", color = OptionsText.copy(alpha = 0.7f), fontSize = 11.sp)
    }
}

@Composable
private fun RoyalTVScreenManagerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { RoyalTVWiFiDirectManager(context) }
    var devices by remember { mutableStateOf(emptyList<android.net.wifi.p2p.WifiP2pDevice>()) }
    var status by remember { mutableStateOf("اضغط بحث لاكتشاف الشاشات والأجهزة الداعمة لـ Wi-Fi Direct.") }
    var connectedAddress by remember { mutableStateOf<String?>(null) }
    var autoConnectAttempted by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("royal_tv_options", android.content.Context.MODE_PRIVATE) }
    val listener = remember(manager) {
        object : RoyalTVWiFiDirectManager.Listener {
            override fun onPeersAvailable(devicesFound: List<android.net.wifi.p2p.WifiP2pDevice>) {
                devices = devicesFound
                status = if (devicesFound.isEmpty()) "لم يتم العثور على أجهزة. تأكد أن الجهاز الآخر يدعم Wi-Fi Direct وأنه قابل للاكتشاف." else "تم العثور على ${devicesFound.size} جهاز."
                val saved = prefs.getString("last_wifi_direct_device", null)
                if (!autoConnectAttempted && RoyalTVConnectionSettings.isAutoReconnectEnabled(context) && !saved.isNullOrBlank()) {
                    devicesFound.firstOrNull { it.deviceAddress == saved }?.let {
                        autoConnectAttempted = true
                        status = "محاولة إعادة الاتصال بـ ${it.deviceName}..."
                        manager.connect(it)
                    }
                }
            }
            override fun onConnectionInfoAvailable(info: android.net.wifi.p2p.WifiP2pInfo) {
                val groupOwnerHost = info.groupOwnerAddress?.hostAddress
                connectedAddress = if (info.groupFormed) groupOwnerHost ?: "متصل" else null
                if (info.groupFormed && !info.isGroupOwner && !groupOwnerHost.isNullOrBlank()) {
                    prefs.edit().putString("last_receiver_host", groupOwnerHost).apply()
                    status = "اتصل هذا الجهاز بشاشة الاستقبال. عنوانها محفوظ لبدء بث الشاشة."
                } else if (info.groupFormed && info.isGroupOwner) {
                    status = "هذا الجهاز هو مالك المجموعة. اجعل شاشة ROYAL TV هي جهاز الاستقبال وابدأ الاتصال منها."
                } else {
                    status = "لا يوجد اتصال نشط."
                }
            }
            override fun onOperationResult(operation: String, success: Boolean, reason: String) {
                if (!success) status = "تعذر تنفيذ العملية ($operation): $reason"
                else if (operation == "connect") status = "قبل Android طلب الاتصال. انتظر تأكيد الجهاز الآخر."
                else if (operation == "discoverPeers") status = "بدأ البحث عن الأجهزة القريبة..."
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            manager.initialize(listener)
            manager.discoverPeers()
        } else status = "لم تمنح صلاحية الأجهزة القريبة؛ لا يمكن البحث."
    }
    DisposableEffect(manager) {
        manager.initialize(listener)
        onDispose { manager.release() }
    }
    fun scan() {
        autoConnectAttempted = false
        if (manager.hasRequiredPermissions()) {
            if (!manager.initialize(listener)) status = "تعذر تهيئة Wi-Fi Direct على هذا الجهاز."
            else if (!manager.discoverPeers()) status = "تعذر بدء البحث. تحقق من تشغيل Wi-Fi وصلاحيات الأجهزة القريبة."
        } else {
            val permissions = if (Build.VERSION.SDK_INT >= 33) arrayOf(android.Manifest.permission.NEARBY_WIFI_DEVICES) else arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
            permissionLauncher.launch(permissions)
        }
    }
    LaunchedEffect(Unit) {
        if (RoyalTVConnectionSettings.isAutoReconnectEnabled(context)) {
            scan()
        }
    }
    RoyalTVDialogFrame(
        onDismiss = onDismiss,
        title = "إدارة الشاشات القريبة",
        subtitle = "اكتشاف أجهزة Wi-Fi Direct المحيطة",
        footer = {
            RoyalDialogButton("بحث عن أجهزة", primary = true, onClick = { scan() })
            RoyalDialogButton("حالة الاتصال", onClick = { manager.requestConnectionInfo() })
            RoyalDialogButton("إغلاق", onClick = onDismiss)
        }
    ) {
        RoyalDialogCard {
            Text(status, color = OptionsText)
        }
        devices.forEach { device ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OptionsCard)
                    .border(1.dp, OptionsGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable {
                        prefs.edit().putString("last_wifi_direct_device", device.deviceAddress).apply()
                        status = "إرسال طلب الاتصال إلى ${device.deviceName}..."
                        manager.connect(device)
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(device.deviceName.ifBlank { "جهاز بدون اسم" }, color = OptionsGold, fontWeight = FontWeight.Bold)
                    Text(device.deviceAddress, color = OptionsText.copy(alpha = 0.7f), fontSize = 10.sp)
                }
                Text("اتصال", color = OptionsGold, fontWeight = FontWeight.Bold)
            }
        }
        Text("هذا القسم يكتشف أجهزة Wi-Fi Direct ويطلب الاتصال بها. الاتصال وحده لا ينقل صورة الشاشة أو الفيديو؛ يلزم مستقبل ROYAL TV وبروتوكول استقبال متوافق.", color = OptionsText.copy(alpha = 0.72f), fontSize = 11.sp)
    }
}
