package com.almalaki.cafe

import android.content.res.ColorStateList
import android.graphics.drawable.Animatable
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Displays purpose-built Royal VectorDrawable / AnimatedVectorDrawable category art.
 * Motion runs only while the icon is visible and is stopped when it leaves composition.
 */
@Composable
fun RoyalAnimatedIcon(
    iconRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    royalIcon: RoyalIcon? = null,
    useUnifiedVariant: Boolean = true
) {
    val context = LocalContext.current
    val appearance = LocalRoyalAppearanceSettings.current
    val style = royalIcon?.let { appearance.iconVariants[it.name] ?: appearance.iconStyle } ?: appearance.iconStyle
    val resolvedColor = royalIcon?.let { Color(appearance.iconColors[it.name] ?: appearance.iconColor) } ?: Color(appearance.iconColor)
    val transition = rememberInfiniteTransition(label = "royal_icon_style_motion")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (style) { "solid" -> 720; "crystal" -> 2100; else -> 1500 },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "royal_icon_style_phase"
    )
    val drawable = remember(iconRes, royalIcon, style) {
        val resolvedRes = if (useUnifiedVariant) royalIcon?.let { royalUnifiedIconResource(it, style) } ?: iconRes else iconRes
        ContextCompat.getDrawable(context, resolvedRes)?.mutate()
    }

    DisposableEffect(drawable, animated) {
        val motion = drawable as? Animatable
        if (animated) motion?.start() else motion?.stop()
        onDispose { motion?.stop() }
    }

    Box(modifier = modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
        if (style != "line") {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    resolvedColor.copy(alpha = if (style == "solid") 0.16f else 0.10f),
                    if (style == "solid") CircleShape else RoundedCornerShape(8.dp)
                )
            )
        }
        AndroidView(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                when (style) {
                    "solid" -> {
                        val pulse = 0.94f + (phase * 0.10f)
                        scaleX = pulse
                        scaleY = pulse
                        translationY = (1f - phase) * 1.5f
                    }
                    "crystal" -> {
                        rotationZ = (phase - 0.5f) * 10f
                        alpha = 0.82f + phase * 0.18f
                    }
                    else -> {
                        val pulse = 0.97f + (phase * 0.04f)
                        scaleX = pulse
                        scaleY = pulse
                    }
                }
            },
            factory = { viewContext ->
                ImageView(viewContext).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    this.contentDescription = contentDescription
                }
            },
            update = { imageView ->
                imageView.contentDescription = contentDescription
                imageView.imageTintList = if (royalIcon != null) ColorStateList.valueOf(resolvedColor.toArgb()) else null
                if (imageView.drawable !== drawable) imageView.setImageDrawable(drawable)
            }
        )
    }
}

/** Resolve every customer category to a purpose-built animated Royal illustration. */
fun royalFoodIconResource(category: String): Int {
    val value = category.trim().lowercase(Locale.ROOT)
    return when {
        listOf("لدينا أيضاً", "لدينا ايضا", "لدينا أيضًا", "لدينا ايضاً", "لدينا كذلك", "we also have", "more for you").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_we_have_more_animated
        value == "الكل" || value == "all" ||
            listOf("جميع", "كل المنتجات", "all products").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_customer_category_all_animated
        listOf("قهوة", "كافي", "كافيه", "coffee", "espresso", "لاتيه", "موكا", "كابتشينو").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_coffee_animated
        listOf("عصير", "juice", "سموذي", "smoothie", "مشروبات", "مشروب", "drinks", "drink", "beverages", "beverage", "مياه", "ماء", "soda", "مشروبات باردة").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_juice_animated
        listOf("حلويات", "حلوى", "dessert", "sweets", "كيك", "cake", "معجنات حلوة", "cupcake", "بوظة", "آيس كريم", "ايس كريم", "ice cream", "ice_cream").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_dessert_animated
        listOf("شاورما", "shawarma").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_shawarma_animated
        listOf("برغر", "برجر", "burger", "hamburger").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_burger_animated
        listOf("بيتزا", "pizza").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_pizza_animated
        listOf("شاي", "tea").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_tea_animated
        listOf("سلطة", "salad").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_salad_animated
        listOf("ساندويش", "ساندويتش", "سندويش", "سندويشة", "sandwich").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_sandwich_animated
        listOf("طعام", "الطعام", "أطعمة", "اطعمة", "مأكولات", "ماكولات", "وجبات", "وجبة", "مشكل", "مشكلّ", "مشاوي", "مشويات", "food", "meals", "meal", "main dishes", "mixed").any { value.contains(it, ignoreCase = true) } ->
            R.drawable.royal_food_meal_animated
        // Unknown/custom categories still receive a detailed animated food illustration,
        // never an emoji, gift box, or plain generic symbol.
        else -> R.drawable.royal_food_meal_animated
    }
}

