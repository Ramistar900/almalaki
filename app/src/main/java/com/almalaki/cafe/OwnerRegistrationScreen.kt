package com.almalaki.cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val OwnerGold = Color(0xFFD4AF37)
private val OwnerCream = Color(0xFFF5F0E5)
private val OwnerSurface = Color(0xFF121212)
private val OwnerGoldLine = Color(0x80D4AF37)

@Composable
private fun ownerFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = OwnerCream,
    unfocusedTextColor = OwnerCream,
    disabledTextColor = OwnerCream.copy(alpha = 0.5f),
    focusedContainerColor = OwnerSurface,
    unfocusedContainerColor = OwnerSurface,
    disabledContainerColor = OwnerSurface.copy(alpha = 0.6f),
    cursorColor = OwnerGold,
    focusedBorderColor = OwnerGold,
    unfocusedBorderColor = OwnerGoldLine,
    disabledBorderColor = OwnerGoldLine.copy(alpha = 0.3f),
    focusedLabelColor = OwnerGold,
    unfocusedLabelColor = OwnerCream.copy(alpha = 0.75f),
    disabledLabelColor = OwnerCream.copy(alpha = 0.4f)
)

@Composable
fun OwnerRegistrationScreen(
    onBack: () -> Unit,
    onActivated: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var restaurantName by remember { mutableStateOf("") }
    var activationCode by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("أدخل بيانات المالك ورمز التفعيل الصادر من المطوّر. لا يلزم تأكيد البريد الإلكتروني.") }
    var busy by remember { mutableStateOf(false) }
    var signupRequested by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .fillMaxHeight()
            .background(Color(0xFF050505))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Royal Store",
            color = OwnerGold,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .width(56.dp)
                .height(2.dp)
                .background(OwnerGold)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "إنشاء حساب مالك",
            color = OwnerCream,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "يتطلب إنشاء حساب مالك رمز تفعيل يصدره المطوّر الملكي. لا يمكن تحويل حساب الزبون إلى مالك دون رمز صالح.",
            color = OwnerCream.copy(alpha = 0.8f),
            fontSize = 13.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = restaurantName,
            onValueChange = { restaurantName = it.take(100) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("اسم المتجر أو المقهى") },
            singleLine = true,
            enabled = !busy,
            colors = ownerFieldColors()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("البريد الإلكتروني") },
            singleLine = true,
            enabled = !busy,
            colors = ownerFieldColors()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("كلمة المرور — 8 أحرف على الأقل") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            enabled = !busy,
            colors = ownerFieldColors()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = activationCode,
            onValueChange = { activationCode = it.take(100) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("رمز تفعيل المالك") },
            singleLine = true,
            enabled = !busy,
            colors = ownerFieldColors()
        )
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = "جارٍ إنشاء حساب المصادقة..."
                    try {
                        OwnerSupabaseAuth.register(email.trim(), password)
                        if (OwnerSupabaseAuth.accessTokenOrNull().isNullOrBlank()) {
                            OwnerSupabaseAuth.signIn(email.trim(), password)
                        }
                        signupRequested = true
                        message = "تم إنشاء الحساب دون الحاجة إلى تأكيد البريد. أدخل رمز المالك واضغط تفعيل الحساب."
                    } catch (error: Exception) {
                        message = error.message ?: "تعذر إنشاء الحساب."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && email.contains("@") && password.length >= 8,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(27.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OwnerGold,
                contentColor = Color.Black,
                disabledContainerColor = OwnerGold.copy(alpha = 0.35f),
                disabledContentColor = Color.Black.copy(alpha = 0.5f)
            )
        ) {
            Text(if (busy) "جارٍ إنشاء الحساب..." else "إنشاء حساب المالك")
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = "جارٍ التحقق من الحساب ورمز التفعيل..."
                    try {
                        val currentEmail = OwnerSupabaseAuth.currentEmail().orEmpty()
                        var accessToken = if (currentEmail.equals(email.trim(), ignoreCase = true)) {
                            OwnerSupabaseAuth.accessTokenOrNull()
                        } else {
                            null
                        }
                        if (accessToken.isNullOrBlank()) {
                            OwnerSupabaseAuth.signIn(email.trim(), password)
                            accessToken = OwnerSupabaseAuth.accessTokenOrNull()
                        }
                        val validAccessToken = accessToken?.takeIf { it.isNotBlank() }
                            ?: throw Exception("لم نحصل على جلسة صالحة. تحقق من إعداد المصادقة ثم أعد تسجيل الدخول.")
                        activateOwnerAccount(
                            accessToken = validAccessToken,
                            code = activationCode,
                            restaurantName = restaurantName
                        )
                        message = "تم تفعيل حساب المالك وإنشاء المتجر بنجاح."
                        onActivated(validAccessToken)
                    } catch (error: Exception) {
                        message = error.message ?: "تعذر تفعيل حساب المالك."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && restaurantName.trim().length >= 2 &&
                email.contains("@") && password.length >= 8 && activationCode.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(27.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OwnerGold,
                contentColor = Color.Black,
                disabledContainerColor = OwnerGold.copy(alpha = 0.35f),
                disabledContentColor = Color.Black.copy(alpha = 0.5f)
            )
        ) {
            Text(if (busy) "جارٍ التحقق والتفعيل..." else "تفعيل حساب المالك")
        }

        if (signupRequested) {
            Text(
                "تم إنشاء الحساب. استخدم زر تفعيل الحساب بعد التأكد من إدخال رمز المالك واسم المتجر.",
                color = OwnerGold,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            message,
            color = OwnerGold,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OwnerGoldLine, RoundedCornerShape(14.dp))
                .background(OwnerSurface, RoundedCornerShape(14.dp))
                .padding(14.dp)
        )
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onBack, enabled = !busy) {
            Text("العودة إلى دخول المالك", color = OwnerGold)
        }
    }
}

private suspend fun activateOwnerAccount(
    accessToken: String,
    code: String,
    restaurantName: String
) {
    withContext(Dispatchers.IO) {
        require(accessToken.isNotBlank()) { "جلسة تسجيل الدخول غير متوفرة." }
        require(code.isNotBlank()) { "أدخل رمز تفعيل المالك." }
        require(restaurantName.trim().length in 2..100) { "اسم المتجر يجب أن يتراوح بين حرفين و100 حرف." }

        val connection = URL(
            "${RoyalSupabaseAuth.PROJECT_URL}/functions/v1/owner-activation"
        ).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", RoyalSupabaseAuth.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")

            val body = JSONObject()
                .put("action", "redeem")
                .put("code", code.trim())
                .put("restaurant_name", restaurantName.trim())
                .toString()
            connection.outputStream.use {
                it.write(body.toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode
            val response = (
                if (status in 200..299) connection.inputStream else connection.errorStream
            )?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val error = runCatching {
                    JSONObject(response).optString("error")
                }.getOrNull().orEmpty()
                throw Exception(
                    when {
                        error.contains("Confirm your email") -> "إعداد تأكيد البريد ما زال مفعّلاً في Supabase؛ يجب تعطيله حتى يعمل التسجيل دون رسالة Gmail."
                        error.contains("Invalid or inactive") -> "رمز التفعيل غير صحيح أو موقوف أو سبق استخدامه."
                        error.contains("already has an active owner") -> "هذا الحساب مرتبط بالفعل بعضوية مالك نشطة."
                        else -> "تعذر تفعيل حساب المالك (HTTP $status)."
                    }
                )
            }
        } finally {
            connection.disconnect()
        }
    }
}
