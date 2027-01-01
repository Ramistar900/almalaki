package com.almalaki.cafe

import com.rami.client.remote.RoyalAppGatekeeper
import com.rami.client.remote.RoyalSharedAppConfigStore

import com.royal.adaptive.RoyalAdaptiveHost

import com.almalaki.royalsounds.RoyalUiSound
import com.almalaki.royalsounds.RoyalUiSounds

import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val RESET_SCHEME = "com.almalaki"
private const val RESET_HOST = "reset-password"

private const val SUPABASE_AUTH_URL =
    "https://duvxxskgdmgrtaleedqu.supabase.co"

private const val SUPABASE_AUTH_KEY =
    "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"

class MainActivity : ComponentActivity() {

    private var recoveryTokenState = mutableStateOf("")
    private var recoveryErrorState = mutableStateOf("")
    
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_UP,
                android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT ->
                    RoyalUiSounds.play(RoyalUiSound.NAV_FOCUS_MOVE)
                android.view.KeyEvent.KEYCODE_BACK,
                android.view.KeyEvent.KEYCODE_ESCAPE,
                android.view.KeyEvent.KEYCODE_BUTTON_B ->
                    RoyalUiSounds.play(RoyalUiSound.NAV_BACK)
            }
        }
        RoyalUniversalRemoteDetector.detect(event)
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RoyalUiSounds.initialize(applicationContext, setOf(
            RoyalUiSound.NAV_FOCUS_MOVE,
            RoyalUiSound.NAV_BACK,
            RoyalUiSound.NAV_SELECT,
            RoyalUiSound.ACTION_ADD_TO_CART,
            RoyalUiSound.ACTION_REMOVE,
            RoyalUiSound.ACTION_ERROR,
            RoyalUiSound.ACTION_SUCCESS,
            RoyalUiSound.SYSTEM_NOTIFICATION,
            RoyalUiSound.ACTION_CONFIRM,
            RoyalUiSound.ACTION_WARNING,
            RoyalUiSound.ACTION_DELETE
        ))
        RoyalFontManager.initialize(this)
        if (!isRecoveryDeepLink(intent)) {
            RoyalSupabaseAuth.handleDeepLink(intent)
        }
        recoveryTokenState.value = extractRecoveryToken(intent)
        recoveryErrorState.value = extractRecoveryError(intent)
        if (isRecoveryDeepLink(intent)) {
            // Do not retain a credential-bearing recovery URI in the Activity's stored Intent.
            setIntent(Intent())
        }

        setContent {
            RoyalAppGatekeeper(
                appId = "almalaki",
                currentVersion = BuildConfig.VERSION_NAME
            ) {

            RoyalAdaptiveHost {
                RoyalCoffeeApp(
                    recoveryToken = recoveryTokenState.value,
                    recoveryError = recoveryErrorState.value,
                    onRecoveryFinished = {
                        recoveryTokenState.value = ""
                        recoveryErrorState.value = ""
                    }
                )
            }
        
            }
}
    }

    override fun onDestroy() {
        stopRoyalOrderAlert()
        RoyalUiSounds.release()
        AppSounds.release()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!isRecoveryDeepLink(intent)) {
            RoyalSupabaseAuth.handleDeepLink(intent)
        }

        val token = extractRecoveryToken(intent)
        val error = extractRecoveryError(intent)
        if (isRecoveryDeepLink(intent)) {
            // Keep the one-time recovery credential only in the in-memory UI state.
            setIntent(Intent())
        }
        if (token.isNotBlank() || error.isNotBlank()) {
            recoveryTokenState.value = token
            recoveryErrorState.value = error
        }
    }

    private fun isRecoveryDeepLink(intent: Intent?): Boolean {
        val uri = intent?.data ?: return false
        return uri.scheme == RESET_SCHEME && uri.host == RESET_HOST
    }

    private fun extractRecoveryError(intent: Intent?): String {
        val uri = intent?.data ?: return ""
        if (uri.scheme != RESET_SCHEME || uri.host != RESET_HOST) return ""
        val fragment = uri.fragment ?: return ""
        val values = fragment.split("&").mapNotNull { part ->
            val index = part.indexOf("=")
            if (index <= 0) null
            else {
                val key = Uri.decode(part.substring(0, index))
                val value = Uri.decode(part.substring(index + 1)).replace("+", " ")
                key to value
            }
        }.toMap()
        val code = values["error_code"].orEmpty()
        val description = values["error_description"].orEmpty()
        if (code == "otp_expired" || description.contains("expired", ignoreCase = true) ||
            description.contains("invalid", ignoreCase = true)
        ) {
            return "رابط الاستعادة منتهي الصلاحية أو غير صالح. ارجع إلى تسجيل الدخول واطلب رابطاً جديداً."
        }
        return if (description.isNotBlank()) {
            "تعذر التحقق من رابط الاستعادة: $description"
        } else if (!values["error"].isNullOrBlank()) {
            "تعذر التحقق من رابط الاستعادة. اطلب رابطاً جديداً."
        } else ""
    }

    private fun extractRecoveryToken(intent: Intent?): String {
        val uri = intent?.data ?: return ""

        if (uri.scheme != RESET_SCHEME || uri.host != RESET_HOST) {
            return ""
        }

        val fragment = uri.fragment ?: return ""

        val values = fragment
            .split("&")
            .mapNotNull { part ->
                val index = part.indexOf("=")
                if (index <= 0) null
                else {
                    val key = Uri.decode(part.substring(0, index))
                    val value = Uri.decode(part.substring(index + 1))
                    key to value
                }
            }
            .toMap()

        // Accept only Supabase recovery links; never treat an arbitrary deep-link token as a reset credential.
        if (values["type"] != "recovery") return ""
        return values["access_token"].orEmpty()
    }
}

