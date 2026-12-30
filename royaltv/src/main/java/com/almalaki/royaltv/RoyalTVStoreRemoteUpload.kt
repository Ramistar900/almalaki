package com.almalaki.royaltv

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * إرسال ملفات المتجر من الهاتف المقترن إلى التلفاز الأساسي عبر خادم الرفع في الشبكة المحلية.
 * التفويض يعتمد على إثبات مشتق من مفتاح الاقتران نفسه، فلا يُحفظ أو يُرسل سر منفصل.
 */
object RoyalTVStoreRemoteUpload {
    private const val LABEL = "store-upload"
    private const val NONCE = "v1"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 120_000

    /** يتحقق على التلفاز الأساسي أن الإثبات صادر من شاشة تابعة مقترنة. */
    fun isAuthorized(context: Context, proof: String): Boolean {
        if (proof.isBlank()) return false
        val peers = RoyalTVPeerStore(context.applicationContext).use { it.peers() }
        return peers.any { peer ->
            val key = runCatching { RoyalTVPeerSecurity.unwrapKey(peer.wrappedKey) }.getOrNull()
                ?: return@any false
            try {
                RoyalTVPeerSecurity.verifyProof(key, LABEL, NONCE, proof)
            } finally {
                key.fill(0)
            }
        }
    }

    /** يرسل الملفات إلى أول تلفاز أساسي مقترن، ويعيد عدد الملفات المرسلة بنجاح. */
    fun uploadToPrimary(context: Context, uris: List<Uri>): Int {
        val app = context.applicationContext
        val peer = RoyalTVPeerStore(app).use { it.peers().firstOrNull() }
            ?: error("لا توجد شاشة أساسية مقترنة")
        require(peer.remoteHost.isNotBlank()) { "عنوان الشاشة الأساسية غير معروف" }
        val key = RoyalTVPeerSecurity.unwrapKey(peer.wrappedKey)
        val proof = try {
            RoyalTVPeerSecurity.proof(key, LABEL, NONCE)
        } finally {
            key.fill(0)
        }

        var sent = 0
        uris.forEach { uri ->
            val ext = fileExtension(app, uri)
            if (ext.isBlank()) return@forEach
            val temp = File(app.cacheDir, "store_send_${UUID.randomUUID()}.bin")
            try {
                val copied = app.contentResolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                    true
                } ?: false
                if (copied && postFile(peer.remoteHost, proof, temp, "media.$ext")) sent++
            } catch (_: Exception) {
                // نتابع مع بقية الملفات؛ الملف الفاشل لا يُحسب.
            } finally {
                temp.delete()
            }
        }
        return sent
    }

    private fun postFile(host: String, proof: String, file: File, filename: String): Boolean {
        val boundary = "----RoyalTV${UUID.randomUUID().toString().replace("-", "")}"
        val head = (
            "--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"files\"; filename=\"$filename\"\r\n" +
                "Content-Type: application/octet-stream\r\n\r\n"
            ).toByteArray(Charsets.UTF_8)
        val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
        val connection = (URL("http://$host:${RoyalTVStoreUploadServer.PORT}/upload").openConnection()
            as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setFixedLengthStreamingMode(head.size.toLong() + file.length() + tail.size)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("X-Royal-Proof", proof)
        }
        return try {
            connection.outputStream.use { out ->
                out.write(head)
                file.inputStream().use { it.copyTo(out) }
                out.write(tail)
            }
            connection.responseCode == HttpURLConnection.HTTP_OK
        } finally {
            connection.disconnect()
        }
    }

    private fun fileExtension(context: Context, uri: Uri): String {
        val fromMime = when (context.contentResolver.getType(uri)) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "video/x-matroska" -> "mkv"
            "video/3gpp" -> "3gp"
            else -> ""
        }
        if (fromMime.isNotBlank()) return fromMime
        val fromName = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return if (fromName.length in 2..4) fromName else ""
    }
}
