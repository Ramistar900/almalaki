package com.almalaki.royaltv

import androidx.compose.ui.draw.clip
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val OrdersGold = Color(0xFFD4AF37)
private val OrdersPanel = Color(0xFF171B22)
private val OrdersText = Color(0xFFF3F0E8)

@Composable
fun RoyalTVOrdersOverlay(
    snapshot: RoyalTVStoreSnapshot?,
    syncError: String?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val panelHeight = (LocalConfiguration.current.screenHeightDp.dp - 120.dp).coerceAtLeast(260.dp)
    var selectedTab by remember { mutableStateOf("online") }
    var tableNumber by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var localOrders by remember { mutableStateOf<List<RoyalTVLocalOrder>>(emptyList()) }
    var localAlertsEnabled by remember { mutableStateOf(RoyalTVLocalOrderBus.isLocalAlertsEnabled(context)) }
    var internetAlertsEnabled by remember { mutableStateOf(RoyalTVLocalOrderBus.isInternetAlertsEnabled(context)) }
    var orderSoundEnabled by remember { mutableStateOf(RoyalTVLocalOrderBus.isOrderSoundEnabled(context)) }
    var actionMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            localOrders = withContext(Dispatchers.IO) {
                RoyalTVLocalOrderBus.getOrders(context)
            }
            delay(2_000L)
        }
    }

    BackHandler(onBack = onClose)
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xF507090D)).padding(18.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = OrdersGold)
            Spacer(Modifier.width(9.dp))
            Text("إدارة الطلبات", color = OrdersGold, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("إغلاق", color = OrdersText) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { selectedTab = "online" }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Outlined.ShoppingBag, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("طلبات الإنترنت", maxLines = 1, softWrap = false)
            }
            Button(onClick = { selectedTab = "local" }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Outlined.Storefront, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("طلبات المحل", maxLines = 1, softWrap = false)
            }
            Button(onClick = { selectedTab = "screens" }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("الإشعارات", maxLines = 1, softWrap = false)
            }
        }
        when (selectedTab) {
            "online" -> {
                RoyalTVOrdersOnlineSplitPanel(
                    snapshot = snapshot,
                    syncError = syncError,
                    modifier = Modifier.fillMaxWidth().height(panelHeight)
                )
            }
            "local" -> {
                Text("طلبات المحل والبث المحلي دون إنترنت", color = OrdersText, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = tableNumber, onValueChange = { tableNumber = it }, modifier = Modifier.fillMaxWidth(), label = { Text("رقم الطاولة") }, singleLine = true)
                OutlinedTextField(value = details, onValueChange = { details = it }, modifier = Modifier.fillMaxWidth(), label = { Text("تفاصيل الطلب (اختياري)") }, minLines = 2)
                Button(
                    onClick = {
                        if (tableNumber.isNotBlank()) {
                            val table = tableNumber
                            val orderDetails = details
                            tableNumber = ""
                            details = ""
                            scope.launch {
                                val created = withContext(Dispatchers.IO) {
                                    RoyalTVLocalOrderBus.addOrder(context, table, orderDetails)
                                }
                                localOrders = withContext(Dispatchers.IO) {
                                    RoyalTVLocalOrderBus.getOrders(context)
                                }
                                try {
                                    RoyalTVLocalOrderBus.broadcastOrderReceived(context, created)
                                    localOrders = withContext(Dispatchers.IO) {
                                        RoyalTVLocalOrderBus.getOrders(context)
                                    }
                                    actionMessage = "تم إرسال إشعار استلام طلب الطاولة ${created.tableNumber} عبر الشبكة المحلية."
                                } catch (error: Exception) {
                                    actionMessage = "حُفظ الطلب محلياً، لكن تعذر بثه: ${error.message}"
                                }
                            }
                        } else actionMessage = "أدخل رقم الطاولة أولاً."
                    }
                ) {
                    Icon(Icons.Outlined.Send, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ وبث الطلب محلياً")
                }
                actionMessage?.let { Text(it, color = OrdersGold) }
                localOrders.forEach { order ->
                    Card(colors = CardDefaults.cardColors(containerColor = OrdersPanel), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("الطاولة ${order.tableNumber}", color = OrdersGold, fontWeight = FontWeight.Bold)
                                if (order.details.isNotBlank()) Text(order.details, color = OrdersText)
                                Text(SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(order.createdAt)), color = OrdersText, fontSize = 11.sp)
                                Text(if (order.broadcast) "تم إرسال إشعار الاستلام" else "محفوظ محلياً", color = OrdersGold, fontSize = 11.sp)
                                if (order.readyNotified) {
                                    Text("تم إرسال إشعار الجاهزية", color = Color(0xFF72C89A), fontSize = 11.sp)
                                } else {
                                    TextButton(onClick = {
                                        scope.launch {
                                            try {
                                                RoyalTVLocalOrderBus.broadcastReady(context, order)
                                                localOrders = withContext(Dispatchers.IO) {
                                                    RoyalTVLocalOrderBus.getOrders(context)
                                                }
                                                actionMessage = "تم إرسال إشعار جاهزية الطاولة ${order.tableNumber}."
                                            } catch (error: Exception) {
                                                actionMessage = "تعذر إرسال إشعار الجاهزية: ${error.message}"
                                            }
                                        }
                                    }) {
                                        Text("إرسال إشعار: الطلب جاهز", color = OrdersGold)
                                    }
                                }
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        RoyalTVLocalOrderBus.removeOrder(context, order.id)
                                        RoyalTVLocalOrderBus.getOrders(context)
                                    }.also { localOrders = it }
                                }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "حذف", tint = OrdersText)
                            }
                        }
                    }
                }
            }
            else -> {
                Text("إعدادات الإشعارات لهذه الشاشة", color = OrdersText, fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = OrdersPanel), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (internetAlertsEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff, contentDescription = null, tint = OrdersGold)
                        Spacer(Modifier.width(8.dp))
                        Text("إشعارات طلبات الإنترنت", color = OrdersText, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            internetAlertsEnabled = !internetAlertsEnabled
                            RoyalTVLocalOrderBus.setInternetAlertsEnabled(context, internetAlertsEnabled)
                        }) { Text(if (internetAlertsEnabled) "مفعّلة" else "متوقفة") }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = OrdersPanel), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (orderSoundEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff, contentDescription = null, tint = OrdersGold)
                        Spacer(Modifier.width(8.dp))
                        Text("صوت تنبيه الطلبات الجديدة", color = OrdersText, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            orderSoundEnabled = !orderSoundEnabled
                            RoyalTVLocalOrderBus.setOrderSoundEnabled(context, orderSoundEnabled)
                        }) { Text(if (orderSoundEnabled) "مفعّل" else "صامت") }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = OrdersPanel), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (localAlertsEnabled) Icons.Outlined.Campaign else Icons.Outlined.NotificationsOff, contentDescription = null, tint = OrdersGold)
                        Spacer(Modifier.width(8.dp))
                        Text("تنبيهات طلبات المحل المحلية", color = OrdersText, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            localAlertsEnabled = !localAlertsEnabled
                            RoyalTVLocalOrderBus.setLocalAlertsEnabled(context, localAlertsEnabled)
                        }) { Text(if (localAlertsEnabled) "مفعّلة" else "متوقفة") }
                    }
                }
                Text("هذه الإعدادات تخص هذه الشاشة حالياً. إدارة إعدادات الشاشات التابعة مركزياً تتطلب إكمال تسجيل وربط الشاشات المحلية.", color = OrdersText, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}


