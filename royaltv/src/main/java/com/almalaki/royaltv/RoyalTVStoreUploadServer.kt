package com.almalaki.royaltv

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.concurrent.thread

/**
 * خادم رفع مؤقت داخل الشبكة المحلية: يعمل فقط بينما تكون شاشة QR مفتوحة.
 * يقدّم صفحة رفع بسيطة للهاتف، ويحفظ الملفات في قسم المتجر.
 */
class RoyalTVStoreUploadServer(
    private val context: Context,
    private val onSaved: () -> Unit
) {
    @Volatile private var running = false
    private var server: ServerSocket? = null

    fun start(port: Int = PORT): Boolean {
        return try {
            server = ServerSocket(port)
            running = true
            thread(isDaemon = true, name = "royal-store-upload") { acceptLoop() }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        running = false
        runCatching { server?.close() }
        server = null
    }

    private fun acceptLoop() {
        while (running) {
            val socket = try {
                server?.accept() ?: break
            } catch (_: Exception) {
                break
            }
            thread(isDaemon = true) {
                runCatching { handle(socket) }
                runCatching { socket.close() }
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 30_000
        val input = BufferedInputStream(socket.getInputStream())
        val output = socket.getOutputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val parts = lines.first().split(" ")
        val method = parts.getOrNull(0).orEmpty()
        val path = parts.getOrNull(1).orEmpty().substringBefore('?')
        val headers = lines.drop(1).filter { it.contains(':') }.associate {
            it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim()
        }

        val remoteAllowed = RoyalTVStoreRemoteUpload.isAuthorized(context, headers["x-royal-proof"].orEmpty())
        val browserAllowed = browserUploadOpen

        when {
            method == "GET" && path == "/" -> if (browserAllowed) {
                respond(output, "200 OK", "text/html; charset=utf-8", PAGE.toByteArray())
            } else {
                respond(output, "403 Forbidden", "text/plain; charset=utf-8", "الرفع من المتصفح غير مفعّل".toByteArray())
            }
            method == "POST" && path == "/upload" -> {
                if (!remoteAllowed && !browserAllowed) {
                    respond(output, "403 Forbidden", "text/plain; charset=utf-8", "غير مصرّح".toByteArray())
                    return
                }
                val boundary = headers["content-type"]?.substringAfter("boundary=", "")?.trim()?.trim('"').orEmpty()
                val length = headers["content-length"]?.toLongOrNull() ?: 0L
                if (boundary.isBlank() || length <= 0L || length > MAX_UPLOAD_BYTES) {
                    respond(output, "400 Bad Request", "text/plain; charset=utf-8", "طلب غير صالح".toByteArray())
                    return
                }
                val temp = File(context.cacheDir, "upload_${UUID.randomUUID()}.bin")
                try {
                    temp.outputStream().use { out -> copyExactly(input, out, length) }
                    val saved = parseMultipart(temp, boundary)
                    if (saved > 0) onSaved()
                    respond(output, "200 OK", "text/html; charset=utf-8", "<html dir='rtl'><body style='font-family:sans-serif'><h2>تم رفع $saved ملف إلى ROYAL TV</h2></body></html>".toByteArray())
                } finally {
                    temp.delete()
                }
            }
            else -> respond(output, "404 Not Found", "text/plain; charset=utf-8", "غير موجود".toByteArray())
        }
    }

    private fun readHead(input: BufferedInputStream): String? {
        val buffer = StringBuilder()
        while (buffer.length < MAX_HEAD_CHARS) {
            val b = input.read()
            if (b < 0) return null
            buffer.append(b.toChar())
            if (buffer.endsWith("\r\n\r\n")) return buffer.toString().removeSuffix("\r\n\r\n")
        }
        return null
    }

    private fun copyExactly(input: BufferedInputStream, out: java.io.OutputStream, length: Long) {
        val buffer = ByteArray(64 * 1024)
        var remaining = length
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
    }

    /** يقرأ أجزاء multipart من الملف المؤقت ويحفظ كل ملف مرفوع في مجلد المتجر. */
    private fun parseMultipart(file: File, boundary: String): Int {
        val delim = "--$boundary".toByteArray()
        val crlfDelim = "\r\n--$boundary".toByteArray()
        var saved = 0
        RandomAccessFile(file, "r").use { raf ->
            var pos = indexOf(raf, delim, 0L)
            while (pos >= 0) {
                val afterDelim = pos + delim.size
                // نهاية الأجزاء: "--" بعد الحد الأخير.
                if (afterDelim + 2 <= raf.length() && readAscii(raf, afterDelim, 2) == "--") break
                val partStart = afterDelim + 2 // تجاوز CRLF
                val headerEnd = indexOf(raf, "\r\n\r\n".toByteArray(), partStart)
                if (headerEnd < 0) break
                val headers = readAscii(raf, partStart, (headerEnd - partStart).toInt())
                val dataStart = headerEnd + 4
                val nextDelim = indexOf(raf, crlfDelim, dataStart)
                val dataEnd = if (nextDelim < 0) raf.length() else nextDelim
                val filename = Regex("filename=\"([^\"]*)\"").find(headers)?.groupValues?.get(1).orEmpty()
                if (filename.isNotBlank()) {
                    val ext = filename.substringAfterLast('.', "").lowercase()
                    val allowed = setOf("jpg", "jpeg", "png", "webp", "gif", "mp4", "mkv", "webm", "3gp", "mov", "m4v")
                    if (ext in allowed) {
                        val isVideo = ext in setOf("mp4", "mkv", "webm", "3gp", "mov", "m4v")
                        val target = RoyalTVStoreMedia.newTargetFile(context, ext)
                        target.outputStream().use { out -> copyRange(raf, dataStart, dataEnd, out) }
                        RoyalTVStoreMedia.addStoredFile(context, target, isVideo)
                        saved++
                    }
                }
                if (nextDelim < 0) break
                pos = nextDelim + 2 // يبدأ الجزء التالي عند الحد
            }
        }
        return saved
    }

    private fun readAscii(raf: RandomAccessFile, from: Long, length: Int): String {
        val bytes = ByteArray(length)
        raf.seek(from)
        raf.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun copyRange(raf: RandomAccessFile, from: Long, to: Long, out: java.io.OutputStream) {
        val buffer = ByteArray(256 * 1024)
        var position = from
        raf.seek(from)
        while (position < to) {
            val read = raf.read(buffer, 0, minOf(buffer.size.toLong(), to - position).toInt())
            if (read <= 0) break
            out.write(buffer, 0, read)
            position += read
        }
    }

    /** يبحث عن نمط بايتات في الملف بقراءة متقطعة مع تداخل يضمن عدم ضياع النمط عند حدود الكتل. */
    private fun indexOf(raf: RandomAccessFile, pattern: ByteArray, start: Long): Long {
        val chunk = 256 * 1024
        val length = raf.length()
        var from = start
        while (from < length) {
            val size = minOf(chunk.toLong() + pattern.size, length - from).toInt()
            val buf = ByteArray(size)
            raf.seek(from)
            raf.readFully(buf)
            outer@ for (i in 0..size - pattern.size) {
                for (j in pattern.indices) {
                    if (buf[i + j] != pattern[j]) continue@outer
                }
                return from + i
            }
            if (size < chunk) break
            from += chunk
        }
        return -1L
    }

    private fun respond(output: java.io.OutputStream, status: String, type: String, body: ByteArray) {
        val head = "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        output.write(head.toByteArray())
        output.write(body)
        output.flush()
    }

    companion object {
        const val PORT = 8787

        @Volatile private var instance: RoyalTVStoreUploadServer? = null

        /** نافذة رفع المتصفح (شاشة QR) مفتوحة فقط أثناء عرضها. */
        @Volatile var browserUploadOpen = false

        /** يشغّل الخادم مرة واحدة ويبقيه يعمل، ليستقبل الهواتف المقترنة في أي وقت. */
        @Synchronized
        fun ensureStarted(context: Context): Boolean {
            if (instance != null) return true
            val created = RoyalTVStoreUploadServer(context.applicationContext) { }
            return if (created.start()) {
                instance = created
                true
            } else {
                false
            }
        }
        private const val MAX_HEAD_CHARS = 16 * 1024
        private const val MAX_UPLOAD_BYTES = 2L * 1024 * 1024 * 1024

        /** عنوان IPv4 محلي للتلفاز يُعرض في رمز QR. */
        fun localAddress(): String? {
            return runCatching {
                NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                    .filter { it.isUp && !it.isLoopback }
                    .flatMap { it.inetAddresses.toList() }
                    .filterIsInstance<Inet4Address>()
                    .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                    ?.hostAddress
            }.getOrNull()
        }

        private val PAGE = """
            <!doctype html><html dir="rtl"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <title>ROYAL TV - المتجر</title></head>
            <body style="font-family:sans-serif;background:#0b0d12;color:#f2d675;padding:20px">
            <h2>رفع صور وفيديوهات المتجر</h2>
            <form method="post" action="/upload" enctype="multipart/form-data">
            <input type="file" name="files" accept="image/*,video/*" multiple required style="color:#f4ebd0">
            <br><br>
            <button type="submit" style="background:#e7c36b;border:0;border-radius:24px;padding:12px 24px;font-weight:bold">رفع إلى ROYAL TV</button>
            </form></body></html>
        """.trimIndent()
    }
}
