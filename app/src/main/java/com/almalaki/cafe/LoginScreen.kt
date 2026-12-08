package com.almalaki.cafe

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
            singleLine = true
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
            visualTransformation = PasswordVisualTransformation()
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
            singleLine = true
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

            throw Exception(error)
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
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Royal Coffee", color = Color(0xFFD4AF37), fontSize = 30.sp)
        Spacer(Modifier.height(8.dp))
        Text("نقل حسابي إلى جهاز جديد", color = Color.White, fontSize = 22.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            "أدخل بيانات حساب المالك ورمز التفعيل الأصلي الصادر من المطوّر. لن يعمل الجهاز الجديد قبل تعطيل الجهاز القديم من الخادم.",
            color = Color(0xFFF5F0E5),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Gmail الخاص بحساب المالك") },
            singleLine = true,
            enabled = !loading
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("كلمة المرور") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            enabled = !loading
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = activationCode,
            onValueChange = onActivationCodeChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("رمز تفعيل المالك الأصلي من المطوّر", color = Color.White) },
            singleLine = true,
            enabled = !loading,
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = Color(0xFF16BFC0),
                unfocusedContainerColor = Color(0xFF16BFC0),
                focusedBorderColor = Color(0xFFD4AF37),
                unfocusedBorderColor = Color(0xFFD4AF37),
                focusedLabelColor = Color.White,
                unfocusedLabelColor = Color.White,
                cursorColor = Color.White
            )
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onFindOldDevice,
            enabled = !loading && email.contains("@") && password.isNotBlank() && activationCode.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
        ) {
            Text(if (loading) "جارٍ التحقق..." else "التحقق من الحساب والجهاز القديم")
        }
        if (devices.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("الأجهزة القديمة التي سيتم تعطيلها:", color = Color(0xFF35D6D0), fontSize = 14.sp)
            devices.forEach { label ->
                Text("• " + label, color = Color.White, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onDeactivateOldAndContinue,
                enabled = !loading && canDeactivate,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E), contentColor = Color.White)
            ) {
                Text(if (loading) "جارٍ تعطيل القديم..." else "تعطيل الجهاز القديم وتفعيل هذا الجهاز")
            }
        }
        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = Color(0xFFD4AF37), fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onBack, enabled = !loading) {
            Text("العودة إلى تسجيل الدخول", color = Color(0xFFF5F0E5))
        }
    }
}