@Composable
fun RoyalCoffeeApp(
    recoveryToken: String = "",
    recoveryError: String = "",
    onRecoveryFinished: () -> Unit = {}
) {
    val context = LocalContext.current
    val sharedConfig by RoyalSharedAppConfigStore.config.collectAsState()
    val sharedGold = remember(sharedConfig.primaryGold) {
        runCatching { Color(android.graphics.Color.parseColor(sharedConfig.primaryGold)) }
            .getOrDefault(Color(0xFFE5B94C))
    }
    val sharedBackground = remember(sharedConfig.backgroundDark) {
        runCatching { Color(android.graphics.Color.parseColor(sharedConfig.backgroundDark)) }
            .getOrDefault(Color(0xFF0A0C10))
    }
    val prefs = remember {
        context.getSharedPreferences("royal_settings", Context.MODE_PRIVATE)
    }

    var darkMode by remember {
        mutableStateOf(prefs.getBoolean("dark_mode", true))
    }
    var screen by remember { mutableStateOf("customer") }
    BackHandler {
    when (screen) {
        "login" -> screen = "customer"
        "developer_login" -> screen = "customer"
        "owner_register" -> screen = "login"
        "reset" -> screen = "login"
        "admin" -> screen = "customer"
        "customer" -> Unit
    }
    }
    var token by remember { mutableStateOf("") }
    val selectedArabicFont by
    RoyalFontManager.arabicFont.collectAsState()

val selectedEnglishFont by
    RoyalFontManager.englishFont.collectAsState()

val configuration = LocalConfiguration.current

val appLanguage =
    configuration.locales
        .get(0)
        ?.language
        ?.lowercase()
        .orEmpty()

val activeFontFamily: FontFamily =
    if (appLanguage.startsWith("ar")) {
        RoyalFontManager
            .getFont(selectedArabicFont)
            .family
    } else {
        RoyalFontManager
            .getFont(selectedEnglishFont)
            .family
    }

val royalTypography =
    Typography().copy(
        displayLarge = Typography().displayLarge.copy(fontFamily = activeFontFamily),
        displayMedium = Typography().displayMedium.copy(fontFamily = activeFontFamily),
        displaySmall = Typography().displaySmall.copy(fontFamily = activeFontFamily),
        headlineLarge = Typography().headlineLarge.copy(fontFamily = activeFontFamily),
        headlineMedium = Typography().headlineMedium.copy(fontFamily = activeFontFamily),
        headlineSmall = Typography().headlineSmall.copy(fontFamily = activeFontFamily),
        titleLarge = Typography().titleLarge.copy(fontFamily = activeFontFamily),
        titleMedium = Typography().titleMedium.copy(fontFamily = activeFontFamily),
        titleSmall = Typography().titleSmall.copy(fontFamily = activeFontFamily),
        bodyLarge = Typography().bodyLarge.copy(fontFamily = activeFontFamily),
        bodyMedium = Typography().bodyMedium.copy(fontFamily = activeFontFamily),
        bodySmall = Typography().bodySmall.copy(fontFamily = activeFontFamily),
        labelLarge = Typography().labelLarge.copy(fontFamily = activeFontFamily),
        labelMedium = Typography().labelMedium.copy(fontFamily = activeFontFamily),
        labelSmall = Typography().labelSmall.copy(fontFamily = activeFontFamily)
    )

    LaunchedEffect(recoveryToken, recoveryError) {
        if (recoveryToken.isNotBlank() || recoveryError.isNotBlank()) {
            screen = "reset"
        }
    }

    MaterialTheme(
    colorScheme = if (darkMode) darkColorScheme(
        primary = sharedGold,
        background = sharedBackground,
        surface = sharedBackground,
        onBackground = Cream,
        onSurface = Cream
    ) else lightColorScheme(
        primary = sharedGold,
        background = Color(0xFFF7F2E8),
        surface = Color(0xFFF7F2E8),
        onBackground = Color(0xFF222222),
        onSurface = Color(0xFF222222)
    ),
    typography = royalTypography
) {
        when (screen) {
            "customer" -> CustomerScreen(
                darkMode = darkMode,
                onTheme = {
                    darkMode = !darkMode
                    prefs.edit().putBoolean("dark_mode", darkMode).apply()
                },
                onOwner = { screen = "login" },
                onDeveloper = { screen = "developer_login" }
            )

            "login", "developer_login" -> LoginScreen(
                developerOnly = screen == "developer_login",
                onBack = { screen = "customer" },
                onRegisterOwner = { screen = "owner_register" },
                onSuccess = { newToken ->
                    token = newToken
                    screen = "admin"
                }
            )

            "owner_register" -> OwnerRegistrationScreen(
                onBack = { screen = "login" },
                onActivated = { newToken ->
                    token = newToken
                    screen = "admin"
                }
            )

            "admin" -> AdminScreen(
    accessToken = token,
    onLogout = {
        token = ""
        screen = "customer"
    },
    onBack = {
        screen = "customer"
    }
)

            "reset" -> PasswordResetScreen(
                recoveryToken = recoveryToken,
                recoveryError = recoveryError,
                onFinished = {
                    onRecoveryFinished()
                    screen = "login"
                }
            )
        }
    }
}

