package com.almalaki.royaltv

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.Text
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.animation.core.tween
import androidx.compose.runtime.key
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
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.graphics.painter.BitmapPainter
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
private const val TICKER_LOGO_ID = "tickerLogo"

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
    val tickerSpeed by RoyalTVBroadcastSettings.tickerSpeedPercent.collectAsState()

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

    // كل رمز & في الشريط يتحول إلى الشعار المعتمد للهوية العائمة (المخصص إن وُجد، وإلا الافتراضي).
    val tickerAnnotated = remember(tickerText) {
        buildAnnotatedString {
            val parts = tickerText.split('&')
            parts.forEachIndexed { index, part ->
                append(part)
                if (index < parts.lastIndex) {
                    append("   ")
                    appendInlineContent(TICKER_LOGO_ID, "[logo]")
                    append("   ")
                }
            }
        }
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

    val tickerInlineContent = remember(customLogo) {
        mapOf(
            TICKER_LOGO_ID to InlineTextContent(
                Placeholder(16.sp, 16.sp, PlaceholderVerticalAlign.TextCenter)
            ) {
                if (customLogo != null) {
                    Image(painter = BitmapPainter(customLogo), contentDescription = null)
                } else {
                    Image(painter = painterResource(id = R.drawable.royal_tv_logo), contentDescription = null)
                }
            }
        )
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
                        RoyalLogoMotionBox(mode = logoMotionMode, logoSize = 34.dp) {
                            if (customLogo != null) {
                                Image(
                                    bitmap = customLogo,
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_royal_crown_gold),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                }
                if (tickerEnabled) {
                    Text(
                        text = tickerAnnotated,
                        inlineContent = tickerInlineContent,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                velocity = (30 * tickerSpeed / 100f).dp
                            ),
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
 * حاوية حركة الشعار بأسلوب قنوات البث: لمعة تمر، توهّج ذهبي، قلب ثلاثي الأبعاد، وظهور ثم تلاشٍ.
 * استدعِها داخل key(mode) حتى تبقى الحركات متوافقة مع Compose عند تغيير النمط.
 */
@Composable
private fun RoyalLogoMotionBox(
    mode: String,
    logoSize: Dp,
    content: @Composable () -> Unit
) {
    when (mode) {
        "shine" -> {
            val t = rememberInfiniteTransition(label = "logoShine")
            val p by t.animateFloat(
                initialValue = -0.3f,
                targetValue = 1.3f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2400
                        -0.3f at 0
                        1.3f at 1440
                        1.3f at 2400
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "shineP"
            )
            // اللمعة تُرسم بوضع SrcAtop فتظهر فقط فوق بكسلات الشعار الظاهرة، فتبدو جزءًا منه لا طبقة فوقه.
            Box(
                modifier = Modifier
                    .size(logoSize)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val w = size.width
                        val band = w * 0.35f
                        val center = p * w
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color(0xD9FFFFFF), Color.Transparent),
                                start = Offset(center - band, 0f),
                                end = Offset(center + band, size.height)
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    },
                contentAlignment = Alignment.Center
            ) { content() }
        }
        "glow" -> {
            val t = rememberInfiniteTransition(label = "logoGlow")
            val a by t.animateFloat(
                initialValue = 0.15f,
                targetValue = 0.7f,
                animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
                label = "glowAlpha"
            )
            // توهج ذهبي يُمزج مع شكل الشعار نفسه، فيضيء الشعار من داخله دون هالة منفصلة.
            Box(
                modifier = Modifier
                    .size(logoSize)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(color = BarGoldSoft.copy(alpha = a), blendMode = BlendMode.SrcAtop)
                    },
                contentAlignment = Alignment.Center
            ) { content() }
        }
        "flip" -> {
            val t = rememberInfiniteTransition(label = "logoFlip")
            val angle by t.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2600
                        0f at 0
                        0f at 1560
                        180f at 2210
                        360f at 2600
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "flipAngle"
            )
            Box(
                modifier = Modifier
                    .size(logoSize)
                    .graphicsLayer {
                        rotationY = angle
                        cameraDistance = 16f * density
                    },
                contentAlignment = Alignment.Center
            ) { content() }
        }
        "reveal" -> {
            val t = rememberInfiniteTransition(label = "logoReveal")
            val scale by t.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2600
                        0f at 0
                        1.08f at 650
                        1f at 860
                        1f at 2210
                        0f at 2470
                        0f at 2600
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "revealScale"
            )
            Box(
                modifier = Modifier
                    .size(logoSize)
                    .graphicsLayer { scaleX = scale; scaleY = scale },
                contentAlignment = Alignment.Center
            ) { content() }
        }
        else -> Box(modifier = Modifier.size(logoSize), contentAlignment = Alignment.Center) { content() }
    }
}
