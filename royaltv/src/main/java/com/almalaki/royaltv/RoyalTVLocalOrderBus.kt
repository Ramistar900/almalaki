package com.almalaki.royaltv

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

data class RoyalTVLocalOrder(
    val id: String,
    val tableNumber: String,
    val details: String,
    val createdAt: Long,
    val broadcast: Boolean,
    val readyNotified: Boolean = false
)

/**
 * Durable local order storage. All cross-screen order events are handed to
 * the authenticated TCP peer outbox; no UDP order broadcast is permitted.
 */
object RoyalTVLocalOrderBus {
    private const val PREFS = "royal_tv_local_orders"
    private const val ORDERS_KEY = "orders"
    private const val MIGRATED_KEY = "orders_migrated_to_sqlite_v1"
    private const val ALERTS_ENABLED_KEY = "local_alerts_enabled"
    private const val INTERNET_ALERTS_KEY = "internet_alerts_enabled"
    private const val ORDER_SOUND_ENABLED_KEY = "order_sound_enabled"
    private const val LAST_SOUND_ORDER_ID_KEY = "last_sound_order_id"
    private val storeLock = Any()
    @Volatile private var storeInstance: RoyalTVLocalOrderStore? = null

    private fun store(context: Context): RoyalTVLocalOrderStore {
        storeInstance?.let { return it }
        return synchronized(storeLock) {
            storeInstance ?: RoyalTVLocalOrderStore(context.applicationContext).also {
                storeInstance = it
            }
        }
    }

    /** One-time idempotent migration from the former JSON preferences list. */
    private fun migrateLegacyOrders(context: Context, database: RoyalTVLocalOrderStore) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (preferences.getBoolean(MIGRATED_KEY, false)) return
        synchronized(storeLock) {
            if (preferences.getBoolean(MIGRATED_KEY, false)) return
            val raw = preferences.getString(ORDERS_KEY, "[]") ?: "[]"
            val legacyOrders = runCatching { org.json.JSONArray(raw) }.getOrNull()
            if (legacyOrders != null) {
                val migrated = buildList {
                    for (i in 0 until legacyOrders.length()) {
                        val item = legacyOrders.optJSONObject(i) ?: continue
                        val id = item.optString("id")
                        val table = item.optString("table")
                        if (id.isBlank() || table.isBlank()) continue
                        add(
                            RoyalTVLocalOrder(
                                id = id,
                                tableNumber = table,
                                details = item.optString("details"),
                                createdAt = item.optLong("created_at"),
                                broadcast = item.optBoolean("broadcast"),
                                readyNotified = false
                            )
                        )
                    }
                }
                database.insertAll(migrated)
            }
            check(preferences.edit().putBoolean(MIGRATED_KEY, true).commit()) {
                "تعذر حفظ حالة ترحيل الطلبات المحلية"
            }
        }
    }

    fun getOrders(context: Context): List<RoyalTVLocalOrder> {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        return database.listOrders()
    }

    fun addOrder(context: Context, table: String, details: String): RoyalTVLocalOrder {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        val order = RoyalTVLocalOrder(
            id = UUID.randomUUID().toString(),
            tableNumber = table.trim(),
            details = details.trim(),
            createdAt = System.currentTimeMillis(),
            broadcast = false
        )
        database.insert(order)
        return order
    }

    fun markBroadcast(context: Context, id: String) {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        database.markBroadcast(id)
    }

    fun markReadyNotified(context: Context, id: String) {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        database.markReadyNotified(id)
    }

    fun removeOrder(context: Context, id: String) {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        database.delete(id)
    }

    /** Idempotently materialize a peer order in this screen's local order list. */
    fun importPeerOrder(
        context: Context,
        id: String,
        table: String,
        details: String,
        createdAt: Long,
        readyNotified: Boolean
    ) {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        require(id.isNotBlank() && table.isNotBlank())
        database.insertIfAbsent(
            RoyalTVLocalOrder(
                id = id,
                tableNumber = table,
                details = details,
                createdAt = createdAt,
                broadcast = true,
                readyNotified = readyNotified
            )
        )
        if (readyNotified) database.markReadyNotified(id)
    }

    fun isLocalAlertsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(ALERTS_ENABLED_KEY, true)

    fun setLocalAlertsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(ALERTS_ENABLED_KEY, enabled).apply()
    }

    fun isInternetAlertsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(INTERNET_ALERTS_KEY, true)

    fun setInternetAlertsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(INTERNET_ALERTS_KEY, enabled).apply()
    }

    fun isOrderSoundEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(ORDER_SOUND_ENABLED_KEY, true)

    fun setOrderSoundEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(ORDER_SOUND_ENABLED_KEY, enabled).apply()
    }

    /** Plays once for each newly discovered internet-order high-water mark. */
    fun announceNewInternetOrders(context: Context, newestOrderId: Long) {
        if (newestOrderId <= 0L) return
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastPlayedId = preferences.getLong(LAST_SOUND_ORDER_ID_KEY, 0L)
        if (newestOrderId <= lastPlayedId) return
        if (!preferences.edit().putLong(LAST_SOUND_ORDER_ID_KEY, newestOrderId).commit()) return
        if (preferences.getBoolean(ORDER_SOUND_ENABLED_KEY, true)) {
            RoyalTVOrderAlertSound.play()
        }
    }

    fun playPeerOrderAlertSound(context: Context) {
        if (isOrderSoundEnabled(context)) RoyalTVOrderAlertSound.play()
    }

    suspend fun broadcastOrderReceived(context: Context, order: RoyalTVLocalOrder) =
        broadcastMessage(
            context,
            order,
            "LOCAL_ORDER_RECEIVED",
            "تم استلام طلب الطاولة ${order.tableNumber}"
        ) {
            markBroadcast(context.applicationContext, order.id)
        }

    suspend fun broadcastReady(context: Context, order: RoyalTVLocalOrder) =
        broadcastMessage(
            context,
            order,
            "LOCAL_ORDER_READY",
            "طلبك جاهز، يرجى التوجه للاستلام"
        ) {
            markReadyNotified(context.applicationContext, order.id)
        }

    private suspend fun broadcastMessage(
        context: Context,
        order: RoyalTVLocalOrder,
        messageType: String,
        message: String,
        onQueued: () -> Unit
    ) = withContext(Dispatchers.IO) {
        require(order.id.isNotBlank() && order.tableNumber.isNotBlank()) {
            "بيانات الطلب المحلي غير مكتملة"
        }
        val payload = JSONObject()
            .put("order_id", order.id)
            .put("table", order.tableNumber)
            .put("details", order.details)
            .put("message", message)
            .put("created_at", order.createdAt)
        val recipients = RoyalTVPeerTransport.sendToAll(
            context,
            messageType,
            payload,
            eventKey = "local-order:${order.id}:$messageType"
        )
        check(recipients > 0) {
            "لا توجد شاشة مقترنة لاستلام الطلب. اربط الشاشات أولاً عبر رمز التحقق."
        }
        onQueued()
    }
}


/** A short, non-intrusive notification tone for newly arrived orders. */
internal object RoyalTVOrderAlertSound {
    fun play() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 72)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 260)
            Handler(Looper.getMainLooper()).postDelayed(
                { runCatching { tone.release() } },
                600L
            )
        }
    }
}
