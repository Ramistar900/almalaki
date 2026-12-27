package com.almalaki.royaltv

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HomeGold = Color(0xFFD4AF37)
private val HomeGoldSoft = Color(0xFFF2D675)
private val HomeCard = Color(0xFF181B22)
private val HomePearl = Color(0xFFF4EBD0)
private const val HOME_TICKER_LOGO_ID = "homeTickerLogo"

/** الهوية العائمة في أعلى الواجهة: الشعار والساعة والتاريخ والإقليم، العنوان الذهبي، شريط الأخبار، وملء الشاشة. */
@Composable
fun RoyalTVHomeHeader(
    currentTime: String,
    currentDate: String,
    sidePadding: Dp,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clockEnabled by RoyalTVBroadcastSettings.clockEnabled.collectAsState()
    val dateEnabled by RoyalTVBroadcastSettings.dateEnabled.collectAsState()
    val logoEnabled by RoyalTVBroadcastSettings.logoEnabled.collectAsState()
    val regionLabel by RoyalTVBroadcastSettings.regionLabel.collectAsState()
    val identityEnabled by RoyalTVBroadcastSettings.identityEnabled.collectAsState()
    val sportsMode by RoyalTVBroadcastSettings.sportsMode.collectAsState()
    val logoUri by RoyalTVBroadcastSettings.logoUri.collectAsState()

    val identityVisible = identityEnabled && !sportsMode
    val customLogo = remember(logoUri) {
        logoUri?.takeIf { it.isNotBlank() }?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.asImageBitmap()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(HomeCard)
            .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.CenterStart
    ) {
        // RTL: العنصر الأول يظهر في أقصى اليمين.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = sidePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (identityVisible && logoEnabled) {
                if (customLogo != null) {
                    Image(
                        bitmap = customLogo,
                        contentDescription = null,
                        modifier = Modifier.size(46.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.royal_tv_logo),
                        contentDescription = null,
                        modifier = Modifier.size(46.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            if (identityVisible && (clockEnabled || dateEnabled)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, HomeGold, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (clockEnabled) {
                        Text(currentTime, color = HomeGoldSoft, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                    if (dateEnabled) {
                        Text(currentDate, color = HomePearl, fontSize = 12.sp, maxLines = 1)
                    }
                    if (regionLabel.isNotBlank()) {
                        Text(regionLabel, color = HomePearl.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                "ROYAL TV",
                color = HomeGoldSoft,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            // شريط الأخبار يأخذ المساحة المتبقية، ويعمل كما في الهوية العائمة.
            RoyalTVTickerLine(modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, HomeGold, RoundedCornerShape(10.dp))
                    .clickable { onFullscreen() },
                contentAlignment = Alignment.Center
            ) {
                RoyalTVIcon(name = "fullscreen", tint = HomeGoldSoft, modifier = Modifier.size(22.dp), contentDescription = "ملء الشاشة")
            }
        }
    }
}

/** شريط الأخبار داخل المربع الكبير، يعرض الرسائل مع الشعار المعتمد بدل كل رمز &. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoyalTVTickerLine(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tickerEnabled by RoyalTVBroadcastSettings.tickerEnabled.collectAsState()
    val tickerText by RoyalTVTickerManager.text.collectAsState()
    val tickerSpeed by RoyalTVBroadcastSettings.tickerSpeedPercent.collectAsState()
    val logoUri by RoyalTVBroadcastSettings.logoUri.collectAsState()
    if (!tickerEnabled) return

    val customLogo = remember(logoUri) {
        logoUri?.takeIf { it.isNotBlank() }?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.asImageBitmap()
        }
    }
    val annotated: AnnotatedString = remember(tickerText) {
        buildAnnotatedString {
            val parts = tickerText.split('&')
            parts.forEachIndexed { index, part ->
                append(part)
                if (index < parts.lastIndex) {
                    append("   ")
                    appendInlineContent(HOME_TICKER_LOGO_ID, "[logo]")
                    append("   ")
                }
            }
        }
    }
    val inline = remember(customLogo) {
        mapOf(
            HOME_TICKER_LOGO_ID to InlineTextContent(
                Placeholder(16.sp, 16.sp, PlaceholderVerticalAlign.TextCenter)
            ) {
                if (customLogo != null) {
                    Image(painter = BitmapPainter(customLogo), contentDescription = null)
                } else {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.royal_tv_logo),
                        contentDescription = null
                    )
                }
            }
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xB30A0D12))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = annotated,
            inlineContent = inline,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = (30 * tickerSpeed / 100f).dp
                ),
            color = HomePearl,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

/** شارة «مباشر» داخل المربع الكبير، تعتمد على إعدادات النص والتفعيل. */
@Composable
fun RoyalTVLivePill(modifier: Modifier = Modifier) {
    val liveEnabled by RoyalTVBroadcastSettings.liveEnabled.collectAsState()
    val liveText by RoyalTVBroadcastSettings.liveText.collectAsState()
    if (!liveEnabled) return
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCCB3261E))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color.White))
        Text(liveText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** عنصر مصدر دائري في الشريط السفلي؛ يكبر عند كل اختيار ثم يصغر ويكبر من جديد. */
@Composable
private fun RoyalTVSourceIcon(
    label: String,
    iconRes: Int?,
    iconName: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ringSize: Dp = 70.dp
) {
    var tick by remember { mutableStateOf(0) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            pulse.animateTo(1.28f, tween(170))
            pulse.animateTo(0.9f, tween(150))
            pulse.animateTo(1.12f, tween(150))
            pulse.animateTo(1f, tween(140))
        }
    }
    Column(
        modifier = modifier.clickable {
            tick++
            onClick()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(ringSize)
                .graphicsLayer {
                    val base = if (selected) 1.08f else 1f
                    scaleX = base * pulse.value
                    scaleY = base * pulse.value
                }
                .clip(CircleShape)
                .background(if (selected) HomeGold.copy(alpha = 0.22f) else HomeCard)
                .border(if (selected) 2.dp else 1.5.dp, if (selected) HomeGoldSoft else HomeGold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (iconRes != null) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = iconRes),
                    contentDescription = label,
                    modifier = Modifier.size(42.dp)
                )
            } else if (iconName != null) {
                RoyalTVIcon(name = iconName, tint = HomeGoldSoft, modifier = Modifier.size(36.dp), contentDescription = label)
            }
        }
        Text(label, color = if (selected) HomeGoldSoft else HomePearl, fontSize = 12.sp, maxLines = 1)
    }
}

/** شريط المصادر السفلي: كل أيقونة تفتح محتواها في المربع الكبير. */
@Composable
fun RoyalTVSourcesBar(
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    ringSize: Dp = 70.dp
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoyalTVSourceIcon("بث الملكي", R.drawable.ic_royal_cast, null, selected == "بث الملكي", { onSelect("بث الملكي") }, Modifier.weight(1f), ringSize)
        RoyalTVSourceIcon("الفيديو", R.drawable.ic_royal_video, null, selected == "الفيديو", { onSelect("الفيديو") }, Modifier.weight(1f), ringSize)
        RoyalTVSourceIcon("موسيقى", R.drawable.ic_royal_music, null, selected == "موسيقى", { onSelect("موسيقى") }, Modifier.weight(1f), ringSize)
        RoyalTVSourceIcon("يوتيوب", R.drawable.ic_royal_youtube, null, selected == "يوتيوب", { onSelect("يوتيوب") }, Modifier.weight(1f), ringSize)
        RoyalTVSourceIcon("التطبيقات", R.drawable.ic_royal_apps, null, selected == "التطبيقات", { onSelect("التطبيقات") }, Modifier.weight(1f), ringSize)
        RoyalTVSourceIcon("المتجر", null, "appearance", selected == "المتجر", { onSelect("المتجر") }, Modifier.weight(1f), ringSize)
    }
}

