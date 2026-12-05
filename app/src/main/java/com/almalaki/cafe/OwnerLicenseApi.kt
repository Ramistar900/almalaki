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
