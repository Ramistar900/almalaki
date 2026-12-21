package com.almalaki.cafe

import com.almalaki.cafe.R
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val LOGIN_SUPABASE_URL =
    "https://duvxxskgdmgrtaleedqu.supabase.co"

private const val LOGIN_SUPABASE_KEY =
    "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"

private const val PASSWORD_RESET_REDIRECT_URL = "com.almalaki://reset-password"

@Composable
fun LoginScreen(
    developerOnly: Boolean = false,
    onSuccess: (String) -> Unit,
    onBack: () -> Unit,
    onRegisterOwner: () -> Unit = {}
) {
    val context = LocalContext.current

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    var showReset by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetLoading by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var transferEmail by remember { mutableStateOf("") }
    var transferPassword by remember { mutableStateOf("") }
    var transferCode by remember { mutableStateOf("") }
    var transferLoading by remember { mutableStateOf(false) }
    var transferToken by remember { mutableStateOf("") }
    var transferDevices by remember { mutableStateOf<List<String>>(emptyList()) }
    var transferMessage by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050505)),
        contentAlignment = Alignment.Center
    ) {
        if (showReset) {
            PasswordResetContent(
                email = resetEmail,
                onEmailChange = { resetEmail = it },
                message = message,
                loading = resetLoading,
                onSendReset = {
                    if (resetEmail.isBlank()) {
                        message = "أدخل البريد الإلكتروني."
                        return@PasswordResetContent
                    }

                    resetLoading = true
                    message = ""

                    Thread {
                        try {
                            sendPasswordResetEmail(resetEmail.trim())

                            AppSounds.passwordChanged(context)

                            message =
                                "تم إرسال رابط استعادة كلمة المرور إلى بريدك الإلكتروني 📧"
                        } catch (e: Exception) {
                            message =
                                e.message ?: "تعذر إرسال رابط الاستعادة."
                        } finally {
                            resetLoading = false
                        }
                    }.start()
                },
                onBack = {
                    showReset = false
                    message = ""
                }
            )
        } else if (showTransfer && !developerOnly) {
            OwnerDeviceTransferContent(
                email = transferEmail,
                onEmailChange = { transferEmail = it },
                password = transferPassword,
                onPasswordChange = { transferPassword = it },
                activationCode = transferCode,
                onActivationCodeChange = { transferCode = it },
                devices = transferDevices,
                message = transferMessage,
                loading = transferLoading,
                canDeactivate = transferToken.isNotBlank() && transferDevices.isNotEmpty(),
                onFindOldDevice = {
                    if (!transferEmail.contains("@") || transferPassword.isBlank() || transferCode.isBlank()) {
                        transferMessage = "أدخل Gmail وكلمة المرور ورمز المالك الأصلي."
                    } else {
                        transferLoading = true
                        transferMessage = "جارٍ التحقق من الحساب ورمز المالك..."
                        Thread {
                            try {
                                val token = loginOwner(context, transferEmail.trim(), transferPassword)
                                val result = requestOwnerLicense(
                                    token,
                                    JSONObject().put("action", "owner_transfer_devices").put("code", transferCode.trim())
                                )
                                val rows = result.optJSONArray("devices") ?: org.json.JSONArray()
                                val labels = (0 until rows.length()).map { index ->
                                    val row = rows.getJSONObject(index)
                                    row.optString("device_label").ifBlank { "جهاز المالك القديم" }
                                }.distinct()
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    transferToken = token
                                    transferDevices = labels
                                    transferMessage = "تم التحقق بنجاح. يجب تعطيل الجهاز القديم قبل تفعيل هذا الجهاز."
                                    transferLoading = false
                                }
                            } catch (error: Exception) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    transferToken = ""
                                    transferDevices = emptyList()
                                    transferMessage = error.message ?: "تعذر التحقق من بيانات النقل."
                                    transferLoading = false
                                }
                            }
                        }.start()
                    }
                },
                onDeactivateOldAndContinue = {
                    if (transferToken.isBlank() || transferDevices.isEmpty()) {
                        transferMessage = "يجب التحقق من الجهاز القديم أولاً."
                    } else {
                        transferLoading = true
                        transferMessage = "جارٍ تعطيل الجهاز القديم وتفعيل الجديد بشكل آمن..."
                        Thread {
                            try {
                                val deviceId = RoyalDeviceIdentity.getOrCreate(context)
                                val deviceLabel = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
                                    .filter { it.isNotBlank() }.distinct().joinToString(" ").take(80)
                                    .ifBlank { "Android app" }
                                requestOwnerLicense(
                                    transferToken,
                                    JSONObject()
                                        .put("action", "owner_transfer_device")
                                        .put("code", transferCode.trim())
                                        .put("device_id", deviceId)
                                        .put("device_label", deviceLabel)
                                )
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    transferLoading = false
                                    transferMessage = "تم تعطيل الجهاز القديم وتفعيل الجهاز الجديد."
                                    onSuccess(transferToken)
                                }
                            } catch (error: Exception) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    transferLoading = false
                                    transferMessage = error.message ?: "فشل النقل؛ لم يتم تفعيل الجهاز الجديد."
                                }
                            }
                        }.start()
                    }
                },
                onBack = {
                    showTransfer = false
                    transferToken = ""
                    transferDevices = emptyList()
                    transferMessage = ""
                }
            )
        } else {
            LoginContent(
                email = email,
                password = password,
                onEmailChange = {
                    email = it
                    message = ""
                },
                onPasswordChange = {
                    password = it
                    message = ""
                },
                message = message,
                loading = loading,
                developerOnly = developerOnly,
                onLogin = {
                    if (email.isBlank()) {
                        message = "أدخل البريد الإلكتروني."
                        return@LoginContent
                    }

                    if (password.isBlank()) {
                        message = "أدخل كلمة المرور."
                        return@LoginContent
                    }

                    loading = true
                    message = ""

                    Thread {
                        try {
                            val accessToken = loginOwner(
                                context = context,
                                email = email.trim(),
                                password = password
                            )

                            if (developerOnly) {
                                verifyDeveloperAccount(accessToken)
                            } else {
                                registerAlmalakiLicenseDevice(context, accessToken)
                            }
                            onSuccess(accessToken)
                        } catch (e: Exception) {
                            AppSounds.wrongPassword(context)

                            message =
                                e.message ?: "تعذر تسجيل الدخول."
                        } finally {
                            loading = false
                        }
                    }.start()
                },
                onForgotPassword = {
                    resetEmail = email
                    message = ""
                    showReset = true
                },
                onTransferAccount = {
                    transferEmail = email
                    transferPassword = ""
                    transferCode = ""
                    transferToken = ""
                    transferDevices = emptyList()
                    transferMessage = ""
                    showTransfer = true
                },
                onRegisterOwner = onRegisterOwner,
                onBack = onBack
            )
        }
    }
}

