package com.almalaki.royaltv

import android.content.Intent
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private val OptionsGold = Color(0xFFD4AF37)
private val OptionsBlack = Color(0xFF080C12)
private val OptionsCard = Color(0xFF171B23)
private val OptionsText = Color(0xFFDCE5EE)

private const val HOME_SCREEN_BROADCAST_TITLE =
"بث محتوى الشاشة الرئيسية"

private data class RoyalOption(
val icon: String,
val title: String,
val description: String
)

private val royalOptions = listOf(
RoyalOption(
icon = "📶",
title = "البلوتوث",
description = "اكتشاف الأجهزة القريبة وإدارة الاتصال"
),
RoyalOption(
icon = "📡",
title = "Wi-Fi و Wi-Fi Direct",
description = "الاتصال المحلي والمباشر بين الأجهزة"
),
RoyalOption(
icon = "🔐",
title = "أذونات الاتصال",
description = "متابعة أذونات البلوتوث والشبكة"
),
RoyalOption(
icon = "📺",
title = "إدارة الشاشات",
description = "إعداد الأجهزة وأسماء الشاشات"
),
RoyalOption(
icon = "🔄",
title = "الاتصال التلقائي",
description = "إعدادات إعادة الاتصال عند الانقطاع"
),
RoyalOption(
icon = "🎛️",
title = "إعدادات القناة",
description = "تغيير شعار البث والوقت والمنطقة ونص الشريط الإخباري"
),
RoyalOption(
icon = "💾",
title = "الحفظ والاستعادة",
description = "خيارات حفظ إعدادات ROYAL TV"
),
RoyalOption(
    icon = "📺",
    title = HOME_SCREEN_BROADCAST_TITLE,
    description = "مشاركة الشاشة بعد موافقة Android"
),
RoyalOption(
    icon = "📤",
    title = "مشاركة التطبيق",
    description = "شارك رابط تنزيل ROYAL TV الرسمي"
)
)

