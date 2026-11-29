package com.almalaki.royaltv

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Slider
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
import kotlinx.coroutines.launch

private val OptionsGold = Color(0xFFD4AF37)
private val OptionsBlack = Color(0xFF080C12)
private val OptionsCard = Color(0xFF171B23)
private val OptionsText = Color(0xFFDCE5EE)

private const val HOME_SCREEN_BROADCAST_TITLE =
"بث محتوى الشاشة الرئيسية"

private data class RoyalOption(
val icon: Int,
val title: String,
val description: String
)

private val royalOptions = listOf(
RoyalOption(
icon = R.drawable.ic_royal_option_bluetooth,
title = "البلوتوث",
description = "اكتشاف الأجهزة القريبة وإدارة الاتصال"
),
RoyalOption(
icon = R.drawable.ic_royal_option_wifi,
title = "Wi-Fi و Wi-Fi Direct",
description = "الاتصال المحلي والمباشر بين الأجهزة"
),
RoyalOption(
icon = R.drawable.ic_royal_option_permissions,
title = "أذونات الاتصال",
description = "متابعة أذونات البلوتوث والشبكة"
),
RoyalOption(
icon = R.drawable.ic_royal_option_displays,
title = "إدارة الشاشات",
description = "إعداد الأجهزة وأسماء الشاشات"
),
RoyalOption(
icon = R.drawable.ic_royal_option_reconnect,
title = "الاتصال التلقائي",
description = "إعدادات إعادة الاتصال عند الانقطاع"
),
RoyalOption(
icon = R.drawable.ic_royal_option_channel,
title = "إعدادات القناة",
description = "تغيير شعار البث والوقت والمنطقة ونص الشريط الإخباري"
),
RoyalOption(
icon = R.drawable.ic_royal_option_backup,
title = "الحفظ والاستعادة",
description = "خيارات حفظ إعدادات ROYAL TV"
),
RoyalOption(
    icon = R.drawable.ic_royal_option_screen_broadcast,
    title = HOME_SCREEN_BROADCAST_TITLE,
    description = "مشاركة الشاشة بعد موافقة Android"
),
RoyalOption(
    icon = R.drawable.ic_royal_option_share,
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
                        Image(
                            painter = painterResource(id = option.icon),
                            contentDescription = option.title,
                            modifier = Modifier.size(30.dp)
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
        Image(
            painter = painterResource(id = R.drawable.ic_royal_option_settings),
            contentDescription = "خيارات وإعدادات",
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { rotationZ = rotation }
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
        Image(
            painter = painterResource(id = R.drawable.ic_royal_option_exit),
            contentDescription = "خروج",
            modifier = Modifier.size(24.dp)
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
    val tickerText by RoyalTVTickerManager.text.collectAsState()
    val tickerEnabled by RoyalTVBroadcastSettings.tickerEnabled.collectAsState()
    val logoUri by RoyalTVBroadcastSettings.logoUri.collectAsState()
    val logoSizePercent by RoyalTVBroadcastSettings.logoSizePercent.collectAsState()
    val regionLabel by RoyalTVBroadcastSettings.regionLabel.collectAsState()
    var tickerDraft by remember(tickerText) { mutableStateOf(tickerText) }
    var regionDraft by remember(regionLabel) { mutableStateOf(regionLabel) }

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
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OptionsBlack,
        title = { Text("تخصيص هوية البث", color = OptionsGold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("حجم الشعار", color = OptionsGold, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = logoSizePercent.toFloat(),
                        onValueChange = { RoyalTVBroadcastSettings.setLogoSizePercent(context, it.toInt().coerceIn(0, 100)) },
                        valueRange = 0f..100f,
                        steps = 99,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${logoSizePercent}/100", color = OptionsText, fontSize = 12.sp)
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

                Text("اسم المنطقة أسفل الساعة", color = OptionsGold, fontSize = 13.sp)
                OutlinedTextField(
                    value = regionDraft,
                    onValueChange = { regionDraft = it.take(32) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("مثال: دمشق") }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("الشريط الإخباري", color = OptionsGold, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            RoyalTVBroadcastSettings.setTickerEnabled(context, !tickerEnabled)
                        }
                    ) {
                        Text(if (tickerEnabled) "إيقاف" else "تشغيل", color = OptionsText)
                    }
                }
                OutlinedTextField(
                    value = tickerDraft,
                    onValueChange = { tickerDraft = it.take(240) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("اكتب نص الشريط كما تريد") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    RoyalTVBroadcastSettings.setRegionLabel(context, regionDraft)
                    RoyalTVTickerManager.setText(context, tickerDraft)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OptionsGold,
                    contentColor = OptionsBlack
                )
            ) { Text("حفظ التغييرات") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = OptionsText)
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