@Composable
fun RoyalTVOrdersEntryPanel(
    snapshot: RoyalTVStoreSnapshot?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastOkAt by remember { mutableStateOf(0L) }
    val orders = snapshot?.orders.orEmpty()
    val newCount = orders.count { it.status.equals("new", ignoreCase = true) }
    val preparingCount = orders.count { it.status.equals("preparing", ignoreCase = true) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF181B22), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .focusable()
            .pointerInput(onOpen) {
                detectTapGestures(onDoubleTap = { onOpen() })
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    if (event.key == Key.DirectionCenter || event.key == Key.Enter) {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastOkAt in 1..650) {
                            lastOkAt = 0L
                            onOpen()
                        } else {
                            lastOkAt = now
                        }
                        true
                    } else false
                } else false
            },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // RTL: الأيقونة على اليمين ثم العنوان.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.ShoppingBag, contentDescription = "الطلبات", tint = OrdersGold, modifier = Modifier.size(24.dp))
            Text("الطلبات", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            EntryCountPill("$newCount جديدة", if (newCount > 0) Color(0xFF72D6A0) else Color(0xFF9AA3AE))
            EntryCountPill("$preparingCount قيد التجهيز", OrdersGold)
        }
        Spacer(modifier = Modifier.weight(1f))
        Text("انقر مرتين لفتح الطلبات", color = Color(0xFF9AA3AE), fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun EntryCountPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF222831), RoundedCornerShape(20.dp))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RoyalTVOrdersOnlineSplitPanel(
    snapshot: RoyalTVStoreSnapshot?,
    syncError: String?,
    modifier: Modifier = Modifier
) {
    val orders = snapshot?.orders.orEmpty().sortedByDescending { it.id }
    var selectedOrderId by remember(snapshot?.restaurantId) { mutableStateOf<Long?>(null) }
    LaunchedEffect(orders.map { it.id }) {
        if (selectedOrderId == null || orders.none { it.id == selectedOrderId }) {
            selectedOrderId = orders.firstOrNull()?.id
        }
    }
    val selectedOrder = orders.firstOrNull { it.id == selectedOrderId }
    val selectedItems = snapshot?.orderItems.orEmpty().filter { it.orderId == selectedOrder?.id }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .background(Color(0xFF090C11), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0x55D4AF37), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (syncError != null) {
                Text(syncError, color = Color(0xFFFF8A80), fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                OrdersCountCard("جديدة", orders.count { it.status.equals("new", true) }, Color(0xFF50C878), Modifier.weight(1f))
                OrdersCountCard("قيد التجهيز", orders.count { it.status.equals("preparing", true) }, OrdersGold, Modifier.weight(1f))
                OrdersCountCard("جاهزة", orders.count { it.status.equals("ready", true) }, Color(0xFF8CCBFF), Modifier.weight(1f))
                OrdersCountCard("مكتملة", orders.count { it.status.equals("completed", true) }, Color(0xFFB7C5D8), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // RTL: first column is the right-hand order list.
                Column(
                    modifier = Modifier.weight(0.40f).fillMaxHeight()
                        .background(OrdersPanel, RoundedCornerShape(9.dp))
                        .padding(8.dp)
                ) {
                    Text("قائمة الطلبات  •  ${orders.size}", color = OrdersGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    if (orders.isEmpty()) {
                        Text("لا توجد طلبات لهذا المتجر حالياً.", color = OrdersText, fontSize = 13.sp)
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            orders.forEach { order ->
                                val selected = order.id == selectedOrderId
                                Card(
                                    modifier = Modifier.fillMaxWidth()
                                        .border(if (selected) 2.dp else 1.dp, if (selected) OrdersGold else Color(0x334F5968), RoundedCornerShape(9.dp))
                                        .onFocusChanged { if (it.isFocused) selectedOrderId = order.id }
                                        .focusable()
                                        .clickable { selectedOrderId = order.id },
                                    colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF302817) else Color(0xFF111821)),
                                    shape = RoundedCornerShape(9.dp)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                Text("طلب", color = OrdersGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Spacer(Modifier.width(4.dp))
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                    Text("#${order.number}", color = OrdersGold, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                                                }
                                            }
                                            Text(orderStatusLabel(order.status), color = orderStatusColor(order.status), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(order.customerName.ifBlank { "عميل" }, color = OrdersText, fontSize = 12.sp, maxLines = 1)
                                        Text("${order.fulfillmentType}  •  ${formatOrderAmount(order.total)}", color = OrdersText.copy(alpha = 0.78f), fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(0.60f).fillMaxHeight()
                        .background(OrdersPanel, RoundedCornerShape(9.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedOrder == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (orders.isEmpty()) "ستظهر تفاصيل الطلب هنا عند وصول طلب جديد."
                                else "اختر طلباً من القائمة لعرض تفاصيله.",
                                color = OrdersText,
                                fontSize = 16.sp
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text("تفاصيل الطلب", color = OrdersGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                                    Spacer(Modifier.width(6.dp))
                                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                        Text("#${selectedOrder.number}", color = OrdersGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                Text(selectedOrder.createdAt, color = OrdersText.copy(alpha = 0.7f), fontSize = 11.sp)
                            }
                            Text(orderStatusLabel(selectedOrder.status), color = orderStatusColor(selectedOrder.status), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OrderDetailLine("اسم الزبون", selectedOrder.customerName.ifBlank { "غير متوفر" })
                        OrderDetailLine("رقم الهاتف", selectedOrder.customerPhone.ifBlank { "غير متوفر" })
                        OrderDetailLine("نوع الطلب", selectedOrder.fulfillmentType.ifBlank { "غير محدد" })
                        val deliveryAddress = selectedOrder.deliveryAddress.trim().takeUnless {
                            it.isBlank() || it.equals("null", ignoreCase = true) || it.equals("undefined", ignoreCase = true)
                        }
                        if (deliveryAddress != null) {
                            OrderDetailLine("عنوان التوصيل", deliveryAddress)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                            OrderDetailPill("طريقة الدفع", paymentMethodLabel(selectedOrder.paymentMethod), Modifier.weight(1f))
                            OrderDetailPill("حالة الدفع", paymentStatusLabel(selectedOrder.paymentStatus), Modifier.weight(1f))
                        }
                        Text("المنتجات المطلوبة", color = OrdersGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (selectedItems.isEmpty()) {
                            Text("لا توجد تفاصيل منتجات محفوظة لهذا الطلب.", color = OrdersText, fontSize = 12.sp)
                        } else {
                            selectedItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .background(Color(0xFF0D1219), RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (item.imageUrl.startsWith("https://")) {
                                        Box(
                                            modifier = Modifier.size(76.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(Color(0xFF202A35))
                                        ) {
                                            RoyalTVRemoteImage(imageUrl = item.imageUrl, modifier = Modifier.fillMaxSize())
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier.size(76.dp).background(Color(0xFF202A35), RoundedCornerShape(7.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = OrdersGold, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(item.name, color = OrdersText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("${formatOrderAmount(item.unitPrice)} × ${item.quantity}", color = OrdersText.copy(alpha = 0.78f), fontSize = 11.sp)
                                        Text("مجموع المنتج: ${formatOrderAmount(item.total)}", color = OrdersGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF302817), RoundedCornerShape(8.dp)).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الإجمالي", color = OrdersText, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(formatOrderAmount(selectedOrder.total), color = OrdersGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text("تُحدّث حالة الطلب من تطبيق الملكي، وتنعكس هنا تلقائياً.", color = OrdersText.copy(alpha = 0.68f), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrdersCountCard(title: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(Color(0xFF151C25), RoundedCornerShape(7.dp))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(count.toString(), color = color, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        Text(title, color = OrdersText, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun OrderDetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = OrdersGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = OrdersText, fontSize = 13.sp)
    }
}

@Composable
private fun OrderDetailPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(Color(0xFF0D1219), RoundedCornerShape(7.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, color = OrdersGold, fontSize = 10.sp)
        Text(value, color = OrdersText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatOrderAmount(value: Double): String =
    java.text.DecimalFormat("#,##0.##", java.text.DecimalFormatSymbols(Locale("ar"))).format(value)

private fun paymentMethodLabel(value: String): String = when (value.lowercase()) {
    "cash" -> "نقداً"
    "card" -> "بطاقة"
    "transfer" -> "تحويل"
    else -> value.ifBlank { "غير محدد" }
}

private fun paymentStatusLabel(value: String): String = when (value.lowercase()) {
    "paid" -> "مدفوع"
    "unpaid" -> "غير مدفوع"
    "refunded" -> "مسترد"
    else -> value.ifBlank { "غير محدد" }
}

private fun orderStatusColor(status: String): Color = when (status.lowercase()) {
    "new" -> Color(0xFF50C878)
    "preparing" -> OrdersGold
    "ready" -> Color(0xFF8CCBFF)
    "completed" -> Color(0xFFB7C5D8)
    "cancelled" -> Color(0xFFFF8A80)
    "archived" -> Color(0xFF9AA4B2)
    else -> OrdersText
}

private fun orderStatusLabel(status: String): String = when (status.lowercase()) {
    "new" -> "جديد"
    "preparing" -> "قيد التجهيز"
    "ready" -> "جاهز للاستلام"
    "completed" -> "مكتمل"
    "cancelled" -> "ملغي"
    "archived" -> "مؤرشف"
    else -> status
}
