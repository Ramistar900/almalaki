package com.almalaki.royaltv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    onClose: () -> Unit,
    onUpdateOrderStatus: suspend (Long, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("online") }
    var tableNumber by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var localOrders by remember { mutableStateOf<List<RoyalTVLocalOrder>>(emptyList()) }
    var localAlertsEnabled by remember { mutableStateOf(RoyalTVLocalOrderBus.isLocalAlertsEnabled(context)) }
    var internetAlertsEnabled by remember { mutableStateOf(RoyalTVLocalOrderBus.isInternetAlertsEnabled(context)) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var updatingOrderId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            localOrders = withContext(Dispatchers.IO) {
                RoyalTVLocalOrderBus.getOrders(context)
            }
            delay(2_000L)
        }
    }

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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { selectedTab = "online" }) {
                Icon(Icons.Outlined.ShoppingBag, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("طلبات الإنترنت")
            }
            Button(onClick = { selectedTab = "local" }) {
                Icon(Icons.Outlined.Storefront, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("طلبات المحل")
            }
            Button(onClick = { selectedTab = "screens" }) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("الإشعارات")
            }
        }
        when (selectedTab) {
            "online" -> {
                Text("طلبات الشراء من تطبيق الملكي", color = OrdersText, fontWeight = FontWeight.Bold)
                if (syncError != null) Text(syncError, color = Color(0xFFFF8A80))
                val orders = snapshot?.orders.orEmpty()
                if (orders.isEmpty()) Text("لا توجد طلبات إلكترونية حالياً.", color = OrdersText)
                actionMessage?.let { Text(it, color = OrdersGold, fontSize = 12.sp) }
                orders.forEach { order ->
                    val items = snapshot?.orderItems.orEmpty().filter { it.orderId == order.id }
                    Card(colors = CardDefaults.cardColors(containerColor = OrdersPanel), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("طلب #${order.number}", color = OrdersGold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(orderStatusLabel(order.status), color = OrdersText)
                            }
                            Text(listOf(order.customerName, order.fulfillmentType).filter { it.isNotBlank() }.joinToString(" • "), color = OrdersText)
                            if (order.customerPhone.isNotBlank()) Text("حساب العميل / الهاتف: ${order.customerPhone}", color = OrdersText, fontSize = 12.sp)
                            items.forEach { item -> Text("• ${item.name} × ${item.quantity}", color = OrdersText) }
                            Text("الإجمالي: ${String.format(Locale.US, "%.2f", order.total)}", color = OrdersGold)
                            Text("الدفع: ${order.paymentStatus}", color = OrdersText, fontSize = 12.sp)
                            Text("وقت الطلب: ${order.createdAt}", color = OrdersText, fontSize = 11.sp)
                            val nextStatus = when (order.status.lowercase()) {
                                "new" -> "preparing"
                                "preparing" -> "ready"
                                "ready" -> "completed"
                                else -> null
                            }
                            if (nextStatus != null) {
                                TextButton(
                                    enabled = updatingOrderId != order.id,
                                    onClick = {
                                        scope.launch {
                                            updatingOrderId = order.id
                                            runCatching { onUpdateOrderStatus(order.id, nextStatus) }
                                                .onSuccess {
                                                    actionMessage = "تم تحديث الطلب #${order.number}."
                                                }
                                                .onFailure {
                                                    actionMessage = it.message ?: "تعذر تحديث حالة الطلب."
                                                }
                                            updatingOrderId = null
                                        }
                                    }
                                ) {
                                    Text(
                                        when (nextStatus) {
                                            "preparing" -> "بدء التحضير"
                                            "ready" -> "تحديد الطلب جاهز"
                                            else -> "تأكيد التسليم"
                                        },
                                        color = OrdersGold
                                    )
                                }
                            }
                        }
                    }
                }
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
fun RoyalTVOrdersEntryPanel(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    var lastOkAt by remember { mutableStateOf(0L) }
    Column(
        modifier = modifier
            .background(Color(0xFF17151C), RoundedCornerShape(9.dp))
            .border(1.dp, Color(0x66D4AF37), RoundedCornerShape(9.dp))
            .padding(8.dp)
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
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.ShoppingBag, contentDescription = "الطلبات", tint = OrdersGold, modifier = Modifier.height(30.dp))
        Text("الطلبات", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        Text("انقر مرتين لفتح إدارة الطلبات", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
    }
}


private fun orderStatusLabel(status: String): String = when (status.lowercase()) {
    "new" -> "جديد"
    "preparing" -> "قيد التحضير"
    "ready" -> "جاهز للاستلام"
    "completed" -> "مكتمل"
    "cancelled" -> "ملغي"
    "archived" -> "مؤرشف"
    else -> status
}
