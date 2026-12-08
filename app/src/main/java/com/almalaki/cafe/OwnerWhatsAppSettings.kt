package com.almalaki.cafe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private fun ownerWhatsAppRequest(
    accessToken: String,
    method: String,
    path: String,
    body: String? = null
): String {
    val connection = URL("${RoyalSupabaseAuth.PROJECT_URL}$path")
        .openConnection() as HttpURLConnection
    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", RoyalSupabaseAuth.PUBLISHABLE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Accept", "application/json")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val detail = runCatching {
                JSONObject(response).optString("message").ifBlank { JSONObject(response).optString("msg") }
            }.getOrDefault("")
            throw Exception(detail.ifBlank { "تعذر حفظ رقم واتساب (HTTP $code)." })
        }
        return response
    } finally {
        connection.disconnect()
    }
}

private fun loadOwnerWhatsAppPhone(accessToken: String, restaurantId: String): String {
    val rows = JSONArray(
        ownerWhatsAppRequest(
            accessToken,
            "GET",
            "/rest/v1/restaurants?select=whatsapp_phone&id=eq.$restaurantId"
        )
    )
    return if (rows.length() == 0) "" else rows.optJSONObject(0)?.optString("whatsapp_phone").orEmpty()
}

private fun saveOwnerWhatsAppPhone(accessToken: String, restaurantId: String, phone: String) {
    val digits = phone.filter(Char::isDigit)
    if (digits.isNotEmpty() && (digits.length !in 8..15 || digits.startsWith("0"))) {
        throw Exception("أدخل الرقم بالصيغة الدولية، من 8 إلى 15 رقماً مع رمز الدولة.")
    }
    val body = JSONObject()
        .put("p_restaurant_id", restaurantId)
        .put("p_phone", if (digits.isBlank()) JSONObject.NULL else digits)
        .toString()
    ownerWhatsAppRequest(
        accessToken,
        "POST",
        "/rest/v1/rpc/set_restaurant_whatsapp_phone",
        body
    )
}

@Composable
fun OwnerWhatsAppSettings(
    accessToken: String,
    restaurantId: String
) {
    var phone by remember(restaurantId) { mutableStateOf("") }
    var loading by remember(restaurantId) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember(restaurantId) { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(accessToken, restaurantId) {
        if (restaurantId.isBlank()) return@LaunchedEffect
        loading = true
        message = ""
        try {
            phone = withContext(Dispatchers.IO) {
                loadOwnerWhatsAppPhone(accessToken, restaurantId)
            }
        } catch (error: Exception) {
            message = error.message ?: "تعذر تحميل رقم واتساب."
        } finally {
            loading = false
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AdminPanel)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("تواصل الزبائن عبر واتساب", color = AdminGold, fontSize = 18.sp)
            Text(
                "أضف رقم واتساب الخاص بمتجرك مع رمز الدولة. سيظهر للزبائن داخل «حسابي» فقط، ولن يُستخدم رقم المطوّر.",
                color = AdminCream,
                fontSize = 12.sp
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading && !saving && restaurantId.isNotBlank(),
                label = { Text("رقم واتساب مع رمز الدولة") },
                placeholder = { Text("مثال: 905xxxxxxxxx") },
                singleLine = true
            ,
                colors = royalOutlinedTextFieldColors()
            )
            Button(
                onClick = {
                    saving = true
                    message = ""
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                saveOwnerWhatsAppPhone(accessToken, restaurantId, phone)
                            }
                            phone = phone.filter(Char::isDigit)
                            message = if (phone.isBlank()) {
                                "تم حذف رقم واتساب من هذا المتجر."
                            } else {
                                "تم حفظ رقم واتساب لهذا المتجر بنجاح."
                            }
                        } catch (error: Exception) {
                            message = error.message ?: "تعذر حفظ الرقم."
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = restaurantId.isNotBlank() && !loading && !saving
            ) {
                Text(if (saving) "جارٍ الحفظ..." else "حفظ رقم واتساب")
            }
            if (message.isNotBlank()) {
                Text(message, color = if (message.startsWith("تم")) Color(0xFF65C18C) else AdminGold, fontSize = 12.sp)
            }
            if (loading) Text("جارٍ تحميل الرقم...", color = AdminCream, fontSize = 12.sp)
        }
    }
}
