package com.almalaki.cafe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OwnerRoyalTVDevicesScreen(
    accessToken: String,
    restaurantId: String,
    restaurantName: String,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var devices by remember(restaurantId) { mutableStateOf<List<OwnerRoyalTVDevice>>(emptyList()) }
    var loading by remember(restaurantId) { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var message by remember(restaurantId) { mutableStateOf("جارٍ تحميل الأجهزة المرتبطة...") }
    var selectedDevice by remember { mutableStateOf<OwnerRoyalTVDevice?>(null) }

    fun refresh() {
        if (restaurantId.isBlank() || working) return
        loading = true
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    loadOwnerRoyalTVDevices(accessToken, restaurantId)
                }
                devices = loaded
                message = if (loaded.isEmpty()) "لا يوجد تلفاز مرتبط بهذا المتجر حالياً." else ""
            } catch (error: Exception) {
                message = error.message ?: "تعذر تحميل أجهزة ROYAL TV."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(accessToken, restaurantId) { refresh() }

    selectedDevice?.let { device ->
        AlertDialog(
            onDismissRequest = { if (!working) selectedDevice = null },
            title = { Text("إلغاء ربط التلفاز") },
            text = {
                Text("سيُمنع هذا الجهاز من الوصول إلى المتجر فوراً، ويمكنك بعد ذلك ربط تلفاز بديل. هل تريد المتابعة؟")
            },
            confirmButton = {
                TextButton(
                    enabled = !working,
                    onClick = {
                        working = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    revokeOwnerRoyalTVDevice(accessToken, restaurantId, device.deviceId)
                                }
                                selectedDevice = null
                                working = false
                                message = "تم إلغاء ربط التلفاز. يمكنك الآن تفعيل تلفاز بديل."
                                refresh()
                            } catch (error: Exception) {
                                message = error.message ?: "تعذر إلغاء الربط."
                            } finally {
                                working = false
                            }
                        }
                    }
                ) { Text(if (working) "جارٍ التنفيذ..." else "إلغاء الربط", color = Color(0xFFB3261E)) }
            },
            dismissButton = {
                TextButton(onClick = { selectedDevice = null }, enabled = !working) { Text("تراجع") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("إدارة أجهزة ROYAL TV", color = AdminGold, fontSize = 22.sp)
                Text(restaurantName, color = AdminCream, fontSize = 14.sp)
                Text("يسمح لكل متجر بتلفاز واحد فقط. إلغاء الربط يمنع الجهاز القديم من استخدام الرمز مرة أخرى.", color = AdminCream, fontSize = 12.sp)
                Button(
                    onClick = { refresh() },
                    enabled = !loading && !working,
                    colors = ButtonDefaults.buttonColors(containerColor = AdminGold, contentColor = AdminBlack)
                ) { Text(if (loading) "جارٍ التحديث..." else "تحديث الأجهزة") }
            }
        }
        if (devices.isNotEmpty()) {
            items(devices, key = { it.deviceId }) { device ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = AdminPanel)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(device.label, color = AdminCream, fontSize = 16.sp)
                            Text(
                                if (device.status == "active") "مرتبط" else "ملغى",
                                color = if (device.status == "active") Color(0xFF72C89A) else Color.LightGray,
                                fontSize = 12.sp
                            )
                        }
                        Text("معرّف الجهاز: ${device.deviceId}", color = AdminCream, fontSize = 10.sp)
                        Text("آخر اتصال: ${device.lastSeenAt.ifBlank { "غير متاح" }}", color = AdminCream, fontSize = 11.sp)
                        if (device.status == "active") {
                            Button(
                                onClick = { selectedDevice = device },
                                enabled = !working,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B2929), contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("إلغاء ربط هذا التلفاز") }
                        }
                    }
                }
            }
        }
        if (message.isNotBlank()) {
            item { Text(message, color = if (message.startsWith("تم")) Color(0xFF72C89A) else AdminGold, fontSize = 13.sp) }
        }
    }
}
