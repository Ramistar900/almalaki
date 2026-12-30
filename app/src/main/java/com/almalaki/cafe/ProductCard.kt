package com.almalaki.cafe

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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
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
    val adaptiveProfile = LocalRoyalAdaptiveProfile.current
    val appearance = LocalRoyalAppearanceSettings.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val cartButtonSize = adaptiveProfile.iconSize(32.dp)
        .coerceIn(27.dp, 44.dp)
    var isFocused by remember { mutableStateOf(false) }
    var isFavorite by remember(product.id) {
        mutableStateOf(RoyalFavorites.isFavorite(context, product.id))
    }
    var showDetail by remember(product.id) { mutableStateOf(false) }

    val transition =
        rememberInfiniteTransition(label = "royal_border")

    val shine = if (appearance.cardMotion == "glow") {
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "royal_shine"
        ).value
    } else 0f
    val floatOffset = if (appearance.cardMotion == "float") {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "royal_card_float"
        ).value
    } else 0f

    // ألوان البطاقة الملكية
    val gold = Color(appearance.borderColor)
    val goldLight = Color(0xFFFFE9A3)
    val cream = Color(appearance.cardColor)
    val darkGreen = Color(appearance.textColor)
    val productGreen = Color(appearance.textColor)
    val priceText = Color(appearance.textColor)
    val cardShape = when (appearance.cardShape) {
        "soft" -> RoundedCornerShape(18.dp)
        "square" -> RoundedCornerShape(3.dp)
        "pill" -> RoundedCornerShape(28.dp)
        else -> RoundedCornerShape(10.dp)
    }

    // إطار أخضر ملكي متحرك بلمعة ذهبية
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF032817),
            Color(0xFF0A6B3B),
            Color(0xFFB8E2C7),
            gold,
            Color(0xFF176A3D),
            Color(0xFF032817)
        ),
        start = Offset(
            shine * 500f,
            shine * 200f
        ),
        end = Offset(
            shine * 500f + 400f,
            shine * 200f + 250f
        )
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = floatOffset }
            .onFocusChanged {
                isFocused = it.isFocused
            }
            .onKeyEvent { event ->
                val key = event.nativeKeyEvent

                if (
                    key.action == KeyEvent.ACTION_UP &&
                    (
                        key.keyCode == KeyEvent.KEYCODE_ENTER ||
                        key.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    )
                ) {
                    if (!product.isUnavailable &&
                        (product.stockQuantity == null || quantity < product.stockQuantity)
                    ) {
                        AppSounds.productAdded(context)
                        onAdd()
                    }
                    true
                } else {
                    false
                }
            }
            .focusable(),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = cream
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cream)
                .border(
                    width = if (isFocused) 3.dp else 2.dp,
                    brush = if (isFocused) {
                        Brush.linearGradient(
                            listOf(
                                Color.White,
                                Color(0xFFFFF4C2),
                                goldLight,
                                Color(0xFF16A05A),
                                gold,
                                Color.White
                            )
                        )
                    } else if (appearance.cardMotion == "glow") {
                        borderBrush
                    } else {
                        Brush.linearGradient(listOf(gold, gold))
                    },
                    shape = cardShape
                )
                .padding(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            if (showDetail) {
                ProductDetailDialog(
                    product = product,
                    currency = appearance.currencyLabel,
                    quantity = quantity,
                    onAdd = {
                        if (!product.isUnavailable &&
                            (product.stockQuantity == null || quantity < product.stockQuantity)
                        ) {
                            AppSounds.productAdded(context)
                            onAdd()
                        }
                    },
                    onRemove = {
                        AppSounds.productClick(context)
                        onRemove()
                    },
                    onDismiss = { showDetail = false }
                )
            }

            // مساحة صورة أوضح مع زوايا ناعمة، مع إبقاء مصدر الصورة كما هو.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFFE9DFC8)),
                contentAlignment = Alignment.Center
            ) {
                val gallery = product.imageUrls
                if (gallery.isNotEmpty()) {
                    ProductImageGallery(
                        images = gallery,
                        modifier = Modifier.fillMaxSize(),
                        onClick = { showDetail = true }
                    )
                } else {
                    Text(
                        text = product.name,
                        color = darkGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(6.dp)
                    )
                }
                ProductBadges(
                    product = product,
                    showBadges = appearance.showBadges,
                    modifier = Modifier.fillMaxSize()
                )
                FavoriteButton(
                    isFavorite = isFavorite,
                    onClick = {
                        isFavorite = RoyalFavorites.toggle(context, product.id)
                    },
                    modifier = Modifier
                        .align(BiasAlignment(if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f, 1f))
                        .padding(6.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = 8.dp,
                        bottom = 3.dp
                    ),
                horizontalArrangement =
                    Arrangement.spacedBy(6.dp),
                verticalAlignment =
                    Alignment.Top
            ) {

                // اسم المنتج والسعر
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement =
                        Arrangement.spacedBy(3.dp)
                ) {
                    // حالة المنتج تظهر دائماً في الصف نفسه لتتطابق البطاقات
                    Text(
                        text = if (product.isUnavailable) "غير متوفر" else " ",
                        color = Color(0xFFC0392B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )

                    Text(
                        text = product.name,
                        color = productGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = product.description.ifBlank { " " },
                        color = productGreen.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        minLines = 1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(3.dp)
                    ) {
                        if (product.discountEnabled && product.discountPercent in 1..90) {
                            Text(
                                text = "%,.0f".format(product.price),
                                color = Color(0xFF8A8F8B),
                                fontSize = 10.sp,
                                textDecoration = TextDecoration.LineThrough,
                                maxLines = 1
                            )
                        }

                        Text(
                            text = "%,.0f".format(product.effectivePrice),
                            color = priceText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )

                        Text(
                            text = appearance.currencyLabel,
                            color = productGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // الشراء وأزرار الكمية
                Column(
                    modifier = Modifier.weight(0.9f),
                    horizontalAlignment =
                        Alignment.CenterHorizontally,
                    verticalArrangement =
                        Arrangement.spacedBy(3.dp)
                ) {

                    // كلمة شراء حمراء لامعة
                    Text(
                        text = if (product.isUnavailable) "غير متوفر" else appearance.buyButtonText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(27.dp)
                            .clickable(enabled = !product.isUnavailable) {
                                if (product.stockQuantity == null || quantity < product.stockQuantity) {
                                    AppSounds.productAdded(context)
                                    onAdd()
                                }
                            },
                        color = if (product.isUnavailable) Color.Gray else Color(appearance.buttonColor),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color(0xFFFF5A36),
                                offset = Offset(0f, 0f),
                                blurRadius = 9f
                            )
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.spacedBy(3.dp),
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {

                        // زر الإنقاص داخل دائرة خضراء بإطار ذهبي
                        SmallCartButton(
                            text = "−",
                            modifier = Modifier.weight(1f),
                            size = cartButtonSize,
                            onClick = {
                                AppSounds.productClick(context)
                                onRemove()
                            }
                        )

                        // العدد بلون واضح على الخلفية العاجية
                        Text(
                            text = quantity.toString(),
                            modifier = Modifier.weight(0.8f),
                            color = darkGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )

                        // زر الإضافة داخل دائرة خضراء بإطار ذهبي
                        SmallCartButton(
                            text = "+",
                            modifier = Modifier.weight(1f),
                            size = cartButtonSize,
                            onClick = {
                                if (!product.isUnavailable &&
                                    (product.stockQuantity == null || quantity < product.stockQuantity)
                                ) {
                                    AppSounds.productAdded(context)
                                    onAdd()
                                }
                            }
                        )
                    }
                }
            }
        }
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
 * شارات المنتج فوق الصورة بثلاثة أشكال:
 * - جديد: شريط مائل في الزاوية اليمنى العليا.
 * - خصم: مثلث ذهبي في الزاوية اليسرى العليا.
 * - كمية محدودة: كبسولة ملتصقة بالحافة السفلية اليسرى.
 * المواضع مطلقة (غير متأثرة باتجاه RTL) حتى لا تتداخل الشارات.
 */
@Composable
private fun ProductBadges(
    product: Product,
    showBadges: Boolean,
    modifier: Modifier = Modifier
) {
    if (!showBadges) return
    // BiasAlignment ينعكس في RTL، لذلك نعكس الإشارة لتبقى الشارات في أركانها الفعلية.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val right = if (rtl) -1f else 1f
    val left = -right
    Box(modifier = modifier.fillMaxSize()) {
        if (product.isNewNow) {
            CornerRibbonBadge(
                text = "جديد",
                modifier = Modifier.align(BiasAlignment(right, -1f))
            )
        }
        if (product.discountEnabled && product.discountPercent in 1..90) {
            CornerTriangleBadge(
                text = "-${product.discountPercent}%",
                modifier = Modifier.align(BiasAlignment(left, -1f))
            )
        }
        if (product.availability == "limited") {
            EdgePillBadge(
                text = "كمية محدودة" + (product.stockQuantity?.let { " • $it" } ?: ""),
                modifier = Modifier.align(BiasAlignment(left, 1f))
            )
        }
    }
}

/** شريط مائل يقطع الزاوية اليمنى العليا. النص يُرسم على نفس اللوحة فيبقى داخل الشريط. */
@Composable
private fun CornerRibbonBadge(text: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(
        color = Color(0xFFECFDF5),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold
    )
    Canvas(modifier = modifier.size(64.dp)) {
        val w = size.width
        val path = Path().apply {
            moveTo(0.39f * w, 0f)
            lineTo(0.64f * w, 0f)
            lineTo(w, 0.36f * w)
            lineTo(w, 0.61f * w)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF0F5B45), Color(0xFF0A3D2E))
            )
        )
        drawPath(path = path, color = Color(0xFFD4AF37), style = Stroke(width = 1.dp.toPx()))

        // مركز الشريط يقع على الخط x - y = 0.5w، ويُدار النص بزاوية 45 درجة حوله.
        val center = Offset(0.75f * w, 0.25f * w)
        val layout = measurer.measure(text = text, style = style, maxLines = 1)
        rotate(degrees = 45f, pivot = center) {
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    center.x - layout.size.width / 2f,
                    center.y - layout.size.height / 2f
                )
            )
        }
    }
}

