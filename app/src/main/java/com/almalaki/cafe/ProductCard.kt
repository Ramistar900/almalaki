package com.almalaki.cafe

import android.view.SoundEffectConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.royal.adaptive.LocalRoyalAdaptiveProfile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import android.view.KeyEvent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextDecoration

@Composable
fun ProductCard(
    product: Product,
    quantity: Int,
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalRoyalAppearanceSettings.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    var isFocused by remember { mutableStateOf(false) }
    var isFavorite by remember(product.id) {
        mutableStateOf(RoyalFavorites.isFavorite(context, product.id))
    }
    var showDetail by remember(product.id) { mutableStateOf(false) }

    val themeType = if (appearance.productCardStyle == "emerald_gold") {
        RoyalCardThemeType.EMERALD_GOLD
    } else {
        RoyalCardThemeType.CREAM_GOLD
    }
    val theme = remember(themeType) { RoyalCardThemes.fromType(themeType) }
    val cardScale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "productCardFocusScale"
    )

    val displayCurrency = RoyalCurrencyManager.displayCurrency(context, appearance)
    val baseCurrency = RoyalCurrencyManager.fromCode(appearance.baseCurrencyCode)
    fun toDisplay(amountInBase: Double): String {
        val converted = RoyalCurrencyManager.convertFromBase(
            amountInBase, baseCurrency, displayCurrency, appearance.currencyRates
        ) ?: amountInBase
        return RoyalCurrencyManager.format(converted, displayCurrency)
    }

    val percent = if (product.discountEnabled && product.discountPercent in 1..90) product.discountPercent else 0
    val canIncrease = !product.isUnavailable && (product.stockQuantity == null || quantity < product.stockQuantity)
    val cardShape = RoundedCornerShape(24.dp)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val favoriteAlign = BiasAlignment(if (rtl) -1f else 1f, 0f)

    if (showDetail) {
        ProductDetailDialog(
            product = product,
            currency = displayCurrency.symbol,
            quantity = quantity,
            onAdd = { if (canIncrease) onAdd() },
            onRemove = onRemove,
            onDismiss = { showDetail = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .shadow(
                elevation = if (isFocused) 16.dp else 6.dp,
                shape = cardShape,
                spotColor = if (isFocused) theme.cardBorderFocused else Color(0x40000000)
            )
            .background(brush = Brush.verticalGradient(theme.cardGradient), shape = cardShape)
            .border(
                width = if (isFocused) 2.4.dp else 1.6.dp,
                color = if (isFocused) theme.cardBorderFocused else theme.cardBorderNormal,
                shape = cardShape
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .padding(12.dp)
    ) {
        // 1. الصورة مع الشارات
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF23292E))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (product.isUnavailable) 0.4f else 1f }
            ) {
                val gallery = product.imageUrls
                when {
                    gallery.isNotEmpty() -> ProductImageGallery(
                        images = gallery,
                        modifier = Modifier.fillMaxSize(),
                        onClick = { showDetail = true }
                    )
                    product.imageUrl.isNotBlank() -> RemoteProductImage(url = product.imageUrl)
                    else -> Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = product.name,
                            color = theme.subtitleColor,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }
            }
            ProductBadges(
                product = product,
                showBadges = appearance.showBadges,
                modifier = Modifier.fillMaxSize()
            )
        }

        // زر المفضلة خارج الصورة، أسفلها إلى الجهة اليمنى، حتى لا يغطي الشارات.
        Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            FavoriteButton(
                isFavorite = isFavorite,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                    isFavorite = RoyalFavorites.toggle(context, product.id)
                },
                modifier = Modifier.align(favoriteAlign)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 2. الاسم والوصف
        Text(
            text = if (product.isUnavailable) "غير متوفر • ${product.name}" else product.name,
            color = theme.titleColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        if (product.description.isNotBlank()) {
            Text(
                text = product.description,
                color = theme.subtitleColor,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. السعر بالعملة المعروضة، والسعر القديم مشطوباً عند الخصم
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = toDisplay(product.effectivePrice),
                color = theme.priceColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (percent > 0) {
                Text(
                    text = toDisplay(product.price),
                    color = theme.oldPriceColor,
                    fontSize = 13.5.sp,
                    textDecoration = TextDecoration.LineThrough,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 4. العداد الذهبي
        RoyalQuantityStepper(
            quantity = quantity,
            theme = theme,
            canIncrease = canIncrease,
            onIncrement = onAdd,
            onDecrement = onRemove
        )
    }
}

@Composable
fun SmallCartButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val glintTransition =
        rememberInfiniteTransition(label = "cart_button_glint")

    // ومضة سريعة، ثم انتظار خمس ثوانٍ قبل تكرارها.
    val glint by glintTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = androidx.compose.animation.core.keyframes {
                durationMillis = 5450
                -1f at 0
                -1f at 5000
                1f at 5450
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "cart_button_glint_position"
    )

    val appearance = LocalRoyalAppearanceSettings.current
    val gold = Color(appearance.buttonColor)
    val goldLight = Color(0xFFFFE9A3)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(appearance.buttonColor))
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFF0A8),
                        gold,
                        Color(0xFF8A6415),
                        goldLight
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // لمعة بلورية تمر فوق الدائرة.
        BoxWithConstraints(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
        ) {
            // احسب مسار اللمعة من أبعاد الدائرة الفعلية بالبكسل،
            // حتى تعبر الزر كله على الهواتف ذات كثافات الشاشة المختلفة.
            val buttonWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val buttonHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
            val shineStartX = glint * buttonWidthPx / 2f

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.White.copy(alpha = 0.55f),
                                goldLight.copy(alpha = 0.85f),
                                Color.Transparent,
                                Color.Transparent
                            ),
                            start = Offset(shineStartX, -buttonHeightPx * 0.2f),
                            end = Offset(
                                shineStartX + buttonWidthPx,
                                buttonHeightPx * 1.2f
                            )
                        )
                    )
            )
        }

        Text(
            text = text,
            color = Color(appearance.iconColor),
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = TextStyle(
                shadow = Shadow(
                    color = goldLight,
                    offset = Offset(0f, 0f),
                    blurRadius = 2f
                )
            )
        )
    }
}



