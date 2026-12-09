package com.almalaki.cafe

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private enum class DeveloperSection {
    HOME,
    ISSUE_OWNER_CODE,
    ACTIVATION_HISTORY
}

private data class OwnerActivationRecord(
    val id: String,
    val prefix: String,
    val status: String,
    val note: String,
    val createdAt: String,
    val redeemedAt: String,
    val redeemedOwnerName: String
)

private fun requestOwnerActivation(
    accessToken: String,
    body: JSONObject
): JSONObject {
    val connection = URL(
        "${ADMIN_SUPABASE_URL}/functions/v1/owner-activation"
    ).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")
        connection.outputStream.use {
            it.write(body.toString().toByteArray(Charsets.UTF_8))
        }
        val status = connection.responseCode
        val response = (
            if (status in 200..299) connection.inputStream else connection.errorStream
        )?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val json = runCatching { JSONObject(response) }.getOrElse {
            throw Exception("استجابة خدمة تفعيل المالك غير مفهومة (HTTP $status).")
        }
        if (status !in 200..299) {
            throw Exception(
                when {
                    json.optString("error").contains("Developer administrator") ->
                        "هذه الصفحة متاحة لحساب المطوّر المعتمد فقط."
                    else -> json.optString("error").ifBlank {
                        "تعذر تنفيذ العملية (HTTP $status)."
                    }
                }
            )
        }
        return json
    } finally {
        connection.disconnect()
    }
}

private fun parseOwnerActivations(json: JSONObject): List<OwnerActivationRecord> {
    val rows = json.optJSONArray("activations") ?: JSONArray()
    return buildList {
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: continue
            add(
                OwnerActivationRecord(
                    id = item.optString("id"),
                    prefix = item.optString("code_prefix"),
                    status = item.optString("status"),
                    note = item.optString("note"),
                    createdAt = item.optString("created_at"),
                    redeemedAt = item.optString("redeemed_at"),
                    redeemedOwnerName = item.optString("redeemed_owner_name")
                )
            )
        }
    }
}

