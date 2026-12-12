package com.almalaki.cafe

import android.content.Context
import android.util.Log
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.HasRecord
import io.github.jan.supabase.realtime.HasOldRecord
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

private const val BRANDING_URL = "https://duvxxskgdmgrtaleedqu.supabase.co"
private const val BRANDING_KEY = "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"
private const val BRANDING_BUCKET = "product-images"

data class RoyalRestaurantBranding(
    val newsText: String,
    val activeLogoId: String,
    val activeLogoName: String,
    val activeLogoPath: String?,
    val activeLogoAnimation: String,
    val textLogoConfig: RoyalTextLogoConfig,
    val appearanceSettings: RoyalStoreAppearance = RoyalStoreAppearance()
)

private fun encodeBrandingPath(path: String): String =
    path.split("/").joinToString("/") {
        URLEncoder.encode(it, "UTF-8").replace("+", "%20")
    }

private fun brandingConnection(url: String, method: String, token: String? = null): HttpURLConnection {
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = method
    c.connectTimeout = 15000
    c.readTimeout = 30000
    c.setRequestProperty("apikey", BRANDING_KEY)
    c.setRequestProperty("Authorization", "Bearer ${token?.takeIf { it.isNotBlank() } ?: BRANDING_KEY}")
    c.setRequestProperty("Accept", "application/json")
    return c
}

fun uploadRestaurantBrandingLogo(
    accessToken: String,
    restaurantId: String,
    bytes: ByteArray,
    mimeType: String
): String {
    require(restaurantId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) {
        "معرّف المتجر غير صالح."
    }
    val extension = when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/jpeg", "image/jpg" -> "jpg"
        "image/webp" -> "webp"
        else -> throw Exception("نوع صورة الشعار غير مدعوم.")
    }
    require(bytes.isNotEmpty() && bytes.size <= 10 * 1024 * 1024) {
        "حجم صورة الشعار يجب ألا يتجاوز 10 ميغابايت."
    }
    val objectPath = "$restaurantId/branding/${UUID.randomUUID()}.$extension"
    val url = "$BRANDING_URL/storage/v1/object/$BRANDING_BUCKET/${encodeBrandingPath(objectPath)}"
    val connection = brandingConnection(url, "POST", accessToken)
    try {
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", mimeType.lowercase())
        connection.outputStream.use { it.write(bytes) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر رفع شعار المتجر (HTTP $code): ${response.take(180)}")
    } finally {
        connection.disconnect()
    }
    return objectPath
}