@Composable
private fun LoginContent(
    email: String,
    password: String,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    message: String,
    loading: Boolean,
    developerOnly: Boolean,
    onLogin: () -> Unit,
    onForgotPassword: () -> Unit,
    onTransferAccount: () -> Unit,
    onRegisterOwner: () -> Unit,
    onBack: () -> Unit
) {
    OwnerLoginContent(
        email = email,
        password = password,
        onEmailChange = onEmailChange,
        onPasswordChange = onPasswordChange,
        message = message,
        loading = loading,
        onLogin = onLogin,
        onForgotPassword = onForgotPassword,
        onTransferAccount = onTransferAccount,
        onRegisterOwner = onRegisterOwner,
        onBack = onBack,
        developerMode = developerOnly
    )
    return

    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Royal Coffee",
            color = Color(0xFFD4AF37),
            fontSize = 32.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (developerOnly) "المطور الملكي 🔐" else "دخول المالك 👑",
            color = Color(0xFFF5F0E5),
            fontSize = 23.sp
        )

        Spacer(modifier = Modifier.height(28.dp))

        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text("البريد الإلكتروني")
            },
            singleLine = true,
            colors = royalOutlinedTextFieldColors()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text("كلمة المرور")
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            colors = royalOutlinedTextFieldColors()
        )

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onLogin,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFD4AF37),
                contentColor = Color.Black
            )
        ) {
            Text(
                text = if (loading) "جاري الدخول..." else "دخول"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!developerOnly) {
            TextButton(
                onClick = onRegisterOwner,
                enabled = !loading
            ) {
                Text(
                    text = "إنشاء حساب مالك برمز تفعيل",
                    color = Color(0xFFD4AF37)
                )
            }
        }

        TextButton(
            onClick = onForgotPassword,
            enabled = !loading
        ) {
            Text(
                text = "نسيت كلمة المرور؟",
                color = Color(0xFFD4AF37)
            )
        }

        if (!developerOnly) {
            TextButton(
                onClick = onTransferAccount,
                enabled = !loading
            ) {
                Text(
                    text = "نقل حسابي إلى جهاز جديد",
                    color = Color(0xFF35D6D0)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        TextButton(
            onClick = onBack,
            enabled = !loading
        ) {
            Text(
                text = "العودة",
                color = Color(0xFFF5F0E5)
            )
        }

        if (message.isNotBlank()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = message,
                color = Color(0xFFD4AF37),
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun PasswordResetContent(
    email: String,
    onEmailChange: (String) -> Unit,
    message: String,
    loading: Boolean,
    onSendReset: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Royal Coffee",
            color = Color(0xFFD4AF37),
            fontSize = 32.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "استعادة كلمة المرور 🔐",
            color = Color(0xFFF5F0E5),
            fontSize = 23.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "أدخل بريد المالك لإرسال رابط استعادة كلمة المرور.",
            color = Color(0xFFF5F0E5),
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text("البريد الإلكتروني")
            },
            singleLine = true,
            colors = royalOutlinedTextFieldColors()
        )

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onSendReset,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFD4AF37),
                contentColor = Color.Black
            )
        ) {
            Text(
                text = if (loading)
                    "جاري الإرسال..."
                else
                    "إرسال رابط الاستعادة"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onBack,
            enabled = !loading
        ) {
            Text(
                text = "العودة لتسجيل الدخول",
                color = Color(0xFFF5F0E5)
            )
        }

        if (message.isNotBlank()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = message,
                color = Color(0xFFD4AF37),
                fontSize = 14.sp
            )
        }
    }
}


