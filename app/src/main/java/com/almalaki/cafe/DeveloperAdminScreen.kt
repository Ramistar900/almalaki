package com.almalaki.cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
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
    val redeemedOwnerName: String,
    val code: String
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
                    redeemedOwnerName = item.optString("redeemed_owner_name"),
                    code = item.optString("code").takeUnless { it.isBlank() || it == "null" }.orEmpty()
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
    var pendingDeleteRecord by remember { mutableStateOf<OwnerActivationRecord?>(null) }
    var pendingRevokeRecord by remember { mutableStateOf<OwnerActivationRecord?>(null) }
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

    fun deleteActivation(id: String) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    requestOwnerActivation(accessToken, JSONObject().put("action", "delete").put("id", id))
                }
                records = records.filterNot { it.id == id }
                message = "تم حذف الرمز غير المستخدم نهائياً."
                isError = false
            } catch (error: Exception) {
                message = error.message ?: "تعذر حذف الرمز."
                isError = true
            }
        }
    }

    fun issueCode() {
        if (ownerName.trim().length !in 2..120) {
            message = "اكتب اسماً من حرفين إلى 120 حرفاً."
            isError = true
            return
        }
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
                message = "تم إصدار الرمز وحفظه مشفّراً؛ يمكنك نسخه مجدداً من سجل الرموز ما دام غير مستخدم."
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

    fun copyText(text: String, done: String) {
        clipboard.setText(AnnotatedString(text))
        message = done
        isError = false
    }

    LaunchedEffect(accessToken) {
        loadActivations()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DevBg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DevHeader(onLogout = onLogout)

        DevTabs(
            section = section,
            onSelect = { target ->
                section = target
                if (target == DeveloperSection.ACTIVATION_HISTORY) loadActivations()
            }
        )

        DevStatusBanner(message = message, isError = isError)

        when (section) {
            DeveloperSection.HOME -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DevStatTile(
                                title = "كل الرموز",
                                value = records.size.toString(),
                                icon = DevIconKind.LEDGER,
                                modifier = Modifier.weight(1f)
                            )
                            DevStatTile(
                                title = "نشطة",
                                value = records.count { it.status == "active" }.toString(),
                                icon = DevIconKind.CHECK,
                                modifier = Modifier.weight(1f)
                            )
                            DevStatTile(
                                title = "مستخدمة",
                                value = records.count { it.status == "redeemed" }.toString(),
                                icon = DevIconKind.USERS,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        DevSectionTitle(
                            title = "إدارة المالكين",
                            subtitle = "إصدار الرموز ومتابعتها"
                        )
                    }
                    item {
                        DevActionRow(
                            icon = DevIconKind.KEY,
                            title = "إصدار رمز مالك",
                            subtitle = "رمز تفعيل آمن لمرة واحدة لحساب مالك جديد"
                        ) { section = DeveloperSection.ISSUE_OWNER_CODE }
                    }
                    item {
                        DevActionRow(
                            icon = DevIconKind.LEDGER,
                            title = "سجل الرموز",
                            subtitle = "مراجعة الرموز وإيقافها أو إلغاؤها ونسخها"
                        ) {
                            section = DeveloperSection.ACTIVATION_HISTORY
                            loadActivations()
                        }
                    }
                    item {
                        DevSectionTitle(
                            title = "إعدادات التطبيق",
                            subtitle = "بيانات التواصل الظاهرة لجميع المستخدمين"
                        )
                    }
                    item {
                        DeveloperContactSettings(accessToken = accessToken)
                    }
                }
            }

            DeveloperSection.ISSUE_OWNER_CODE -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DevSectionTitle(
                        title = "إصدار رمز مالك جديد",
                        subtitle = "أدخل اسم المالك أو المتجر لتوثيق الرمز في السجل. لا يمكن إصدار الرمز إلا من حساب المطوّر."
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(DevCard)
                            .border(1.dp, DevLine, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it.take(120) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("اسم المالك أو المتجر") },
                            singleLine = true,
                            enabled = !issuing,
                            colors = royalOutlinedTextFieldColors()
                        )
                        Button(
                            onClick = ::issueCode,
                            enabled = !issuing && ownerName.trim().length >= 2,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DevGold,
                                contentColor = DevBg,
                                disabledContainerColor = DevCardRaised,
                                disabledContentColor = DevMuted
                            )
                        ) {
                            if (issuing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = DevBg,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                DevIcon(DevIconKind.KEY, DevBg, Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (issuing) "جارٍ الإصدار..." else "إصدار رمز تفعيل",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (latestCode.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(DevCard)
                                .border(1.dp, DevGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DevIcon(DevIconKind.KEY, DevGold, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "رمز المالك — يظهر مرة واحدة",
                                    color = DevGold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DevBg)
                                    .border(1.dp, DevGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    latestCode,
                                    color = DevCream,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            DevOutlineButton(
                                label = "نسخ الرمز",
                                icon = DevIconKind.COPY,
                                modifier = Modifier.fillMaxWidth()
                            ) { copyText(latestCode, "تم نسخ الرمز.") }
                            Text(
                                "أرسله إلى المالك بشكل خاص. الرمز مستقل عن رمز ربط الزبائن ويُستخدم مرة واحدة.",
                                color = DevMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            DeveloperSection.ACTIVATION_HISTORY -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DevSectionTitle(
                            title = "سجل الرموز",
                            subtitle = "انسخ الرمز المعروض من أي بطاقة، ثم أدِر حالته",
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(DevCard)
                                .border(1.dp, DevLine, RoundedCornerShape(12.dp))
                                .clickable(enabled = !loading, onClick = ::loadActivations),
                            contentAlignment = Alignment.Center
                        ) {
                            if (loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = DevGold,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                DevIcon(DevIconKind.REFRESH, DevGold, Modifier.size(18.dp))
                            }
                        }
                    }

                    if (loading && records.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = DevGold)
                        }
                    } else if (records.isEmpty()) {
                        Text("لا توجد رموز مسجلة حتى الآن.", color = DevMuted, fontSize = 13.sp)
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(records, key = { it.id }) { record ->
                                DevCodeCard(
                                    record = record,
                                    onCopy = { code -> copyText(code, "تم نسخ رمز المالك كاملاً.") },
                                    onStatus = { status -> if (status == "revoked") pendingRevokeRecord = record else updateActivation(record.id, status) },
                                    onDelete = { pendingDeleteRecord = record }
                                )
                            }
                        }
                    }
                }
            }
        }
        pendingRevokeRecord?.let { record ->
            AlertDialog(
                onDismissRequest = { pendingRevokeRecord = null },
                title = { Text("تأكيد إلغاء الرمز") },
                text = { Text("سيصبح رمز " + record.note.ifBlank { "المالك" } + " غير صالح نهائياً، ولن يمكن إعادة تفعيله. يمكنك حذف سجله لاحقاً ما دام غير مستخدم.") },
                confirmButton = {
                    TextButton(onClick = {
                        pendingRevokeRecord = null
                        updateActivation(record.id, "revoked")
                    }) { Text("إلغاء الرمز نهائياً") }
                },
                dismissButton = { TextButton(onClick = { pendingRevokeRecord = null }) { Text("تراجع") } }
            )
        }
        pendingDeleteRecord?.let { record ->
            AlertDialog(
                onDismissRequest = { pendingDeleteRecord = null },
                title = { Text("تأكيد حذف الرمز") },
                text = { Text("سيُحذف رمز " + record.note.ifBlank { "المالك" } + " نهائياً من السجل. لا يمكن حذف رمز سبق استخدامه، ولن تتأثر بيانات المتجر.") },
                confirmButton = {
                    TextButton(onClick = {
                        pendingDeleteRecord = null
                        deleteActivation(record.id)
                    }) { Text("حذف نهائياً") }
                },
                dismissButton = { TextButton(onClick = { pendingDeleteRecord = null }) { Text("تراجع") } }
            )
        }
    }
}