/** مثلث ذهبي مقطوع في الزاوية اليسرى العليا. النص يُرسم داخل المثلث على نفس اللوحة. */
@Composable
private fun CornerTriangleBadge(text: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(
        color = Color(0xFF2B2418),
        fontSize = 9.sp,
        fontWeight = FontWeight.Black
    )
    Canvas(modifier = modifier.size(44.dp)) {
        val w = size.width
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(0.85f * w, 0f)
            lineTo(0f, 0.85f * w)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFE9C46A), Color(0xFFB8862B))
            )
        )

        // مركز النص داخل المثلث على الخط x = y، ويُدار بزاوية -45 درجة.
        val center = Offset(0.28f * w, 0.28f * w)
        val layout = measurer.measure(text = text, style = style, maxLines = 1)
        rotate(degrees = -45f, pivot = center) {
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    center.x - layout.size.width / 2f,
                    center.y - layout.size.height / 2f
                )
            )
        }
    }
}

/** كبسولة ملتصقة بالحافة السفلية اليسرى، بلا هامش. */
@Composable
private fun EdgePillBadge(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(topStart = 0.dp, topEnd = 8.dp, bottomEnd = 0.dp, bottomStart = 7.dp))
            .background(Color(0xE62D1F18))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_badge_limited),
            contentDescription = null,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            color = Color(0xFFFFEDD5),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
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

