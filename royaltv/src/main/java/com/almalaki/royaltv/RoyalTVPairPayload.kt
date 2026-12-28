package com.almalaki.royaltv

import java.net.URLDecoder
import java.net.URLEncoder

/** بيانات الاقتران التي يحملها رمز QR للشاشة الأساسية. يعمل بدون Android ليكون قابلاً للاختبار. */
internal data class RoyalTVPairPayload(
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val port: Int
) {
    fun encode(): String {
        fun q(value: String) = URLEncoder.encode(value, "UTF-8")
        return "royaltv://pair?host=${q(host)}&port=$port&id=${q(deviceId)}&name=${q(deviceName.take(80))}"
    }

    companion object {
        private const val PREFIX = "royaltv://pair?"

        /** يقرأ نص الرمز ويعيد null إن لم يكن رمز اقتران صالحاً. */
        fun decode(text: String): RoyalTVPairPayload? {
            if (!text.startsWith(PREFIX)) return null
            val params = HashMap<String, String>()
            for (part in text.removePrefix(PREFIX).split('&')) {
                val key = part.substringBefore('=', missingDelimiterValue = "")
                if (key.isEmpty()) continue
                val raw = part.substringAfter('=', missingDelimiterValue = "")
                params[key] = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault("")
            }
            val host = params["host"]?.takeIf { it.isNotBlank() } ?: return null
            val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            return RoyalTVPairPayload(
                deviceId = params["id"].orEmpty(),
                deviceName = params["name"].orEmpty(),
                host = host,
                port = port
            )
        }
    }
}