@Composable
private fun DevHeader(onLogout: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF115E59))))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                DevIcon(DevIconKind.KEY, Color.White, Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("مركز المطوّر", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("إدارة التطبيق والرموز", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(onClick = onLogout)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DevIcon(DevIconKind.LOGOUT, Color.White, Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("خروج", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DevTabs(section: DeveloperSection, onSelect: (DeveloperSection) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DevCard)
            .border(1.dp, DevLine, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DevTab("الرئيسية", DevIconKind.HOME, section == DeveloperSection.HOME, Modifier.weight(1f)) {
            onSelect(DeveloperSection.HOME)
        }
        DevTab("إصدار رمز", DevIconKind.KEY, section == DeveloperSection.ISSUE_OWNER_CODE, Modifier.weight(1f)) {
            onSelect(DeveloperSection.ISSUE_OWNER_CODE)
        }
        DevTab("سجل الرموز", DevIconKind.LEDGER, section == DeveloperSection.ACTIVATION_HISTORY, Modifier.weight(1f)) {
            onSelect(DeveloperSection.ACTIVATION_HISTORY)
        }
    }
}

@Composable
private fun DevTab(
    title: String,
    icon: DevIconKind,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) DevGold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DevIcon(icon, if (selected) DevBg else DevMuted, Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            title,
            color = if (selected) DevBg else DevCream,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun DevStatusBanner(message: String, isError: Boolean) {
    val tint = if (isError) DevRed else DevGreen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DevCard)
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DevIcon(if (isError) DevIconKind.ALERT else DevIconKind.CHECK, tint, Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(message, color = DevCream, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DevStatTile(
    title: String,
    value: String,
    icon: DevIconKind,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DevCard)
            .border(1.dp, DevLine, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(DevAccentSoft),
            contentAlignment = Alignment.Center
        ) {
            DevIcon(icon, DevGold, Modifier.size(18.dp))
        }
        Text(value, color = DevCream, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(title, color = DevMuted, fontSize = 12.sp)
    }
}

@Composable
private fun DevSectionTitle(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(title, color = DevCream, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = DevMuted, fontSize = 12.sp)
    }
}

@Composable
private fun DevActionRow(
    icon: DevIconKind,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DevCard)
            .border(1.dp, DevLine, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(DevAccentSoft),
            contentAlignment = Alignment.Center
        ) {
            DevIcon(icon, DevGold, Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = DevCream, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = DevMuted, fontSize = 12.sp)
        }
        DevIcon(DevIconKind.CHEVRON, DevMuted, Modifier.size(16.dp))
    }
}

@Composable
private fun DevOutlineButton(
    label: String,
    icon: DevIconKind,
    tint: Color = DevGold,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DevIcon(icon, tint, Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DevStatusPill(label: String, color: Color) {
    Text(
        label,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun DevCodeCard(
    record: OwnerActivationRecord,
    onCopy: (String) -> Unit,
    onStatus: (String) -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DevCard)
            .border(1.dp, DevLine, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    record.note.ifBlank { "مالك جديد" },
                    color = DevGold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                if (record.createdAt.isNotBlank()) {
                    Text(
                        "أُصدر في ${record.createdAt.take(10)}",
                        color = DevMuted,
                        fontSize = 11.sp
                    )
                }
            }
            DevStatusPill(
                label = activationStatusLabel(record.status),
                color = activationStatusColor(record.status)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(DevBg)
                .border(1.dp, DevLine, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DevIcon(DevIconKind.KEY, DevMuted, Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "${record.prefix}••••",
                color = DevCream,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (record.code.isNotBlank() && record.status in listOf("active", "paused")) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(DevCardRaised)
                        .clickable(onClick = { onCopy(record.code) })
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DevIcon(DevIconKind.COPY, DevGold, Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("نسخ كاملاً", color = DevGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (record.status in listOf("active", "paused") && record.code.isBlank()) {
            Text("هذا رمز قديم لم تُحفظ نسخته القابلة للاسترجاع؛ لا يمكن نسخ الرمز الكامل.", color = DevAmber, fontSize = 11.sp)
        }

        if (record.redeemedOwnerName.isNotBlank() && record.redeemedOwnerName != "null") {
            Text(
                "الحساب المستخدم: ${record.redeemedOwnerName}",
                color = DevCream,
                fontSize = 12.sp
            )
        }

        if (record.status != "redeemed") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (record.status == "active") {
                    DevOutlineButton(
                        label = "إلغاء التفعيل",
                        icon = DevIconKind.PAUSE,
                        tint = DevAmber,
                        modifier = Modifier.weight(1f)
                    ) { onStatus("paused") }
                } else if (record.status == "paused") {
                    DevOutlineButton(
                        label = "تفعيل",
                        icon = DevIconKind.PLAY,
                        tint = DevGreen,
                        modifier = Modifier.weight(1f)
                    ) { onStatus("active") }
                }
                if (record.status != "revoked") {
                    DevOutlineButton(
                        label = "إلغاء الرمز",
                        icon = DevIconKind.BAN,
                        tint = DevRed,
                        modifier = Modifier.weight(1f)
                    ) { onStatus("revoked") }
                }
                DevOutlineButton(
                    label = "حذف",
                    icon = DevIconKind.BAN,
                    tint = DevRed,
                    modifier = Modifier.weight(1f)
                ) { onDelete() }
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
    "active" -> DevGreen
    "paused" -> DevAmber
    "redeemed" -> DevBlue
    "revoked" -> DevRed
    else -> DevCream
}
