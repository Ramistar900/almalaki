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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
internal fun OwnerStoreLicenseCard(accessToken: String, restaurantId: String, restaurantName: String) {
    val clipboard = LocalClipboardManager.current
    var code by remember(restaurantId) { mutableStateOf("") }
    var message by remember(restaurantId) { mutableStateOf("جارٍ تحميل رمز المتجر...") }
    LaunchedEffect(accessToken, restaurantId) {
        code = ""
        message = "جارٍ تحميل رمز المتجر..."
        try {
            val result = withContext(Dispatchers.IO) {
                requestOwnerLicense(accessToken, JSONObject().put("action", "get_code").put("restaurant_id", restaurantId))
            }
            code = result.optString("code")
            message = if (code.isNotBlank()) "هذا الرمز دائم لهذا المتجر ويمكن نسخه في أي وقت." else "لم يصل رمز المتجر."
        } catch (error: Exception) { message = error.message ?: "تعذر تحميل رمز المتجر." }
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF171717))) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("رمز المتجر", color = Color(0xFFD4AF37), fontSize = 19.sp)
            Text(restaurantName, color = Color(0xFFF5F0E5), fontSize = 13.sp)
            OutlinedTextField(
                value = code,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                readOnly = true,
                singleLine = true,
                label = { Text("رمز المالك الدائم", color = Color.White) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF16BFC0),
                    unfocusedContainerColor = Color(0xFF16BFC0),
                    focusedBorderColor = Color(0xFFD4AF37),
                    unfocusedBorderColor = Color(0xFFD4AF37),
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.White
                ),
                trailingIcon = {
                    Button(onClick = { clipboard.setText(AnnotatedString(code)) }, enabled = code.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)) { Text("نسخ") }
                }
            )
            Text("يربط هذا الرمز جهاز Royal TV واحداً بالمتجر. ترخيص حساب المالك في تطبيق الملكي يسمح بجهاز نشط واحد في كل مرة، ولا ينتقل إلى جهاز جديد إلا بعد تعطيل الجهاز السابق.", color = Color(0xFFF5F0E5), fontSize = 12.sp, lineHeight = 18.sp)
            Text(message, color = if (code.isNotBlank()) Color(0xFF72C89A) else Color(0xFFD4AF37), fontSize = 11.sp)
        }
    }
}