private fun verifyDeveloperAccount(accessToken: String) {
    val connection = URL(
        "$LOGIN_SUPABASE_URL/rest/v1/rpc/is_dashboard_admin"
    ).openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("apikey", LOGIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")

        connection.outputStream.use {
            it.write("{}".toByteArray(Charsets.UTF_8))
        }

        val code = connection.responseCode
        val response = (
            if (code in 200..299) connection.inputStream else connection.errorStream
        )?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

        if (code !in 200..299) {
            throw Exception("تعذر التحقق من صلاحية المطوّر (HTTP $code).")
        }
        if (!response.trim().equals("true", ignoreCase = true)) {
            throw Exception("هذا الحساب غير مخوّل للدخول إلى قسم المطوّر الملكي.")
        }
    } finally {
        connection.disconnect()
    }
}

private fun ownerLoginErrorArabic(raw: String): String = when {
    raw.contains("Invalid login credentials", ignoreCase = true) ->
        "البريد الإلكتروني أو كلمة المرور غير صحيحة."
    raw.contains("Email not confirmed", ignoreCase = true) ->
        "لم يتم تأكيد البريد الإلكتروني بعد."
    raw.contains("rate limit", ignoreCase = true) || raw.contains("too many", ignoreCase = true) ->
        "محاولات كثيرة. انتظر قليلاً ثم أعد المحاولة."
    else -> raw.ifBlank { "بيانات الدخول غير صحيحة." }
}

