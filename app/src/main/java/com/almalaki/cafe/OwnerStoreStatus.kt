package com.almalaki.cafe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private fun readStoreAcceptsOrders(accessToken: String, restaurantId: String): Boolean {
    require(accessToken.isNotBlank()) { "جلسة المالك غير متوفرة." }
    require(restaurantId.matches(Regex("^[0-9a-fA-F-]{36}$"))) { "معرّف المتجر غير صالح." }
    val url = URL("${ADMIN_SUPABASE_URL}/rest/v1/restaurants?select=accepts_orders&id=eq.$restaurantId")
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Accept", "application/json")
        val code = connection.responseCode
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر تحميل حالة استقبال الطلبات (HTTP $code).")
        val rows = JSONArray(body)
        if (rows.length() != 1) throw Exception("لم يتم العثور على متجر واحد مطابق لحسابك.")
        return rows.getJSONObject(0).optBoolean("accepts_orders", true)
    } finally {
        connection.disconnect()
    }
}

private fun writeStoreAcceptsOrders(accessToken: String, restaurantId: String, acceptsOrders: Boolean) {
    require(accessToken.isNotBlank()) { "جلسة المالك غير متوفرة." }
    require(restaurantId.matches(Regex("^[0-9a-fA-F-]{36}$"))) { "معرّف المتجر غير صالح." }
    val url = URL("${ADMIN_SUPABASE_URL}/rest/v1/restaurants?id=eq.$restaurantId")
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "PATCH"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.doOutput = true
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Prefer", "return=representation")
        connection.outputStream.use {
            it.write(JSONObject().put("accepts_orders", acceptsOrders).toString().toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر تغيير حالة المتجر (HTTP $code): ${body.take(180)}")
        val rows = JSONArray(body)
        if (rows.length() != 1 || rows.getJSONObject(0).optBoolean("accepts_orders", !acceptsOrders) != acceptsOrders) {
            throw Exception("لم يؤكد الخادم حفظ حالة استقبال الطلبات.")
        }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun OwnerStoreStatusScreen(
    accessToken: String,
    restaurantId: String,
    restaurantName: String,
    modifier: Modifier = Modifier
) {
    var acceptsOrders by remember(restaurantId) { mutableStateOf<Boolean?>(null) }
    var loading by remember(restaurantId) { mutableStateOf(false) }
    var saving by remember(restaurantId) { mutableStateOf(false) }
    var error by remember(restaurantId) { mutableStateOf("") }
    var notice by remember(restaurantId) { mutableStateOf("") }

    LaunchedEffect(accessToken, restaurantId) {
        if (restaurantId.isBlank()) return@LaunchedEffect
        loading = true
        error = ""
        try {
            acceptsOrders = withContext(Dispatchers.IO) {
                readStoreAcceptsOrders(accessToken, restaurantId)
            }
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل حالة المتجر."
        } finally {
            loading = false
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AdminPanel)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("حالة استقبال الطلبات", color = AdminGold, fontSize = 21.sp)
                Text(restaurantName, color = AdminCream, fontSize = 15.sp)
                when {
                    loading -> CircularProgressIndicator(color = AdminGold)
                    acceptsOrders == true -> Text("المتجر مفتوح ويستقبل طلبات جديدة.", color = AdminCream)
                    acceptsOrders == false -> Text("المتجر مغلق مؤقتاً. لن يتم قبول طلبات جديدة.", color = AdminCream)
                    else -> Text("تعذر التحقق من الحالة الحالية.", color = AdminCream)
                }
                if (acceptsOrders != null) {
                    Switch(
                        checked = acceptsOrders == true,
                        enabled = !saving && !loading,
                        onCheckedChange = { newValue ->
                            if (!saving) {
                                saving = true
                                error = ""
                                notice = ""
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            writeStoreAcceptsOrders(accessToken, restaurantId, newValue)
                                        }
                                        acceptsOrders = newValue
                                        notice = if (newValue) "تم فتح المتجر واستقبال الطلبات." else "تم إغلاق استقبال الطلبات."
                                    } catch (e: Exception) {
                                        error = e.message ?: "تعذر حفظ الحالة."
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        }
                    )
                }
                if (saving) CircularProgressIndicator(color = AdminGold)
                if (notice.isNotBlank()) Text(notice, color = AdminGold)
                if (error.isNotBlank()) Text(error, color = AdminGold)
                Button(
                    onClick = {
                        if (acceptsOrders != null && !saving) {
                            saving = true
                            error = ""
                            notice = ""
                            kotlinx.coroutines.MainScope().launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        writeStoreAcceptsOrders(accessToken, restaurantId, acceptsOrders == false)
                                    }
                                    acceptsOrders = acceptsOrders == false
                                    notice = if (acceptsOrders == true) "تم فتح المتجر واستقبال الطلبات." else "تم إغلاق استقبال الطلبات."
                                } catch (e: Exception) {
                                    error = e.message ?: "تعذر حفظ الحالة."
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    },
                    enabled = acceptsOrders != null && !saving && !loading,
                    colors = ButtonDefaults.buttonColors(containerColor = AdminGold, contentColor = AdminBlack)
                ) {
                    Text(if (acceptsOrders == true) "إغلاق استقبال الطلبات" else "فتح استقبال الطلبات")
                }
            }
        }
    }
}
