package com.almalaki.royaltv

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.Text
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay

private val BarNavy = Color(0xFF0E2140)
private val BarNavyDeep = Color(0xFF081528)
private val BarGold = Color(0xFFD4AF37)
private val BarGoldSoft = Color(0xFFF2D675)
private val BarPearl = Color(0xFFF4EBD0)

/**
 * يحوّل الأرقام الهندية (العربية) إلى أرقام لاتينية 0-9 مع إبقاء باقي النص كما هو.
 */
fun royalLatinDigits(value: String): String = buildString(value.length) {
    value.forEach { c ->
        when (c) {
            in '\u0660'..'\u0669' -> append('0' + (c - '\u0660'))
            in '\u06F0'..'\u06F9' -> append('0' + (c - '\u06F0'))
            else -> append(c)
        }
    }
}

/**
 * الشريط السفلي الذهبي: ساعة وتاريخ وإقليم (يمين/يسار)، شريط الأخبار في الوسط،
 * وعلامة «مباشر» منفصلة. لا يعرض الطقس لأن الجهاز لا يوفّره للتطبيق.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoyalTVGoldBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        RoyalTVTickerManager.initialize(context)
        RoyalTVBroadcastSettings.initialize(context)
    }
    val identityEnabled by RoyalTVBroadcastSettings.identityEnabled.collectAsState()
    val sportsMode by RoyalTVBroadcastSettings.sportsMode.collectAsState()
    val clockEnabled by RoyalTVBroadcastSettings.clockEnabled.collectAsState()
    val dateEnabled by RoyalTVBroadcastSettings.dateEnabled.collectAsState()
    val logoEnabled by RoyalTVBroadcastSettings.logoEnabled.collectAsState()
    val tickerEnabled by RoyalTVBroadcastSettings.tickerEnabled.collectAsState()
    val liveEnabled by RoyalTVBroadcastSettings.liveEnabled.collectAsState()
    val liveText by RoyalTVBroadcastSettings.liveText.collectAsState()
    val region by RoyalTVBroadcastSettings.regionLabel.collectAsState()
    val logoUri by RoyalTVBroadcastSettings.logoUri.collectAsState()
    val tickerText by RoyalTVTickerManager.text.collectAsState()
    val logoMotionMode by RoyalTVBroadcastSettings.logoMotionMode.collectAsState()
    val timeZoneId by RoyalTVBroadcastSettings.timeZoneId.collectAsState()

    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000L)
        }
    }
    val timeText = remember(now, timeZoneId) {
        SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = RoyalTVBroadcastSettings.currentTimeZone()
        }.format(now)
    }
    val dateText = remember(now, timeZoneId) {
        royalLatinDigits(
            SimpleDateFormat("EEEE d/M/yyyy", Locale("ar")).apply {
                timeZone = RoyalTVBroadcastSettings.currentTimeZone()
            }.format(now)
        )
    }

    val customLogo = remember(logoUri) {
        logoUri?.takeIf { it.isNotBlank() }?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                    BitmapFactory.decodeStream(it)
                }
            }.getOrNull()?.asImageBitmap()
        }
    }

    // الترتيب يبقى ثابتًا: الساعة يسارًا و«مباشر» يمينًا مهما كان اتجاه اللغة.
    if (identityEnabled && !sportsMode) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(BarNavyDeep),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            if (clockEnabled || dateEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(BarNavy)
                        .border(1.dp, BarGold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (clockEnabled) {
                        Text(
                            text = timeText,
                            color = BarGoldSoft,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                    if (dateEnabled) {
                        Text(
                            text = dateText,
                            color = BarPearl,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                    if (region.isNotBlank()) {
                        Text(
                            text = region,
                            color = BarPearl.copy(alpha = 0.85f),
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(BarNavy)
                    .border(1.dp, BarGold.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (logoEnabled) {
                    // key يعيد بناء الحركة عند تغيير نمطها، فتبقى استدعاءات الحركة متوافقة مع Compose.
                    key(logoMotionMode) {
                        if (customLogo != null) {
                            Image(
                                bitmap = customLogo,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(34.dp)
                                    .royalLogoMotion(logoMotionMode),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_royal_crown_gold),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(30.dp)
                                    .royalLogoMotion(logoMotionMode)
                            )
                        }
                    }
                }
                if (tickerEnabled) {
                    Text(
                        text = tickerText.replace("&", "   ◆   "),
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(iterations = Int.MAX_VALUE),
                        color = BarPearl,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                } else {
                    Box(modifier = Modifier.weight(1f))
                }
            }

            if (liveEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(BarGold)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = liveText,
                        color = BarNavyDeep,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * يطبّق نمط حركة الشعار نفسه المستخدم في الهوية العائمة.
 * استدعِ هذه الدالة داخل key(mode) حتى تبقى الحركات متوافقة مع Compose عند تغيير النمط.
 */
@Composable
private fun Modifier.royalLogoMotion(mode: String): Modifier = when (mode) {
    "pulse" -> {
        val t = rememberInfiniteTransition(label = "logoPulse")
        val scale by t.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulseScale"
        )
        this.graphicsLayer { scaleX = scale; scaleY = scale }
    }
    "fade" -> {
        val t = rememberInfiniteTransition(label = "logoFade")
        val alpha by t.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
            label = "fadeAlpha"
        )
        this.graphicsLayer { this.alpha = alpha }
    }
    "spin" -> {
        val t = rememberInfiniteTransition(label = "logoSpin")
        val angle by t.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
            label = "spinAngle"
        )
        this.graphicsLayer { rotationZ = angle }
    }
    "float" -> {
        val t = rememberInfiniteTransition(label = "logoFloat")
        val y by t.animateFloat(
            initialValue = 0f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "floatY"
        )
        this.graphicsLayer { translationY = y * density }
    }
    "bounce" -> {
        val t = rememberInfiniteTransition(label = "logoBounce")
        val y by t.animateFloat(
            initialValue = 0f,
            targetValue = -10f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "bounceY"
        )
        this.graphicsLayer { translationY = y * density }
    }
    "swing" -> {
        val t = rememberInfiniteTransition(label = "logoSwing")
        val angle by t.animateFloat(
            initialValue = -8f,
            targetValue = 8f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "swingAngle"
        )
        this.graphicsLayer { rotationZ = angle }
    }
    else -> this
}
