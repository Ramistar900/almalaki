package com.almalaki.royaltv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun RoyalTVOrdersPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(RoyalTVStoreLicense.savedCode(context)) }
    var active by remember { mutableStateOf(code.isNotBlank()) }
    var restaurantName by remember { mutableStateOf(RoyalTVStoreLicense.restaurantName(context)) }
    var orders by remember { mutableStateOf<List<RoyalTVOrder>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(active) {
        if (active) {
            while (true) {
                try {
                    val loaded = withContext(Dispatchers.IO) {
                        RoyalTVStoreLicense.loadOrders(context)
                    }
                    orders = loaded
                    message = ""
                    restaurantName = RoyalTVStoreLicense.restaurantName(context)

                } catch (error: Exception) {
                    message = error.message ?: "تعذر تحديث بيانات المتجر."
                    if (message.contains("تم إلغاء ربط", ignoreCase = true) ||
                        message.contains("revoked", ignoreCase = true) ||
                        message.contains("HTTP 403", ignoreCase = true)) {
                        RoyalTVStoreLicense.clear(context)
                        code = ""
                        active = false
                        restaurantName = ""
                        orders = emptyList()
                    }
                }
                delay(15000L)
            }
        }
    }

    if (!active) {
        Card(
            modifier = modifier,
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xEE101B20))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("يرجى الربط مع المتجر", color = Color(0xFFD4AF37), fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text("أدخل رمز المتجر الذي يظهر في أعلى قسم المالك داخل تطبيق الملكي.", color = Color.White, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(100) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("رمز المتجر") }
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        busy = true
                        message = "جارٍ التحقق من الرمز..."
                        scope.launch {
                            try {
                                restaurantName = withContext(Dispatchers.IO) {
                                    RoyalTVStoreLicense.activate(context, code)
                                }
                                active = true
                                message = "تم تفعيل طلبات متجر $restaurantName."
                            } catch (error: Exception) {
                                message = error.message ?: "تعذر تفعيل قسم الطلبات."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && code.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                ) { Text(if (busy) "جارٍ التفعيل..." else "ربط ROYAL TV بالمتجر") }
                if (message.isNotBlank()) Text(message, color = Color(0xFFFFC1A8), fontSize = 11.sp)
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize().background(Color(0xEE101B20), RoundedCornerShape(18.dp)).padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("طلبات ${restaurantName.ifBlank { "المتجر" }}", color = Color(0xFFD4AF37), fontSize = 16.sp)
                Text("${orders.size}", color = Color.White, fontSize = 13.sp)
            }
            if (message.isNotBlank()) Text(message, color = Color(0xFFFFC1A8), fontSize = 10.sp)
            if (orders.isEmpty() && message.isBlank()) Text("لا توجد طلبات جديدة حالياً", color = Color.White, fontSize = 12.sp)
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(orders, key = { it.id }) { order ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2B30))) {
                        Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("طلب ${order.number}", color = Color(0xFFD4AF37), fontSize = 12.sp)
                                Text(orderStatusLabel(order.status), color = Color(0xFF9BE0B5), fontSize = 11.sp)
                            }
                            Text(order.customer, color = Color.White, fontSize = 12.sp)
                            if (order.phone.isNotBlank()) Text(order.phone, color = Color.LightGray, fontSize = 10.sp)
                            if (order.items.isNotEmpty()) Text(order.items.joinToString(" • "), color = Color.White, fontSize = 10.sp)
                            Text("${order.total} • ${order.fulfillment}", color = Color(0xFFD4AF37), fontSize = 11.sp)
                            if (order.address.isNotBlank()) Text(order.address, color = Color.LightGray, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun orderStatusLabel(status: String): String = when (status.lowercase()) {
    "new" -> "جديد"
    "preparing" -> "قيد التحضير"
    "ready" -> "جاهز"
    "completed" -> "مكتمل"
    "cancelled", "canceled" -> "ملغي"
    else -> status.ifBlank { "جديد" }
}