fun publishRoyalRestaurantBranding(
    context: Context,
    accessToken: String,
    restaurantId: String,
    newsText: String,
    textLogoConfig: RoyalTextLogoConfig,
    appearanceSettings: RoyalStoreAppearance = RoyalStoreAppearance()
): Boolean {
    require(accessToken.isNotBlank()) { "جلسة المالك غير متوفرة." }
    require(restaurantId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) {
        "معرّف المتجر غير صالح."
    }
    val activeLogo = loadActiveRoyalLogo(context, restaurantId)
    var remoteLogoPath: String? = null
    var remoteBackgroundPath = appearanceSettings.backgroundStoragePath
    if (activeLogo.id != ROYAL_DEFAULT_LOGO_ID) {
        val file = File(activeLogo.filePath)
        if (!file.isFile || !file.canRead()) throw Exception("ملف الشعار النشط غير موجود على هذا الجهاز.")
        val mimeType = when (file.extension.lowercase()) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> throw Exception("صيغة ملف الشعار غير مدعومة.")
        }
        remoteLogoPath = uploadRestaurantBrandingLogo(accessToken, restaurantId, file.readBytes(), mimeType)
    }
    if (appearanceSettings.backgroundPath.isNotBlank() && remoteBackgroundPath.isBlank()) {
        val backgroundFile = File(appearanceSettings.backgroundPath)
        require(backgroundFile.isFile && backgroundFile.canRead()) { "ملف خلفية المتجر غير موجود." }
        require(backgroundFile.length() in 1..(12L * 1024 * 1024)) { "حجم خلفية المتجر غير صالح." }
        val backgroundExtension = when (backgroundFile.extension.lowercase()) {
            "png" -> "png"
            "webp" -> "webp"
            "jpg", "jpeg" -> "jpg"
            else -> throw Exception("صيغة خلفية المتجر غير مدعومة.")
        }
        val backgroundMimeType = when (backgroundExtension) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        remoteBackgroundPath = "$restaurantId/backgrounds/${UUID.randomUUID()}.$backgroundExtension"
        val uploadUrl = "$BRANDING_URL/storage/v1/object/$BRANDING_BUCKET/${encodeBrandingPath(remoteBackgroundPath)}"
        val upload = brandingConnection(uploadUrl, "POST", accessToken)
        try {
            upload.doOutput = true
            upload.setRequestProperty("Content-Type", backgroundMimeType)
            upload.outputStream.use { it.write(backgroundFile.readBytes()) }
            val code = upload.responseCode
            val response = (if (code in 200..299) upload.inputStream else upload.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw Exception("تعذر رفع خلفية المتجر (HTTP $code): ${response.take(180)}")
        } finally { upload.disconnect() }
        saveRoyalStoreAppearance(
            context,
            restaurantId,
            appearanceSettings.copy(backgroundStoragePath = remoteBackgroundPath)
        )
    }
    val payload = JSONObject().apply {
        put("restaurant_id", restaurantId)
        put("news_text", newsText.trim().take(240).ifEmpty { "أهلاً بكم في المتجر" })
        put("active_logo_id", if (remoteLogoPath == null) ROYAL_DEFAULT_LOGO_ID else activeLogo.id)
        put("active_logo_name", if (remoteLogoPath == null) "الشعار الأساسي" else activeLogo.name.take(100))
        put("active_logo_path", remoteLogoPath ?: JSONObject.NULL)
        put("active_logo_animation", if (remoteLogoPath == null) ROYAL_ANIMATION_LAYERED else activeLogo.animationType)
        put("text_logo_text", textLogoConfig.text.trim().ifEmpty { "المتجر" }.take(120))
        put("text_logo_style", textLogoConfig.style.name)
        put("text_logo_font_size", textLogoConfig.fontSizeSp.coerceIn(16, 56))
        put("appearance_settings", appearanceSettings.toJson(remoteBackgroundPath))
    }
    val url = "$BRANDING_URL/rest/v1/restaurant_interface_settings?on_conflict=restaurant_id"
    val connection = brandingConnection(url, "POST", accessToken)
    try {
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val appearanceColumnMissing =
                response.contains("appearance_settings", ignoreCase = true) &&
                    (response.contains("PGRST204", ignoreCase = true) ||
                        response.contains("column", ignoreCase = true) ||
                        response.contains("schema cache", ignoreCase = true))
            if (!appearanceColumnMissing) {
                throw Exception("تعذر مزامنة هوية المتجر (HTTP $code): ${response.take(220)}")
            }
            // Keep existing logo/news publishing functional until the owner-approved
            // appearance migration is applied to production.
            val legacyPayload = JSONObject(payload.toString()).apply { remove("appearance_settings") }
            val fallback = brandingConnection(url, "POST", accessToken)
            try {
                fallback.doOutput = true
                fallback.setRequestProperty("Content-Type", "application/json")
                fallback.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
                fallback.outputStream.use { it.write(legacyPayload.toString().toByteArray(Charsets.UTF_8)) }
                val fallbackCode = fallback.responseCode
                val fallbackResponse = (if (fallbackCode in 200..299) fallback.inputStream else fallback.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (fallbackCode !in 200..299) {
                    throw Exception("تعذر مزامنة هوية المتجر (HTTP $fallbackCode): ${fallbackResponse.take(220)}")
                }
            } finally { fallback.disconnect() }
            return false
        }
    } finally {
        connection.disconnect()
    }
    return true
}