private fun loginOwner(
    context: android.content.Context,
    email: String,
    password: String
): String {
    val url = URL(
        "$LOGIN_SUPABASE_URL/auth/v1/token?grant_type=password"
    )

    val connection =
        url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 10000
        connection.readTimeout = 15000

        connection.setRequestProperty(
            "apikey",
            LOGIN_SUPABASE_KEY
        )

        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        val body = JSONObject().apply {
            put("email", email)
            put("password", password)
        }.toString()

        connection.outputStream.use {
            it.write(
                body.toByteArray(Charsets.UTF_8)
            )
        }

        val code = connection.responseCode

        val response =
            if (code in 200..299) {
                connection.inputStream
                    .bufferedReader()
                    .readText()
            } else {
                connection.errorStream
                    ?.bufferedReader()
                    ?.readText()
                    ?: ""
            }

        if (code !in 200..299) {
            val error = try {
                JSONObject(response)
                    .optString(
                        "msg",
                        JSONObject(response)
                            .optString(
                                "error_description",
                                "بيانات الدخول غير صحيحة."
                            )
                    )
            } catch (_: Exception) {
                "بيانات الدخول غير صحيحة."
            }

            throw Exception(ownerLoginErrorArabic(error))
        }

        val json = JSONObject(response)

        val accessToken = json.optString("access_token")
            .ifBlank {
                throw Exception(
                    "لم يتم الحصول على جلسة تسجيل الدخول."
                )
            }

        // Register only the app-generated random installation ID after successful owner auth.
        // Failure to register the device must not block a valid owner login.
        runCatching {
            val userId = json.optJSONObject("user")?.optString("id").orEmpty()
            if (userId.isNotBlank()) {
                val deviceId = RoyalDeviceIdentity.getOrCreate(context)
                val deviceBody = JSONObject()
                    .put("user_id", userId)
                    .put("device_id", deviceId)
                    .put("device_label", "Android app")
                    .put("platform", "android")
                    .put(
                        "last_seen_at",
                        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
                            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                            .format(java.util.Date())
                    )
                    .toString()
                val deviceConnection = URL(
                    "$LOGIN_SUPABASE_URL/rest/v1/user_devices?on_conflict=user_id,device_id"
                ).openConnection() as HttpURLConnection
                try {
                    deviceConnection.requestMethod = "POST"
                    deviceConnection.doOutput = true
                    deviceConnection.connectTimeout = 10000
                    deviceConnection.readTimeout = 10000
                    deviceConnection.setRequestProperty("apikey", LOGIN_SUPABASE_KEY)
                    deviceConnection.setRequestProperty("Authorization", "Bearer $accessToken")
                    deviceConnection.setRequestProperty("Content-Type", "application/json")
                    deviceConnection.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
                    deviceConnection.outputStream.use {
                        it.write(deviceBody.toByteArray(Charsets.UTF_8))
                    }
                    if (deviceConnection.responseCode !in 200..299) {
                        throw Exception("Device registration failed")
                    }
                } finally {
                    deviceConnection.disconnect()
                }
            }
        }

        return accessToken
    } finally {
        connection.disconnect()
    }
}

private fun sendPasswordResetEmail(
    email: String
) {
    val redirectTo = java.net.URLEncoder.encode(
        PASSWORD_RESET_REDIRECT_URL,
        "UTF-8"
    )
    val url = URL(
        "$LOGIN_SUPABASE_URL/auth/v1/recover?redirect_to=$redirectTo"
    )

    val connection =
        url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 10000
        connection.readTimeout = 15000

        connection.setRequestProperty(
            "apikey",
            LOGIN_SUPABASE_KEY
        )

        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        val body = JSONObject().apply {
            put("email", email)
        }.toString()

        connection.outputStream.use {
            it.write(
                body.toByteArray(Charsets.UTF_8)
            )
        }

        val code = connection.responseCode

        if (code !in 200..299) {
            val response =
                connection.errorStream
                    ?.bufferedReader()
                    ?.readText()
                    ?: ""

            val error = try {
                JSONObject(response)
                    .optString(
                        "msg",
                        "تعذر إرسال رابط استعادة كلمة المرور."
                    )
            } catch (_: Exception) {
                "تعذر إرسال رابط استعادة كلمة المرور."
            }

            throw Exception(error)
        }
    } finally {
        connection.disconnect()
    }
}