/** Animated line icons for the customer navigation and drawer. */
fun royalCustomerNavigationIconResource(icon: RoyalIcon): Int = when (icon) {
    RoyalIcon.CART -> R.drawable.royal_customer_nav_cart_animated
    RoyalIcon.ORDERS -> R.drawable.royal_customer_nav_orders_animated
    RoyalIcon.PROFILE -> R.drawable.royal_customer_nav_account_animated
    RoyalIcon.RESERVATIONS -> R.drawable.royal_customer_nav_reservation_animated
    RoyalIcon.STORE -> R.drawable.royal_customer_nav_store_animated
    RoyalIcon.SETTINGS -> R.drawable.royal_customer_nav_settings_animated
    else -> R.drawable.royal_customer_nav_account_animated
}

/** Drawer-specific treatment: developer access uses its own crowned profile mark. */
fun royalDrawerIconResource(icon: RoyalIcon): Int = when (icon) {
    RoyalIcon.PROFILE -> R.drawable.royal_customer_nav_developer_animated
    RoyalIcon.STORE -> R.drawable.royal_customer_nav_store_animated
    RoyalIcon.SETTINGS -> R.drawable.royal_customer_nav_settings_animated
    else -> royalCustomerNavigationIconResource(icon)
}

/** Icons reflect the persisted order status; unknown states keep the text-only fallback. */
fun royalOrderStatusIconResource(status: String): Int? = when (status.trim().lowercase(Locale.ROOT)) {
    "new" -> R.drawable.royal_order_new_animated
    "preparing" -> R.drawable.royal_order_preparing_animated
    "ready" -> R.drawable.royal_order_ready_animated
    "completed", "complete" -> R.drawable.royal_purchase_complete_animated
    "cancelled", "canceled" -> R.drawable.royal_order_cancelled_animated
    else -> null
}

/**
 * Food illustrations are multi-colour artwork. Tinting them with a single colour
 * flattens them into a plain silhouette (which looks like a dot in the category
 * pills), so only monochrome line icons take the theme tint.
 */
fun royalFoodTintIcon(category: String): RoyalIcon? =
    if (royalFoodIconResource(category) == R.drawable.royal_customer_category_all_animated) {
        royalFoodAppearanceIcon(category)
    } else {
        null
    }

/** Maps detailed food category artwork to its independently customizable icon key. */
fun royalFoodAppearanceIcon(category: String): RoyalIcon {
    val value = category.trim().lowercase(Locale.ROOT)
    return when {
        listOf("قهوة", "كافي", "كافيه", "coffee", "espresso", "لاتيه", "موكا", "كابتشينو").any { value.contains(it, true) } -> RoyalIcon.COFFEE
        listOf("عصير", "juice", "سموذي", "smoothie", "مياه", "ماء").any { value.contains(it, true) } -> RoyalIcon.JUICE
        listOf("حلويات", "حلوى", "dessert", "sweets", "كيك", "cake", "بوظة", "آيس كريم", "ايس كريم", "ice cream").any { value.contains(it, true) } -> RoyalIcon.DESSERT
        listOf("مشروبات", "مشروب", "drinks", "drink", "beverages", "beverage", "soda", "شاي", "tea").any { value.contains(it, true) } -> RoyalIcon.DRINK
        else -> RoyalIcon.PRODUCTS
    }
}