fun loadAndCacheRoyalRestaurantBranding(context: Context, restaurantId: String): RoyalRestaurantBranding? {
    if (!restaurantId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) return null
    val id = URLEncoder.encode(restaurantId, "UTF-8")
    val connection = brandingConnection("$BRANDING_URL/rest/v1/restaurant_interface_settings?select=*&restaurant_id=eq.$id&limit=1", "GET")
    val body: String
    try {
        val code = connection.responseCode
        body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception("تعذر تحميل هوية المتجر (HTTP $code).")
    } finally { connection.disconnect() }
    val rows = JSONArray(body)
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    val rawPath = row.optString("active_logo_path").takeIf {
        it.isNotBlank() && it != "null" && it.startsWith("$restaurantId/branding/") &&
            it.matches(Regex("^[0-9a-fA-F-]{36}/branding/[A-Za-z0-9._-]{1,140}$"))
    }
    val previouslyActiveLogo = loadActiveRoyalLogo(context, restaurantId)
    val hasUsablePreviousLogo = previouslyActiveLogo.id != ROYAL_DEFAULT_LOGO_ID &&
        File(previouslyActiveLogo.filePath).isFile
    var localPath: String? = null
    if (rawPath != null) {
        val ext = rawPath.substringAfterLast('.', "png").lowercase()
            .takeIf { it in setOf("png", "jpg", "jpeg", "webp") } ?: "png"
        val cachedFile = File(context.filesDir, "royal_remote_logo_${restaurantId}_${rawPath.hashCode()}.$ext")
        if (cachedFile.exists() && cachedFile.length() !in 1..(10L * 1024 * 1024)) {
            cachedFile.delete()
        }
        if (!cachedFile.isFile) {
            val download = brandingConnection("$BRANDING_URL/storage/v1/object/public/$BRANDING_BUCKET/${encodeBrandingPath(rawPath)}", "GET")
            try {
                if (download.responseCode in 200..299) {
                    val bytes = download.inputStream.use { it.readBytes() }
                    if (bytes.isNotEmpty() && bytes.size <= 10 * 1024 * 1024) {
                        cachedFile.writeBytes(bytes)
                    }
                }
            } finally { download.disconnect() }
        }
        if (cachedFile.isFile && cachedFile.length() in 1..(10L * 1024 * 1024)) {
            localPath = cachedFile.absolutePath
        }
    }
    val style = runCatching {
        RoyalTextLogoStyle.valueOf(row.optString("text_logo_style", "MODERN_SIGNATURE"))
    }.getOrDefault(RoyalTextLogoStyle.MODERN_SIGNATURE)
    val config = RoyalTextLogoConfig(
        text = row.optString("text_logo_text", "المتجر").ifBlank { "المتجر" }.take(120),
        style = style,
        fontSizeSp = row.optInt("text_logo_font_size", 27).coerceIn(16, 56)
    )
    val keepPreviousLogo = rawPath != null && localPath == null && hasUsablePreviousLogo
    val activeId = when {
        localPath != null -> row.optString("active_logo_id").ifBlank { "remote_active_logo" }
        keepPreviousLogo -> previouslyActiveLogo.id
        else -> ROYAL_DEFAULT_LOGO_ID
    }
    val activeName = when {
        localPath != null -> row.optString("active_logo_name").ifBlank { "شعار المتجر" }
        keepPreviousLogo -> previouslyActiveLogo.name
        else -> "الشعار الأساسي"
    }
    val activePath = localPath ?: previouslyActiveLogo.filePath.takeIf { keepPreviousLogo }
    val animation = when {
        localPath != null && row.optString("active_logo_animation") == ROYAL_ANIMATION_GENERIC_3D -> ROYAL_ANIMATION_GENERIC_3D
        keepPreviousLogo -> previouslyActiveLogo.animationType
        else -> ROYAL_ANIMATION_LAYERED
    }
    val news = row.optString("news_text", "").take(240)
    var appearance = RoyalStoreAppearance.fromJson(row.optJSONObject("appearance_settings"))
    val remoteBackground = appearance.backgroundStoragePath.takeIf {
        it.startsWith("$restaurantId/backgrounds/") &&
            it.matches(Regex("^[0-9a-fA-F-]{36}/backgrounds/[A-Za-z0-9._-]{1,140}$"))
    }
    if (remoteBackground != null) {
        val backgroundExtension = remoteBackground.substringAfterLast('.', "jpg").lowercase()
            .takeIf { it in setOf("png", "jpg", "jpeg", "webp") } ?: "jpg"
        val backgroundFile = File(context.filesDir, "royal_store_background_${restaurantId}_${remoteBackground.hashCode()}.$backgroundExtension")
        if (backgroundFile.exists() && backgroundFile.length() !in 1..(12L * 1024 * 1024)) backgroundFile.delete()
        if (!backgroundFile.isFile) {
            val download = brandingConnection("$BRANDING_URL/storage/v1/object/public/$BRANDING_BUCKET/${encodeBrandingPath(remoteBackground)}", "GET")
            try {
                if (download.responseCode in 200..299) {
                    val bytes = download.inputStream.use { it.readBytes() }
                    if (bytes.isNotEmpty() && bytes.size <= 12 * 1024 * 1024) backgroundFile.writeBytes(bytes)
                }
            } finally { download.disconnect() }
        }
        if (backgroundFile.isFile && backgroundFile.length() in 1..(12L * 1024 * 1024)) {
            appearance = appearance.copy(backgroundPath = backgroundFile.absolutePath)
        }
    }
    saveRoyalStoreAppearance(context, restaurantId, appearance)
    cacheRemoteRoyalInterfaceSettings(context, restaurantId, news, activeId, activeName, activePath, animation, config)
    return RoyalRestaurantBranding(news, activeId, activeName, activePath, animation, config, appearance)
}