/** قائمة المتجر داخل المربع الكبير. */
@Composable
fun RoyalTVBigMenuPanel(
    onStoreData: () -> Unit,
    onPeerSetup: () -> Unit,
    onOrders: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("قائمة المتجر", color = HomeGoldSoft, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(modifier = Modifier.height(16.dp))
        listOf(
            "بيانات المتجر" to onStoreData,
            "ربط الشاشات" to onPeerSetup,
            "الطلبات" to onOrders
        ).forEach { (label, action) ->
            Button(
                onClick = action,
                modifier = Modifier.fillMaxWidth(0.6f).padding(vertical = 5.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HomeGold, contentColor = Color(0xFF1A1206))
            ) { Text(label, fontWeight = FontWeight.Bold) }
        }
    }
}

/** زر الرجوع إلى البث من أي قسم معروض في المربع الكبير. */
@Composable
fun RoyalTVBackToBroadcastPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC0A0D12))
            .border(1.dp, HomeGold, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text("رجوع إلى البث", color = HomeGoldSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** الشاشة الرئيسية عندما لا يكون مصدر بث مختاراً: الصورة المعتمدة كاملة (تتضمن الشعار واسم المالك). */
@Composable
fun RoyalTVHomeIdleBox(modifier: Modifier = Modifier) {
    Image(
        painter = androidx.compose.ui.res.painterResource(id = R.drawable.royal_tv_home_bg),
        contentDescription = "ROYAL TV",
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}

/** شارة «جودة فاخرة» بجانب شارة البث المباشر. */
@Composable
fun RoyalTVQualityPill(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC2A2412))
            .border(1.dp, Color(0x99D4AF37), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text("جودة فاخرة", color = HomeGoldSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** عنوان «البث المباشر» مع أيقونة التلفاز في زاوية الفيديو. */
@Composable
fun RoyalTVBroadcastLabel(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x99000000))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RoyalTVIcon(name = "tv", tint = HomeGoldSoft, modifier = Modifier.size(18.dp), contentDescription = "البث المباشر")
        Text("البث المباشر", color = HomeGoldSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
