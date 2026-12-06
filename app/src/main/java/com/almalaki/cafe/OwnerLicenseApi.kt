package com.almalaki.cafe

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal fun requestOwnerLicense(accessToken: String, body: JSONObject): JSONObject {
    val connection = URL(RoyalSupabaseAuth.PROJECT_URL + "/functions/v1/owner-license").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("apikey", RoyalSupabaseAuth.PUBLISHABLE_KEY)
        if (accessToken.isNotBlank()) connection.setRequestProperty("Authorization", "Bearer " + accessToken)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        val response = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val json = runCatching { JSONObject(response) }.getOrElse { throw Exception("استجابة خدمة رمز المتجر غير مفهومة (HTTP $status).") }
        if (status !in 200..299 || !json.optBoolean("ok")) throw Exception(json.optString("error").ifBlank { "تعذر تنفيذ عملية رمز المتجر (HTTP $status)." })
        return json
    } finally { connection.disconnect() }
}

internal fun registerAlmalakiLicenseDevice(context: android.content.Context, accessToken: String) {
    val deviceId = RoyalDeviceIdentity.getOrCreate(context)
    val label = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL).filter { it.isNotBlank() }.distinct().joinToString(" ").take(80).ifBlank { "Android app" }
    requestOwnerLicense(accessToken, JSONObject().put("action", "register_almalaki_device").put("device_id", deviceId).put("device_label", label))
}

internal data class OwnerRoyalTVDevice(
    val deviceId: String,
    val label: String,
    val firstSeenAt: String,
    val lastSeenAt: String,
    val status: String,
    val revokedAt: String
)

internal fun loadOwnerRoyalTVDevices(accessToken: String, restaurantId: String): List<OwnerRoyalTVDevice> {
    val response = requestOwnerLicense(
        accessToken,
        JSONObject().put("action", "list_royaltv_devices").put("restaurant_id", restaurantId)
    )
    val rows = response.optJSONArray("devices") ?: org.json.JSONArray()
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        OwnerRoyalTVDevice(
            deviceId = row.optString("device_id"),
            label = row.optString("device_label").ifBlank { "تلفاز Android" },
            firstSeenAt = row.optString("first_seen_at"),
            lastSeenAt = row.optString("last_seen_at"),
            status = row.optString("status"),
            revokedAt = row.optString("revoked_at")
        )
    }
}

internal fun revokeOwnerRoyalTVDevice(accessToken: String, restaurantId: String, deviceId: String) {
    requestOwnerLicense(
        accessToken,
        JSONObject()
            .put("action", "revoke_royaltv_device")
            .put("restaurant_id", restaurantId)
            .put("device_id", deviceId)
    )
}