@Composable
private fun OwnerDeviceTransferContent(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    activationCode: String,
    onActivationCodeChange: (String) -> Unit,
    devices: List<String>,
    message: String,
    loading: Boolean,
    canDeactivate: Boolean,
    onFindOldDevice: () -> Unit,
    onDeactivateOldAndContinue: () -> Unit,
    onBack: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }
    val canVerify = !loading && email.contains("@") && password.isNotBlank() && activationCode.isNotBlank()

    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Crown()
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Royal",
            color = LoginGold,
            fontSize = 34.sp,
            fontFamily = FontFamily.Serif
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "نقل حساب المالك إلى جهاز جديد",
            color = LoginInk,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        OwnerDecorLine()
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "أدخل بيانات حساب المالك ورمز التفعيل الأصلي الصادر من المطوّر. لن يعمل الجهاز الجديد قبل تعطيل الجهاز القديم.",
            color = LoginMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))

        OwnerLoginField(
            value = email,
            onValueChange = onEmailChange,
            placeholder = "البريد الإلكتروني للمالك",
            icon = { EnvelopeIcon() }
        )
        Spacer(modifier = Modifier.height(12.dp))
        OwnerLoginField(
            value = password,
            onValueChange = onPasswordChange,
            placeholder = "كلمة المرور",
            icon = { LockIcon() },
            isPassword = true,
            showPassword = showPassword,
            trailing = {
                Box(
                    modifier = Modifier.clickable { showPassword = !showPassword },
                    contentAlignment = Alignment.Center
                ) {
                    EyeIcon()
                }
            }
        )
        Spacer(modifier = Modifier.height(12.dp))
        OwnerLoginField(
            value = activationCode,
            onValueChange = onActivationCodeChange,
            placeholder = "رمز تفعيل المالك الأصلي",
            icon = { Text("🔑", fontSize = 18.sp) }
        )
        Spacer(modifier = Modifier.height(22.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = LoginGold,
                    spotColor = LoginGold
                )
                .clip(RoundedCornerShape(28.dp))
                .background(
                    if (canVerify) {
                        Brush.horizontalGradient(listOf(LoginGoldLight, LoginGold, Color(0xFFB8922A)))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFF3A3630), Color(0xFF3A3630)))
                    }
                )
                .clickable(enabled = canVerify, onClick = onFindOldDevice),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (loading) "جاري التحقق..." else "التحقق من الحساب والجهاز القديم",
                color = if (canVerify) Color(0xFF1A1A1A) else LoginMuted,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (devices.isNotEmpty()) {
            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF15130F))
                    .border(1.dp, LoginCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "الأجهزة القديمة التي سيتم تعطيلها",
                    color = LoginCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                devices.forEach { label ->
                    Text(text = "• $label", color = LoginInk, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.5.dp, Color(0xFFE5736B), RoundedCornerShape(26.dp))
                    .clickable(enabled = !loading && canDeactivate, onClick = onDeactivateOldAndContinue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (loading) "جاري تعطيل القديم..." else "تعطيل الجهاز القديم وتفعيل هذا الجهاز",
                    color = if (!loading && canDeactivate) Color(0xFFE5736B) else LoginMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (message.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                color = LoginGold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onBack, enabled = !loading) {
            Text("العودة إلى تسجيل الدخول", color = LoginInk)
        }
    }
}

private val LoginGold = Color(0xFFD4AF37)
private val LoginGoldLight = Color(0xFFF2D675)
private val LoginInk = Color(0xFFF5F0E5)
private val LoginMuted = Color(0xFF9A9486)
private val LoginCyan = Color(0xFF35D6D0)

@Composable
private fun OwnerLoginContent(
    email: String,
    password: String,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    message: String,
    loading: Boolean,
    onLogin: () -> Unit,
    onForgotPassword: () -> Unit,
    onTransferAccount: () -> Unit,
    onRegisterOwner: () -> Unit,
    onBack: () -> Unit,
    developerMode: Boolean = false
) {
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x30D4AF37), Color(0xFF12110E), Color(0xFF070706)),
                    radius = 1300f
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (developerMode) {
            Image(
                painter = painterResource(R.drawable.royal_customer_nav_developer_base),
                contentDescription = null,
                modifier = Modifier.size(84.dp)
            )
        } else {
            Crown()
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Royal",
            style = TextStyle(
                brush = Brush.verticalGradient(listOf(LoginGoldLight, LoginGold)),
                fontSize = 48.sp,
                fontFamily = FontFamily.Serif,
                letterSpacing = 1.sp
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OwnerDecorLine()
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (developerMode) "المطوّر الملكي" else "دخول المالك",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(12.dp))
            OwnerDecorLine()
        }

        Spacer(modifier = Modifier.height(36.dp))

        OwnerLoginField(
            value = email,
            onValueChange = onEmailChange,
            placeholder = "البريد الإلكتروني",
            icon = { EnvelopeIcon() }
        )

        Spacer(modifier = Modifier.height(16.dp))

        OwnerLoginField(
            value = password,
            onValueChange = onPasswordChange,
            placeholder = "كلمة المرور",
            icon = { LockIcon() },
            isPassword = true,
            showPassword = showPassword,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { showPassword = !showPassword },
                    contentAlignment = Alignment.Center
                ) {
                    EyeIcon()
                }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = LoginGold,
                    spotColor = LoginGold
                )
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(listOf(LoginGoldLight, LoginGold, Color(0xFFB8922A)))
                )
                .clickable(enabled = !loading, onClick = onLogin),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (loading) "جاري الدخول..." else "دخول",
                color = Color(0xFF1A1A1A),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (!developerMode) {
            TextButton(onClick = onRegisterOwner, enabled = !loading) {
                Text(text = "إنشاء حساب مالك برمز تفعيل", color = LoginGold, fontSize = 15.sp)
            }
        }

        TextButton(onClick = onForgotPassword, enabled = !loading) {
            Text(text = "نسيت كلمة المرور؟", color = LoginGold, fontSize = 15.sp)
        }

        if (!developerMode) {
            TextButton(onClick = onTransferAccount, enabled = !loading) {
                Text(
                    text = "استعادة تفعيل هاتفي بعد إعادة التثبيت",
                    color = LoginCyan,
                    fontSize = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = onBack, enabled = !loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackArrowIcon()
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "العودة", color = LoginMuted, fontSize = 15.sp)
            }
        }

        if (message.isNotBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = message, color = LoginGold, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun OwnerLoginField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: @Composable () -> Unit,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2A24), Color(0xFF1C1B17))))
            .border(1.5.dp, LoginGold, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = LoginGold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = LoginInk,
                    fontSize = 16.sp,
                    textAlign = TextAlign.End
                ),
                visualTransformation = if (isPassword && !showPassword) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                cursorBrush = SolidColor(LoginGold),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun OwnerDecorLine() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(1.dp)
                .background(LoginGold)
        )
        Canvas(modifier = Modifier.size(6.dp)) {
            val path = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height / 2f)
                lineTo(size.width / 2f, size.height)
                lineTo(0f, size.height / 2f)
                close()
            }
            drawPath(path, LoginGold)
        }
    }
}

