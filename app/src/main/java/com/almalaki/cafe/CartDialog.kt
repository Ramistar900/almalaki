package com.almalaki.cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * نافذة السلة بتصميم حزمة "Royal Store Checkout & Cart":
 * مقبض، عنوان وزر إفراغ، صفوف منتجات بعداد كمية، طريقة الدفع، الإجمالي، ثم زر المتابعة.
 * الألوان من إعدادات المظهر الحالية، والمبالغ بعملة الإعدادات (currencyLabel).
 * الدفع الإلكتروني معروض لكنه معطّل: الخادم يقبل حالياً الدفع النقدي فقط.
 */
@Composable
fun CartDialog(
    products: List<Product>,
    cart: Map<Int, Int>,
    totalAmount: Double,
    onClose: () -> Unit,
    onCheckout: () -> Unit,
    onIncrease: (Int) -> Unit,
    onDecrease: (Int) -> Unit
) {
    val appearance = LocalRoyalAppearanceSettings.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val itemsMaxHeight = when {
        screenHeightDp < 520 -> 150.dp
        screenHeightDp < 680 -> 230.dp
        else -> 340.dp
    }

    val sheetBackground = Color(appearance.cardColor)
    val textColor = Color(appearance.textColor)
    val gold = Color(appearance.buttonColor)
    val goldBorder = Color(appearance.borderColor)
    val context = LocalContext.current
    val baseCurrency = RoyalCurrencyManager.fromCode(appearance.baseCurrencyCode)
    val rates = appearance.currencyRates
    val currencyChoices = RoyalCurrencyManager.availableCurrencies(baseCurrency, rates)
    var displayCode by remember { mutableStateOf(RoyalCurrencyManager.activeCode(context)) }
    val displayCurrency = currencyChoices.firstOrNull { it.code == displayCode } ?: baseCurrency
    // كل المبالغ محفوظة بعملة الأساس، وتُحوَّل هنا للعرض فقط.
    fun money(amountInBase: Double): String {
        val converted = RoyalCurrencyManager.convertFromBase(amountInBase, baseCurrency, displayCurrency, rates)
            ?: amountInBase
        return RoyalCurrencyManager.format(converted, displayCurrency)
    }
    val mutedText = textColor.copy(alpha = 0.6f)
    val rowBackground = textColor.copy(alpha = 0.06f)
    val clearRed = Color(0xFFFF6B6B)

    val selectedProducts = products.filter { (cart[it.id] ?: 0) > 0 }
    val itemsTotal = selectedProducts.sumOf { it.effectivePrice * (cart[it.id] ?: 0) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .heightIn(max = (screenHeightDp - 24).coerceAtLeast(320).dp)
                .background(sheetBackground, RoundedCornerShape(24.dp))
                .border(1.dp, goldBorder.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            // مقبض السحب
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 4.dp)
                    .align(Alignment.CenterHorizontally)
                    .background(goldBorder.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(12.dp))

            // العنوان وزر إفراغ السلة
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سلة المشتريات",
                    color = gold,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (selectedProducts.isNotEmpty()) {
                    Text(
                        text = "إفراغ السلة",
                        color = clearRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, clearRed.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable {
                                // إفراغ السلة بتخفيض كل منتج حتى الصفر
                                selectedProducts.forEach { product ->
                                    repeat(cart[product.id] ?: 0) { onDecrease(product.id) }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            if (currencyChoices.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currencyChoices.forEach { currency ->
                        val selected = currency.code == displayCurrency.code
                        Text(
                            text = "${currency.symbol} ${currency.code}",
                            color = if (selected) Color.Black else textColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) gold else gold.copy(alpha = 0.08f), RoundedCornerShape(50))
                                .border(1.dp, gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .clickable {
                                    displayCode = currency.code
                                    RoyalCurrencyManager.setActiveCode(context, currency.code)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (selectedProducts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBackground, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "السلة فارغة", color = gold, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(text = "أضف منتجاتك المفضلة للمتابعة", color = mutedText, fontSize = 12.sp)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = itemsMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedProducts.forEach { product ->
                        val quantity = cart[product.id] ?: 0
                        CartItemRow(
                            name = product.name,
                            imageUrl = product.imageUrl,
                            subtotal = money(product.effectivePrice * quantity),
                            quantity = quantity,
                            textColor = textColor,
                            gold = gold,
                            rowBackground = rowBackground,
                            onIncrease = { onIncrease(product.id) },
                            onDecrease = { onDecrease(product.id) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // طريقة الدفع
            Text(text = "طريقة الدفع:", color = mutedText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentChoice(
                    label = "💵 الدفع نقداً",
                    selected = true,
                    enabled = true,
                    gold = gold,
                    textColor = textColor,
                    modifier = Modifier.weight(1f)
                )
                PaymentChoice(
                    label = "💳 دفع إلكتروني (قريباً)",
                    selected = false,
                    enabled = false,
                    gold = gold,
                    textColor = textColor,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(14.dp))

            // الإجمالي وزر المتابعة
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "الإجمالي النهائي:", color = mutedText, fontSize = 12.sp)
                    Text(
                        text = money(itemsTotal),
                        color = gold,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "متابعة لإتمام الطلب",
                    color = Color.Black,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(min = 150.dp)
                        .clip(RoundedCornerShape(50))
                        .background(gold, RoundedCornerShape(50))
                        .clickable(enabled = selectedProducts.isNotEmpty()) { onCheckout() }
                        .padding(horizontal = 16.dp, vertical = 13.dp)
                )
            }
        }
    }
}

@Composable
private fun CartItemRow(
    name: String,
    imageUrl: String,
    subtotal: String,
    quantity: Int,
    textColor: Color,
    gold: Color,
    rowBackground: Color,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground, RoundedCornerShape(14.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFE9DFC8))
        ) {
            if (imageUrl.isNotBlank()) {
                RemoteProductImage(url = imageUrl)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(text = subtotal, color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton(symbol = "+", gold = gold, onClick = onIncrease)
            Text(
                text = quantity.toString(),
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 30.dp)
            )
            StepperButton(symbol = "−", gold = gold, onClick = onDecrease)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, gold: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(gold, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = symbol, color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PaymentChoice(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    gold: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        color = when {
            selected -> Color.Black
            enabled -> textColor
            else -> textColor.copy(alpha = 0.4f)
        },
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) gold else gold.copy(alpha = 0.08f), RoundedCornerShape(50))
            .border(1.dp, gold.copy(alpha = if (enabled) 0.5f else 0.2f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 12.dp)
    )
}
