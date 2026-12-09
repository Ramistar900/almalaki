package com.almalaki.cafe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DEVELOPER_CONTACT_SETTING = "developerContactEmail"

private fun requestAlmalakiRemoteSettings(
    method: String,
    accessToken: String? = null,
    body: JSONObject? = null
): String {
    val query = if (method == "POST") {
        "?on_conflict=app_key&select=settings"
    } else {
        "?app_key=eq.almalaki&select=settings"
    }
    val url = URL("$ADMIN_SUPABASE_URL/rest/v1/app_remote_settings$query")
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Accept", "application/json")
        if (accessToken != null) {
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
        }
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty(
                "Prefer",
                if (method == "POST") {
                    "resolution=merge-duplicates,return=representation"
                } else {
                    "return=representation"
                }
            )
            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
        }
        val status = connection.responseCode
        val response = (
            if (status in 200..299) connection.inputStream else connection.errorStream
        )?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            throw IllegalStateException("تعذر الوصول إلى إعدادات التواصل (HTTP $status).")
        }
        return response
    } finally {
        connection.disconnect()
    }
}

private fun parseAlmalakiRemoteSettings(response: String): JSONObject {
    val rows = JSONArray(response)
    return rows.optJSONObject(0)?.optJSONObject("settings") ?: JSONObject()
}

suspend fun fetchDeveloperContactEmail(): String? = withContext(Dispatchers.IO) {
    val response = requestAlmalakiRemoteSettings("GET")
    parseAlmalakiRemoteSettings(response)
        .optString(DEVELOPER_CONTACT_SETTING)
        .trim()
        .takeIf { it.isNotBlank() && it != "null" }
}

private fun isValidDeveloperEmail(value: String): Boolean =
    Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(value)

suspend fun saveDeveloperContactEmail(
    accessToken: String,
    email: String
): Unit = withContext(Dispatchers.IO) {
    val normalized = email.trim()
    require(isValidDeveloperEmail(normalized)) {
        "أدخل عنوان بريد إلكتروني صحيحاً."
    }

    val currentResponse = requestAlmalakiRemoteSettings("GET", accessToken)
    val currentSettings = parseAlmalakiRemoteSettings(currentResponse)
    currentSettings.put(DEVELOPER_CONTACT_SETTING, normalized)

    val updateBody = JSONObject()
        .put("app_key", "almalaki")
        .put("settings", currentSettings)
        .put(
            "updated_at",
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())
        )

    val response = requestAlmalakiRemoteSettings("POST", accessToken, updateBody)
    if (response.isBlank() || response == "[]") {
        throw IllegalStateException("لم يتم حفظ البريد؛ تحقق من صلاحية حساب المطوّر.")
    }
}

@Composable
fun DeveloperContactSettings(accessToken: String) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("جارٍ تحميل بريد التواصل...") }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(accessToken) {
        loading = true
        try {
            email = fetchDeveloperContactEmail().orEmpty()
            message = if (email.isBlank()) {
                "لم يتم تحديد بريد تواصل بعد. أضف Gmail عند إنشائه."
            } else {
                "هذا البريد يظهر لجميع مستخدمي التطبيق في خيار التواصل."
            }
            isError = false
        } catch (error: Exception) {
            message = error.message ?: "تعذر تحميل بريد التواصل."
            isError = true
        } finally {
            loading = false
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AdminPanel),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                "بريد التواصل مع المطوّر",
                color = AdminGold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "أضف عنوان Gmail أو غيّره لاحقاً. سيصل إليه زر «تواصل مع المطوّر» لدى جميع المستخدمين دون تحديث التطبيق.",
                color = AdminCream,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it.take(254) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("عنوان Gmail للتواصل") },
                placeholder = { Text("example@gmail.com") },
                singleLine = true,
                enabled = !loading && !saving
            ,
                colors = royalOutlinedTextFieldColors()
            )
            Button(
                onClick = {
                    saving = true
                    scope.launch {
                        try {
                            saveDeveloperContactEmail(accessToken, email)
                            email = email.trim()
                            message = "تم حفظ بريد التواصل وتحديثه للمستخدمين."
                            isError = false
                        } catch (error: Exception) {
                            message = error.message ?: "تعذر حفظ بريد التواصل."
                            isError = true
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !loading && !saving && email.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AdminGold,
                    contentColor = AdminBlack
                )
            ) {
                if (loading || saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 8.dp),
                        color = AdminBlack,
                        strokeWidth = 2.dp
                    )
                }
                Text(if (saving) "جارٍ الحفظ..." else "حفظ بريد التواصل")
            }
            Text(
                message,
                color = if (isError) Color(0xFFFF8A80) else AdminCream,
                fontSize = 11.sp
            )
        }
    }
}
