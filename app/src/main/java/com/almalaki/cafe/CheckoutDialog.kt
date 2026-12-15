package com.almalaki.cafe

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// ألوان نافذة الدفع (مطابقة للفاتورة وواجهة المالك الفاتحة)
private val CheckoutPage = Color(0xFFF4F6F8)
private val CheckoutCard = Color(0xFFFFFFFF)
private val CheckoutInk = Color(0xFF1E293B)
private val CheckoutMuted = Color(0xFF64748B)
private val CheckoutLine = Color(0xFFE2E8F0)
private val CheckoutSoft = Color(0xFFF8FAFC)
private val CheckoutBrand = Color(0xFF1A5F63)
private val CheckoutBrandTint = Color(0xFFF0FDFA)
private val CheckoutDanger = Color(0xFFB91C1C)
private val CheckoutDangerBg = Color(0xFFFEF2F2)

@Composable
fun CheckoutDialog(
    totalAmount: Double,
    loading: Boolean,
    message: String,
    successOrderNumber: String,
    onClose: () -> Unit,
    onConfirm: (
        String,
        String,
        String,
        String
    ) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp
    val savedCustomerProfile = remember(context) {
        loadRoyalCustomerProfile(context)
    }

    var customerName by remember(savedCustomerProfile) {
        mutableStateOf(savedCustomerProfile.name)
    }
    var customerPhone by remember(savedCustomerProfile) {
        mutableStateOf(savedCustomerProfile.phone)
    }
    var deliveryAddress by remember(savedCustomerProfile) {
        mutableStateOf(savedCustomerProfile.address)
    }
    var fulfillmentType by remember(savedCustomerProfile) {
        mutableStateOf(savedCustomerProfile.fulfillmentType)
    }

    LaunchedEffect(successOrderNumber) {
        if (successOrderNumber.isNotEmpty()) {
            AppSounds.orderSuccess(context)
        }
    }

    val successTransition = rememberInfiniteTransition(label = "checkout_success")
    val successGlow by successTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "success_glow"
    )

    Dialog(
        onDismissRequest = {
            if (!loading) onClose()
        },
        properties = DialogProperties(
            dismissOnBackPress = !loading,
            dismissOnClickOutside = !loading
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (screenWidthDp >= 600) 640.dp else 480.dp)
                .heightIn(max = (screenHeightDp - 24).coerceAtLeast(320).dp)
                .background(CheckoutPage, RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            if (successOrderNumber.isNotEmpty()) {
                CheckoutSuccessContent(
                    orderNumber = successOrderNumber,
                    glow = successGlow,
                    onClose = {
                        AppSounds.buttonClick(context)
                        onClose()
                    }
                )
            } else {
                CheckoutFormContent(
                    customerName = customerName,
                    onCustomerNameChange = { customerName = it },
                    customerPhone = customerPhone,
                    onCustomerPhoneChange = { customerPhone = it },
                    deliveryAddress = deliveryAddress,
                    onDeliveryAddressChange = { deliveryAddress = it },
                    fulfillmentType = fulfillmentType,
                    onFulfillmentTypeChange = {
                        AppSounds.buttonClick(context)
                        fulfillmentType = it
                    },
                    totalAmount = totalAmount,
                    loading = loading,
                    message = message,
                    context = context,
                    onClose = {
                        AppSounds.buttonClick(context)
                        onClose()
                    },
                    onConfirm = {
                        AppSounds.buttonClick(context)
                        onConfirm(
                            customerName,
                            customerPhone,
                            deliveryAddress,
                            fulfillmentType
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun CheckoutSuccessContent(
    orderNumber: String,
    glow: Float,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    alpha = 0.6f + glow * 0.4f
                    scaleX = 0.96f + glow * 0.04f
                    scaleY = 0.96f + glow * 0.04f
                }
                .background(CheckoutBrand, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✓",
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "تم تأكيد الطلب",
            color = CheckoutInk,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "تم إرسال طلبك بنجاح",
            color = CheckoutMuted,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CheckoutBrandTint, RoundedCornerShape(16.dp))
                .border(1.dp, CheckoutBrand.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "رقم الطلب",
                color = CheckoutMuted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = orderNumber,
                color = CheckoutBrand,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CheckoutBrand,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "إغلاق",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun CheckoutFormContent(
    customerName: String,
    onCustomerNameChange: (String) -> Unit,
    customerPhone: String,
    onCustomerPhoneChange: (String) -> Unit,
    deliveryAddress: String,
    onDeliveryAddressChange: (String) -> Unit,
    fulfillmentType: String,
    onFulfillmentTypeChange: (String) -> Unit,
    totalAmount: Double,
    loading: Boolean,
    message: String,
    context: android.content.Context,
    onClose: () -> Unit,
    onConfirm: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ===== العنوان =====
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(CheckoutBrand, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("♛", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text("تأكيد الطلب", color = CheckoutInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("أكمل بيانات طلبك", color = CheckoutMuted, fontSize = 12.sp)
            }

            // ===== بيانات الزبون =====
            CheckoutSection(title = "بياناتك") {
                CheckoutField(
                    value = customerName,
                    onValueChange = onCustomerNameChange,
                    label = "الاسم",
                    enabled = !loading,
                    onFocus = { AppSounds.buttonClick(context) }
                )
                CheckoutField(
                    value = customerPhone,
                    onValueChange = onCustomerPhoneChange,
                    label = "رقم الهاتف (اختياري)",
                    enabled = !loading,
                    onFocus = { AppSounds.buttonClick(context) }
                )
            }

            // ===== طريقة الاستلام =====
            CheckoutSection(title = "طريقة استلام الطلب") {
                CheckoutChoiceCard(
                    selected = fulfillmentType == "داخل المحل",
                    icon = "☕",
                    title = "داخل المحل",
                    subtitle = "استلام طلبك من الكافيه",
                    enabled = !loading,
                    onClick = { onFulfillmentTypeChange("داخل المحل") }
                )
                CheckoutChoiceCard(
                    selected = fulfillmentType == "توصيل إلى المنزل",
                    icon = "🏠",
                    title = "توصيل إلى المنزل",
                    subtitle = "يصلك الطلب إلى عنوانك",
                    enabled = !loading,
                    onClick = { onFulfillmentTypeChange("توصيل إلى المنزل") }
                )
                if (fulfillmentType == "توصيل إلى المنزل") {
                    CheckoutField(
                        value = deliveryAddress,
                        onValueChange = onDeliveryAddressChange,
                        label = "عنوان التوصيل",
                        enabled = !loading,
                        minLines = 2,
                        onFocus = { AppSounds.buttonClick(context) }
                    )
                }
            }

            // ===== طريقة الدفع =====
            CheckoutSection(title = "طريقة الدفع") {
                CheckoutPaymentCard(
                    selected = true,
                    icon = "💵",
                    title = "الدفع نقداً",
                    subtitle = "عند الاستلام أو داخل المطعم",
                    enabled = !loading,
                    onClick = {}
                )
            }

            // ===== الإجمالي =====
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CheckoutBrandTint, RoundedCornerShape(14.dp))
                    .border(1.dp, CheckoutBrand.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("الإجمالي المطلوب", color = CheckoutInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Royal Coffee", color = CheckoutMuted, fontSize = 11.sp)
                }
                Text(
                    text = formatPrice(totalAmount),
                    color = CheckoutBrand,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (message.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CheckoutDangerBg, RoundedCornerShape(12.dp))
                        .border(1.dp, CheckoutDanger.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = message,
                        color = CheckoutDanger,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onClose,
                enabled = !loading,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("إلغاء", color = CheckoutInk, fontSize = 14.sp)
            }

            Button(
                onClick = onConfirm,
                enabled = !loading,
                modifier = Modifier.weight(1.5f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CheckoutBrand,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (loading) "جاري إرسال الطلب..." else "تأكيد الطلب",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** قسم أبيض بعنوان واضح يضم حقوله أو خياراته. */
@Composable
private fun CheckoutSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CheckoutCard, RoundedCornerShape(16.dp))
            .border(1.dp, CheckoutLine, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            color = CheckoutInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )
        content()
    }
}

@Composable
private fun CheckoutField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    minLines: Int = 1,
    onFocus: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                if (focusState.isFocused) onFocus()
            },
        enabled = enabled,
        label = {
            Text(text = label)
        },
        singleLine = minLines == 1,
        minLines = minLines,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = CheckoutInk,
            unfocusedTextColor = CheckoutInk,
            disabledTextColor = CheckoutMuted,
            focusedContainerColor = CheckoutCard,
            unfocusedContainerColor = CheckoutSoft,
            disabledContainerColor = CheckoutSoft,
            focusedBorderColor = CheckoutBrand,
            unfocusedBorderColor = CheckoutLine,
            disabledBorderColor = CheckoutLine,
            focusedLabelColor = CheckoutBrand,
            unfocusedLabelColor = CheckoutMuted,
            disabledLabelColor = CheckoutMuted,
            cursorColor = CheckoutBrand
        )
    )
}

@Composable
private fun CheckoutChoiceCard(
    selected: Boolean,
    icon: String,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (selected) CheckoutBrandTint else CheckoutSoft,
                shape = RoundedCornerShape(14.dp)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CheckoutBrand else CheckoutLine,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = CheckoutBrand,
                unselectedColor = CheckoutMuted
            )
        )
        Spacer(Modifier.size(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$icon  $title",
                color = CheckoutInk,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = CheckoutMuted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun CheckoutPaymentCard(
    selected: Boolean,
    icon: String,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "payment_icon_motion")
    val iconScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "payment_icon_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (selected) CheckoutBrandTint else CheckoutSoft,
                shape = RoundedCornerShape(14.dp)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CheckoutBrand else CheckoutLine,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = icon,
            modifier = Modifier
                .size(34.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
            fontSize = 25.sp
        )
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = CheckoutInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = CheckoutMuted,
                fontSize = 11.sp
            )
        }
        if (selected) {
            Text("✓", color = CheckoutBrand, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}
