package com.almalaki.royaltv

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** صور وفيديوهات قسم المتجر الإعلاني، تُنسخ إلى مجلد التطبيق ويُحفظ ترتيبها في الإعدادات. */
object RoyalTVStoreMedia {
    private const val PREFS = "royal_tv_store_media"
    private const val KEY_ITEMS = "items"
    private const val DIR_NAME = "store_media"

    data class Item(val path: String, val isVideo: Boolean)

    private val itemsState = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = itemsState.asStateFlow()

    @Synchronized
    fun initialize(context: Context) {
        itemsState.value = load(context)
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun mediaDir(context: Context): File = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun load(context: Context): List<Item> {
        val raw = prefs(context).getString(KEY_ITEMS, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val path = obj.optString("path")
            if (path.isBlank() || !File(path).exists()) null else Item(path, obj.optBoolean("video"))
        }
    }

    @Synchronized
    private fun persist(context: Context, list: List<Item>) {
        val array = JSONArray()
        list.forEach { item ->
            array.put(JSONObject().put("path", item.path).put("video", item.isVideo))
        }
        prefs(context).edit().putString(KEY_ITEMS, array.toString()).apply()
        itemsState.value = list
    }

    /** يحدد نوع الملف من نوعه (MIME) أو امتداده. */
    fun isVideoName(name: String?, mime: String?): Boolean {
        if (mime != null) {
            if (mime.startsWith("video/")) return true
            if (mime.startsWith("image/")) return false
        }
        val ext = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return ext in setOf("mp4", "mkv", "webm", "3gp", "mov", "m4v")
    }

    private fun extensionOf(name: String?, mime: String?): String {
        val fromName = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (fromName.isNotBlank() && fromName.length <= 5 && fromName.all { it.isLetterOrDigit() }) return fromName
        return mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) } ?: "bin"
    }

    /** ينسخ ملفاً مختاراً من الجهاز إلى مجلد المتجر. */
    fun importUri(context: Context, uri: Uri): Boolean {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        val name = uri.lastPathSegment
        val target = File(mediaDir(context), "${UUID.randomUUID()}.${extensionOf(name, mime)}")
        return runCatching {
            resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return false
            val item = Item(target.absolutePath, isVideoName(name, mime))
            persist(context, items.value + item)
            true
        }.getOrElse {
            target.delete()
            false
        }
    }

    /** يضيف ملفاً جاهزاً داخل مجلد المتجر (مثل ما يرفعه الهاتف عبر QR). */
    fun addStoredFile(context: Context, file: File, isVideo: Boolean) {
        persist(context, items.value + Item(file.absolutePath, isVideo))
    }

    fun newTargetFile(context: Context, extension: String): File =
        File(mediaDir(context), "${UUID.randomUUID()}.$extension")

    fun clear(context: Context) {
        items.value.forEach { runCatching { File(it.path).delete() } }
        persist(context, emptyList())
    }

    fun remove(context: Context, path: String) {
        runCatching { File(path).delete() }
        persist(context, items.value.filterNot { it.path == path })
    }
}
