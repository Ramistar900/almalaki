package com.almalaki.royaltv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RoyalTVLocalOrder(
    val id: String,
    val tableNumber: String,
    val details: String,
    val createdAt: Long,
    val broadcast: Boolean,
    val readyNotified: Boolean = false
)

data class RoyalTVLocalOrderAlert(
    val id: String,
    val tableNumber: String,
    val message: String,
    val createdAt: Long
)

/**
 * Durable offline order storage and same-LAN notification transport.
 * The SQLite store replaces the former 200-row SharedPreferences list.
 */
object RoyalTVLocalOrderBus {
    private const val PREFS = "royal_tv_local_orders"
    private const val ORDERS_KEY = "orders"
    private const val MIGRATED_KEY = "orders_migrated_to_sqlite_v1"
    private const val ALERTS_ENABLED_KEY = "local_alerts_enabled"
    private const val INTERNET_ALERTS_KEY = "internet_alerts_enabled"
    private const val GROUP = "239.255.42.99"
    private const val PORT = 39873
    private const val MAGIC = "ROYAL_TV_LOCAL_ORDER_V1"
    private val running = AtomicBoolean(false)
    private val storeLock = Any()
    @Volatile private var storeInstance: RoyalTVLocalOrderStore? = null
    private var receiverJob: Job? = null
    private val _alerts = MutableStateFlow<RoyalTVLocalOrderAlert?>(null)
    val alerts: StateFlow<RoyalTVLocalOrderAlert?> = _alerts.asStateFlow()

    private fun store(context: Context): RoyalTVLocalOrderStore {
        storeInstance?.let { return it }
        return synchronized(storeLock) {
            storeInstance ?: RoyalTVLocalOrderStore(context.applicationContext).also {
                storeInstance = it
            }
        }
    }

    /**
     * One-time, idempotent migration from the previous JSON preference.
     * The migration marker is written only after the SQLite transaction commits.
     */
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

    fun removeOrder(context: Context, id: String) {
        val app = context.applicationContext
        val database = store(app)
        migrateLegacyOrders(app, database)
        database.delete(id)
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
            val app = context.applicationContext
            val database = store(app)
            migrateLegacyOrders(app, database)
            database.markReadyNotified(order.id)
        }

    private suspend fun broadcastMessage(
        context: Context,
        order: RoyalTVLocalOrder,
        messageType: String,
        message: String,
        onSent: () -> Unit
    ) = withContext(Dispatchers.IO) {
        require(order.id.isNotBlank() && order.tableNumber.isNotBlank()) {
            "بيانات الطلب المحلي غير مكتملة"
        }
        val json = JSONObject()
            .put("order_id", order.id)
            .put("table", order.tableNumber)
            .put("details", order.details)
            .put("message", message)
            .put("created_at", order.createdAt)
        val recipients = RoyalTVPeerTransport.sendToAll(
            context,
            messageType,
            json,
            eventKey = "local-order:${order.id}:$messageType"
        )
        check(recipients > 0) {
            "لا توجد شاشة مقترنة لاستلام الطلب. اربط الشاشات أولاً عبر رمز التحقق."
        }
        onSent()
    }

    /** Legacy UDP receiver intentionally disabled; all order events use authenticated TCP peers. */
    fun startReceiver(context: Context) = Unit

    fun stopReceiver() = Unit

    fun dismissAlert(id: String) {
        if (_alerts.value?.id == id) _alerts.value = null
    }
}