private fun darkGreenButtonColor(): Color =
    Color(0xFF032817)


/**
 * شارات المنتج فوق الصورة (حسب حزمة التصميم v4):
 * - جديد: أعلى اليمين. خصم: أعلى اليسار. مميز: أسفل اليمين. كمية محدودة: أسفل اليسار.
 * - نفدت الكمية: في المنتصف، ويُخفَّض وضوح الصورة.
 * المواضع مطلقة (تعكس الاتجاه في RTL) حتى تبقى في أركانها الفعلية.
 */
@Composable
private fun ProductBadges(
    product: Product,
    showBadges: Boolean,
    modifier: Modifier = Modifier
) {
    if (!showBadges) return
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val right = if (rtl) -1f else 1f
    val left = -right
    val soldOut = product.isUnavailable
    Box(modifier = modifier.fillMaxSize()) {
        if (!soldOut && product.isNewNow) {
            BadgePill(
                text = "✨ جديد",
                brush = Brush.linearGradient(listOf(Color(0xFF00C896), Color(0xFF0095FF))),
                textColor = Color.White,
                modifier = Modifier.align(BiasAlignment(right, -1f)).padding(6.dp)
            )
        }
        if (product.discountEnabled && product.discountPercent in 1..90) {
            BadgePill(
                text = "-${product.discountPercent}%",
                brush = Brush.linearGradient(listOf(Color(0xFFFF3B5C), Color(0xFFFF7A45))),
                textColor = Color.White,
                modifier = Modifier.align(BiasAlignment(left, -1f)).padding(6.dp)
            )
        }
        if (!soldOut && product.isFeatured) {
            BadgePill(
                text = "★ مميز",
                brush = Brush.linearGradient(listOf(Color(0xFFD4AF37), Color(0xFFF3E5AB))),
                textColor = Color(0xFF15192B),
                modifier = Modifier.align(BiasAlignment(right, 1f)).padding(6.dp)
            )
        }
        if (!soldOut && product.availability == "limited") {
            val stock = product.stockQuantity ?: 0
            BadgePill(
                text = if (stock > 0) "بقي $stock فقط" else "كمية محدودة",
                brush = Brush.linearGradient(listOf(Color(0xFFFF8C00), Color(0xFFFF5500))),
                textColor = Color.White,
                modifier = Modifier.align(BiasAlignment(left, 1f)).padding(6.dp)
            )
        }
        if (soldOut) {
            SoldOutBadge(modifier = Modifier.align(Alignment.Center))
        }
    }
}

/** كبسولة ملونة بتدرج، بنص عريض. */
@Composable
private fun BadgePill(
    text: String,
    brush: Brush,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = textColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(brush)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** شارة "نفدت الكمية" في منتصف الصورة. */
@Composable
private fun SoldOutBadge(modifier: Modifier = Modifier) {
    Text(
        text = "نفدت الكمية",
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC2C3246))
            .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** زر القلب للمفضلة، يظهر أسفل الصورة من الجهة اليمنى. */
@Composable
private fun FavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val heartColor = if (isFavorite) Color(0xFFC0392B) else Color(0xFF6B756F)
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val w = size.width
            val h = size.height
            val heart = Path().apply {
                moveTo(0.5f * w, 0.85f * h)
                cubicTo(0.2f * w, 0.62f * h, 0.02f * w, 0.47f * h, 0.02f * w, 0.28f * h)
                cubicTo(0.02f * w, 0.12f * h, 0.14f * w, 0.02f * h, 0.28f * w, 0.02f * h)
                cubicTo(0.38f * w, 0.02f * h, 0.46f * w, 0.08f * h, 0.5f * w, 0.16f * h)
                cubicTo(0.54f * w, 0.08f * h, 0.62f * w, 0.02f * h, 0.72f * w, 0.02f * h)
                cubicTo(0.86f * w, 0.02f * h, 0.98f * w, 0.12f * h, 0.98f * w, 0.28f * h)
                cubicTo(0.98f * w, 0.47f * h, 0.8f * w, 0.62f * h, 0.5f * w, 0.85f * h)
                close()
            }
            if (isFavorite) {
                drawPath(path = heart, color = heartColor)
            } else {
                drawPath(path = heart, color = heartColor, style = Stroke(width = 1.4.dp.toPx()))
            }
        }
    }
}