@Composable
fun DeveloperAdminScreen(
    accessToken: String,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var section by remember { mutableStateOf(DeveloperSection.HOME) }
    var ownerName by remember { mutableStateOf("") }
    var latestCode by remember { mutableStateOf("") }
    var records by remember { mutableStateOf<List<OwnerActivationRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var issuing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("تم التحقق من صلاحية المطوّر من الخادم.") }
    var isError by remember { mutableStateOf(false) }

    fun loadActivations() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    requestOwnerActivation(
                        accessToken,
                        JSONObject().put("action", "list")
                    )
                }
                records = parseOwnerActivations(result)
                message = "تم تحديث سجل رموز المالك."
                isError = false
            } catch (error: Exception) {
                message = error.message ?: "تعذر تحميل سجل الرموز."
                isError = true
            } finally {
                loading = false
            }
        }
    }

    fun updateActivation(id: String, status: String) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    requestOwnerActivation(
                        accessToken,
                        JSONObject()
                            .put("action", "set_status")
                            .put("id", id)
                            .put("status", status)
                    )
                }
                message = when (status) {
                    "paused" -> "تم إيقاف الرمز مؤقتاً."
                    "active" -> "تمت إعادة تفعيل الرمز."
                    else -> "تم إلغاء الرمز."
                }
                isError = false
                loadActivations()
            } catch (error: Exception) {
                message = error.message ?: "تعذر تحديث حالة الرمز."
                isError = true
            }
        }
    }

    LaunchedEffect(accessToken) {
        loadActivations()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ROYAL • مركز المطوّر", color = AdminGold, fontSize = 23.sp)
                Text("إدارة مستقلة عن لوحة مالك المتجر", color = AdminCream, fontSize = 12.sp)
            }
            TextButton(onClick = onLogout) {
                Text("خروج", color = AdminGold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DeveloperNavigationButton(
                title = "الرئيسية",
                selected = section == DeveloperSection.HOME,
                modifier = Modifier.weight(1f)
            ) { section = DeveloperSection.HOME }
            DeveloperNavigationButton(
                title = "إصدار رمز",
                selected = section == DeveloperSection.ISSUE_OWNER_CODE,
                modifier = Modifier.weight(1f)
            ) { section = DeveloperSection.ISSUE_OWNER_CODE }
            DeveloperNavigationButton(
                title = "سجل الرموز",
                selected = section == DeveloperSection.ACTIVATION_HISTORY,
                modifier = Modifier.weight(1f)
            ) {
                section = DeveloperSection.ACTIVATION_HISTORY
                loadActivations()
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AdminPanel),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                message,
                color = if (isError) Color(0xFFFF8A80) else AdminGold,
                modifier = Modifier.padding(12.dp),
                fontSize = 12.sp
            )
        }

        when (section) {
            DeveloperSection.HOME -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("لوحة المطوّر", color = AdminCream, fontSize = 20.sp)
                        Text(
                            "هذه مساحة إدارة خاصة بحساب المطوّر فقط. لا تظهر فيها أقسام المنتجات والطلبات وإعدادات المالك.",
                            color = AdminCream,
                            fontSize = 13.sp
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DeveloperStatCard(
                                "كل الرموز",
                                records.size.toString(),
                                Modifier.weight(1f)
                            )
                            DeveloperStatCard(
                                "نشطة",
                                records.count { it.status == "active" }.toString(),
                                Modifier.weight(1f)
                            )
                            DeveloperStatCard(
                                "مستخدمة",
                                records.count { it.status == "redeemed" }.toString(),
                                Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        DeveloperActionCard(
                            title = "إنشاء مالك جديد",
                            description = "إصدار رمز تفعيل آمن لمرة واحدة لحساب مالك جديد.",
                            action = "إصدار رمز تفعيل"
                        ) { section = DeveloperSection.ISSUE_OWNER_CODE }
                    }
                    item {
                        DeveloperActionCard(
                            title = "إدارة الرموز",
                            description = "مراجعة الرموز السابقة وإيقافها أو إلغاؤها.",
                            action = "فتح سجل الرموز"
                        ) {
                            section = DeveloperSection.ACTIVATION_HISTORY
                            loadActivations()
                        }
                    }
                    item {
                        DeveloperContactSettings(accessToken = accessToken)
                    }
                }
            }

            DeveloperSection.ISSUE_OWNER_CODE -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("إصدار رمز مالك جديد", color = AdminGold, fontSize = 20.sp)
                    Text(
                        "أدخل اسم المالك أو المتجر لتوثيق الرمز في السجل. لا يمكن إصدار الرمز إلا من حساب المطوّر.",
                        color = AdminCream,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it.take(120) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("اسم المالك أو المتجر") },
                        singleLine = true,
                        enabled = !issuing
                    ,
                        colors = royalOutlinedTextFieldColors()
                    )
                    Button(
                        onClick = {
                            if (ownerName.trim().length !in 2..120) {
                                message = "اكتب اسماً من حرفين إلى 120 حرفاً."
                                isError = true
                            } else {
                                issuing = true
                                latestCode = ""
                                scope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            requestOwnerActivation(
                                                accessToken,
                                                JSONObject()
                                                    .put("action", "issue")
                                                    .put("owner_name", ownerName.trim())
                                            )
                                        }
                                        latestCode = result.optString("code")
                                        if (latestCode.isBlank()) {
                                            throw Exception("لم تُرجع الخدمة رمز التفعيل.")
                                        }
                                        message = "تم إصدار الرمز. انسخه الآن؛ لن يظهر كاملاً مرة أخرى."
                                        isError = false
                                        loadActivations()
                                    } catch (error: Exception) {
                                        message = error.message ?: "تعذر إصدار رمز المالك."
                                        isError = true
                                    } finally {
                                        issuing = false
                                    }
                                }
                            }
                        },
                        enabled = !issuing && ownerName.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AdminGold,
                            contentColor = AdminBlack
                        )
                    ) {
                        if (issuing) {
                            CircularProgressIndicator(
                                modifier = Modifier.width(20.dp),
                                color = AdminBlack,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (issuing) "جارٍ الإصدار..." else "إصدار رمز تفعيل")
                    }
                    if (latestCode.isNotBlank()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF202018))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("رمز المالك — يظهر مرة واحدة", color = AdminGold)
                                Text(
                                    latestCode,
                                    color = AdminCream,
                                    fontSize = 17.sp
                                )
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(latestCode))
                                        message = "تم نسخ الرمز."
                                        isError = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("نسخ الرمز")
                                }
                                Text(
                                    "أرسله إلى المالك بشكل خاص. الرمز مستقل عن رمز ربط الزبائن ويُستخدم مرة واحدة.",
                                    color = AdminCream,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            DeveloperSection.ACTIVATION_HISTORY -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("سجل رموز المالك", color = AdminGold, fontSize = 20.sp,
                            modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = ::loadActivations, enabled = !loading) {
                            Text(if (loading) "..." else "تحديث")
                        }
                    }
                    if (loading && records.isEmpty()) {
                        CircularProgressIndicator(color = AdminGold)
                    } else if (records.isEmpty()) {
                        Text("لا توجد رموز مسجلة حتى الآن.", color = AdminCream)
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(records, key = { it.id }) { record ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = AdminPanel)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(record.note.ifBlank { "مالك جديد" },
                                            color = AdminGold, fontSize = 16.sp)
                                        Text("الرمز: ${record.prefix}••••", color = AdminCream)
                                        Text("الحالة: ${activationStatusLabel(record.status)}",
                                            color = activationStatusColor(record.status))
                                        if (record.redeemedOwnerName.isNotBlank() &&
                                            record.redeemedOwnerName != "null") {
                                            Text("الحساب المستخدم: ${record.redeemedOwnerName}",
                                                color = AdminCream, fontSize = 12.sp)
                                        }
                                        if (record.createdAt.isNotBlank()) {
                                            Text("تاريخ الإصدار: ${record.createdAt.take(10)}",
                                                color = AdminCream, fontSize = 11.sp)
                                        }
                                        if (record.status != "redeemed" && record.status != "revoked") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (record.status == "active") {
                                                    OutlinedButton(
                                                        onClick = { updateActivation(record.id, "paused") },
                                                        modifier = Modifier.weight(1f)
                                                    ) { Text("إيقاف مؤقت") }
                                                } else if (record.status == "paused") {
                                                    OutlinedButton(
                                                        onClick = { updateActivation(record.id, "active") },
                                                        modifier = Modifier.weight(1f)
                                                    ) { Text("إعادة التفعيل") }
                                                }
                                                OutlinedButton(
                                                    onClick = { updateActivation(record.id, "revoked") },
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("إلغاء الرمز") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeveloperNavigationButton(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) AdminGold else AdminPanel,
            contentColor = if (selected) AdminBlack else AdminCream
        )
    ) {
        Text(title, fontSize = 11.sp)
    }
}

@Composable
private fun DeveloperStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = AdminPanel)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, color = AdminCream, fontSize = 11.sp)
            Text(value, color = AdminGold, fontSize = 22.sp)
        }
    }
}

@Composable
private fun DeveloperActionCard(
    title: String,
    description: String,
    action: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AdminPanel)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = AdminGold, fontSize = 17.sp)
            Text(description, color = AdminCream, fontSize = 12.sp)
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(action, color = AdminGold)
            }
        }
    }
}

private fun activationStatusLabel(status: String): String = when (status) {
    "active" -> "نشط"
    "paused" -> "موقوف مؤقتاً"
    "redeemed" -> "تم استخدامه"
    "revoked" -> "ملغى"
    else -> status
}

private fun activationStatusColor(status: String): Color = when (status) {
    "active" -> Color(0xFF7DE0A8)
    "paused" -> Color(0xFFFFD180)
    "redeemed" -> Color(0xFF90CAF9)
    "revoked" -> Color(0xFFFF8A80)
    else -> AdminCream
}