private var royalBrandingRealtimeJob: Job? = null
private var royalBrandingRealtimeScope: CoroutineScope? = null

fun startRoyalRestaurantBrandingRealtime(restaurantId: String, onChanged: () -> Unit) {
    stopRoyalRestaurantBrandingRealtime()
    if (!restaurantId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) return
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    royalBrandingRealtimeScope = scope
    royalBrandingRealtimeJob = scope.launch {
        try {
            val client = createSupabaseClient(
                supabaseUrl = BRANDING_URL,
                supabaseKey = BRANDING_KEY
            ) { install(Realtime) }
            val channel = client.channel("restaurant-interface-$restaurantId")
            val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "restaurant_interface_settings"
            }
            channel.subscribe(blockUntilSubscribed = true)
            changes.collect { change ->
                // Postgres Changes does not expose a writable tenant filter in this
                // client version. Inspect the row identity and refresh only this tenant.
                val changedRecord = when (change) {
                    is HasRecord -> change.record
                    is HasOldRecord -> change.oldRecord
                    else -> null
                }
                val changedRestaurantId = changedRecord
                    ?.get("restaurant_id")
                    ?.toString()
                    ?.trim('"')
                if (changedRestaurantId.equals(restaurantId, ignoreCase = true)) {
                    withContext(Dispatchers.Main) { onChanged() }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RoyalBranding", "Realtime branding listener unavailable: ${e.message}")
        }
    }
}

fun stopRoyalRestaurantBrandingRealtime() {
    royalBrandingRealtimeJob?.cancel()
    royalBrandingRealtimeJob = null
    royalBrandingRealtimeScope?.cancel()
    royalBrandingRealtimeScope = null
}


private var royalProductsRealtimeJob: Job? = null
private var royalProductsRealtimeScope: CoroutineScope? = null

fun startRoyalRestaurantProductsRealtime(restaurantId: String, onChanged: () -> Unit) {
    stopRoyalRestaurantProductsRealtime()
    if (!restaurantId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) return
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    royalProductsRealtimeScope = scope
    royalProductsRealtimeJob = scope.launch {
        try {
            val client = createSupabaseClient(
                supabaseUrl = BRANDING_URL,
                supabaseKey = BRANDING_KEY
            ) { install(Realtime) }
            val channel = client.channel("restaurant-products-$restaurantId")
            val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "products"
            }
            channel.subscribe(blockUntilSubscribed = true)
            changes.collect { change ->
                val changedRecord = when (change) {
                    is HasRecord -> change.record
                    is HasOldRecord -> change.oldRecord
                    else -> null
                }
                val changedRestaurantId = changedRecord
                    ?.get("restaurant_id")
                    ?.toString()
                    ?.trim('"')
                if (changedRestaurantId.equals(restaurantId, ignoreCase = true)) {
                    withContext(Dispatchers.Main) { onChanged() }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RoyalProducts", "Realtime product listener unavailable: ${e.message}")
        }
    }
}

fun stopRoyalRestaurantProductsRealtime() {
    royalProductsRealtimeJob?.cancel()
    royalProductsRealtimeJob = null
    royalProductsRealtimeScope?.cancel()
    royalProductsRealtimeScope = null
}