@Composable
private fun Crown() {
    Canvas(modifier = Modifier.size(width = 120.dp, height = 72.dp)) {
        val w = size.width
        val h = size.height
        val crown = Path().apply {
            moveTo(w * 0.06f, h * 0.22f)
            lineTo(w * 0.3f, h * 0.52f)
            lineTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.7f, h * 0.52f)
            lineTo(w * 0.94f, h * 0.22f)
            lineTo(w * 0.84f, h * 0.84f)
            lineTo(w * 0.16f, h * 0.84f)
            close()
        }
        val brush = Brush.verticalGradient(listOf(LoginGoldLight, LoginGold, Color(0xFF9C7A22)))
        drawPath(crown, brush)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(w * 0.14f, h * 0.84f),
            size = Size(w * 0.72f, h * 0.12f),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
        listOf(0.06f to 0.22f, 0.5f to 0.06f, 0.94f to 0.22f).forEach { (x, y) ->
            drawCircle(LoginGoldLight, radius = w * 0.045f, center = Offset(w * x, h * y))
        }
        drawCircle(Color(0xFF12110E), radius = w * 0.035f, center = Offset(w * 0.5f, h * 0.62f))
    }
}

@Composable
private fun EnvelopeIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(
            color = LoginGold,
            topLeft = Offset(w * 0.08f, h * 0.22f),
            size = Size(w * 0.84f, h * 0.56f),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = stroke
        )
        drawPath(
            Path().apply {
                moveTo(w * 0.08f, h * 0.24f)
                lineTo(w * 0.5f, h * 0.56f)
                lineTo(w * 0.92f, h * 0.24f)
            },
            LoginGold,
            style = stroke
        )
    }
}

@Composable
private fun LockIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = LoginGold,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.3f, h * 0.1f),
            size = Size(w * 0.4f, h * 0.5f),
            style = stroke
        )
        drawRoundRect(
            color = LoginGold,
            topLeft = Offset(w * 0.2f, h * 0.42f),
            size = Size(w * 0.6f, h * 0.48f),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = stroke
        )
    }
}

@Composable
private fun EyeIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        drawPath(
            Path().apply {
                moveTo(w * 0.05f, h * 0.5f)
                quadraticBezierTo(w * 0.5f, h * -0.05f, w * 0.95f, h * 0.5f)
                quadraticBezierTo(w * 0.5f, h * 1.05f, w * 0.05f, h * 0.5f)
                close()
            },
            LoginMuted,
            style = stroke
        )
        drawCircle(LoginMuted, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
    }
}

@Composable
private fun BackArrowIcon() {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val width = 1.6.dp.toPx()
        drawLine(LoginMuted, Offset(w * 0.9f, h * 0.5f), Offset(w * 0.12f, h * 0.5f), strokeWidth = width, cap = StrokeCap.Round)
        drawLine(LoginMuted, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.45f, h * 0.15f), strokeWidth = width, cap = StrokeCap.Round)
        drawLine(LoginMuted, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.45f, h * 0.85f), strokeWidth = width, cap = StrokeCap.Round)
    }
}