@Composable
fun RoyalTVOptionsOverlay(
modifier: Modifier = Modifier,
onRequestHomeScreenBroadcast: () -> Unit = {},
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
                        fontSize = 21.sp
                    )

                    Text(
                        text = "خيارات القناة والاتصال",
                        color = OptionsText,
                        fontSize = 12.sp
                    )
                }

                Text(
                    text = "✕",
                    color = OptionsGold,
                    fontSize = 22.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            menuOpen = false
                        }
                        .padding(10.dp)
                )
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
                                width = 1.dp,
                                color = if (isSelected) {
                                    OptionsGold
                                } else {
                                    OptionsGold.copy(alpha = 0.24f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedOption = option

                                if (
    option.title == HOME_SCREEN_BROADCAST_TITLE
) {
    menuOpen = false
    onRequestHomeScreenBroadcast()
} else if (option.title == "إعدادات القناة") {
    menuOpen = false
    showBroadcastSettings = true
} else if (option.title == "مشاركة التطبيق") {
    menuOpen = false

    val downloadUrl =
        "https://github.com/Ramistar900/almalaki/releases/download/royaltv-v1.3/royaltv-release.apk"

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_SUBJECT,
            "تنزيل ROYAL TV"
        )
        putExtra(
            Intent.EXTRA_TEXT,
            "حمّل تطبيق ROYAL TV من الرابط الرسمي:\n$downloadUrl"
        )
    }

    context.startActivity(
        Intent.createChooser(
            shareIntent,
            "مشاركة ROYAL TV"
        )
    )
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = option.icon,
                            fontSize = 23.sp
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = option.title,
                                color = OptionsGold,
                                fontSize = 14.sp
                            )

                            Text(
                                text = option.description,
                                color = OptionsText.copy(alpha = 0.8f),
                                fontSize = 11.sp
                            )
                        }

                        Text(
                            text = "‹",
                            color = OptionsGold,
                            fontSize = 24.sp
                        )
                    }
                }
            }

            Text(
                text = selectedOption?.let { option ->
                    "تم اختيار: ${option.title}\n" +
                        if (
                            option.title ==
                            HOME_SCREEN_BROADCAST_TITLE
                        ) {
                            "تم طلب فتح إذن مشاركة الشاشة."
                        } else {
                            "سيتم ربط الوظيفة الفعلية ضمن مراحل الاتصال."
                        }
                } ?: "اختر قسمًا لعرض خياراته.",
                color = OptionsText,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OptionsCard)
                    .padding(12.dp)
            )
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
        Text(
            text = "⚙",
            color = OptionsGold,
            fontSize = 22.sp,
            modifier = Modifier.graphicsLayer {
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
        Text(
            text = "⏻",
            color = OptionsGold,
            fontSize = 20.sp
        )
        Text(
            text = "خروج",
            color = OptionsGold,
            fontSize = 12.sp
        )
    }

    if (showBroadcastSettings) {
        RoyalTVBroadcastIdentitySettingsDialog(
            onDismiss = { showBroadcastSettings = false }
        )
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
    val tickerMotionMode by RoyalTVBroadcastSettings.tickerMotionMode.collectAsState()

    var tickerDraft by remember(tickerText) { mutableStateOf(tickerText) }
    var regionDraft by remember(regionLabel) { mutableStateOf(regionLabel) }
    var liveDraft by remember(liveText) { mutableStateOf(liveText) }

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
                Button(
                    onClick = { saveIdentityChanges() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OptionsGold,
                        contentColor = OptionsBlack
                    )
                ) {
                    Text("حفظ")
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
                    Button(
                        onClick = { logoPicker.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OptionsGold,
                            contentColor = OptionsBlack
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
                    label = { Text("المدينة / النص أسفل الساعة") }
                )

                settingToggle("إظهار مؤشر مباشر", liveEnabled) {
                    RoyalTVBroadcastSettings.setLiveEnabled(context, it)
                }
                OutlinedTextField(
                    value = liveDraft,
                    onValueChange = { liveDraft = it.take(32) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("نص مؤشر البث") }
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
                    label = { Text("نص الشريط الإخباري") }
                )
                Text(
                    "اكتب كل خبر في سطر مستقل؛ سيظهر كل خبر لمدة 10 ثوانٍ ثم ينتقل إلى الخبر التالي.",
                    color = OptionsText.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
                Text("طريقة حركة الشريط", color = OptionsGold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { RoyalTVBroadcastSettings.setTickerMotionMode(context, "horizontal") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tickerMotionMode == "horizontal") OptionsGold else OptionsCard,
                            contentColor = if (tickerMotionMode == "horizontal") OptionsBlack else OptionsText
                        )
                    ) { Text("أفقي متحرك") }
                    Button(
                        onClick = { RoyalTVBroadcastSettings.setTickerMotionMode(context, "vertical") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tickerMotionMode == "vertical") OptionsGold else OptionsCard,
                            contentColor = if (tickerMotionMode == "vertical") OptionsBlack else OptionsText
                        )
                    ) { Text("عمودي من الأسفل للأعلى") }
                }
                Text(
                    if (tickerMotionMode == "horizontal")
                        "تتحرك الرسالة أفقيًا باستمرار من اليمين إلى اليسار."
                    else
                        "تدخل كل رسالة من أسفل الشريط وتخرج من أعلاه.",
                    color = OptionsText.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
                Text("حجم الشريط: $tickerSize%", color = OptionsText)
                androidx.compose.material3.Slider(
                    value = tickerSize.toFloat(),
                    onValueChange = {
                        RoyalTVBroadcastSettings.setTickerSizePercent(context, it.toInt())
                    },
                    valueRange = 60f..160f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { saveIdentityChanges() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OptionsGold,
                    contentColor = OptionsBlack
                )
            ) { Text("حفظ التغييرات") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = OptionsText)
            }
        }
    )
}

private fun Modifier.heightOneDp(): Modifier {
return this.size(
width = 1.dp,
height = 1.dp
)
}