fun updatePasswordWithRecoveryToken(
    recoveryToken: String,
    newPassword: String
) {
    val connection =
        URL("$SUPABASE_AUTH_URL/auth/v1/user")
            .openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "PUT"
        connection.doOutput = true
        connection.connectTimeout = 10000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", SUPABASE_AUTH_KEY)
        connection.setRequestProperty(
            "Authorization",
            "Bearer $recoveryToken"
        )
        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        val body = JSONObject()
            .put("password", newPassword)
            .toString()

        connection.outputStream.use {
            it.write(body.toByteArray(Charsets.UTF_8))
        }

        val code = connection.responseCode

        val response =
            if (code in 200..299) {
                connection.inputStream
                    ?.bufferedReader()
                    ?.readText()
                    .orEmpty()
            } else {
                connection.errorStream
                    ?.bufferedReader()
                    ?.readText()
                    .orEmpty()
            }

        if (code !in 200..299) {
            val errorMessage = try {
                val json = JSONObject(response)
                json.optString(
                    "msg",
                    json.optString(
                        "message",
                        "تعذر تغيير كلمة المرور."
                    )
                )
            } catch (_: Exception) {
                "تعذر تغيير كلمة المرور. HTTP $code"
            }

            throw Exception(errorMessage)
        }
    } finally {
        connection.disconnect()
    }
}
