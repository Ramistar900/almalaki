package com.almalaki.royaltv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val broadcast: Boolean
)

data class RoyalTVLocalOrderAlert(
    val id: String,
    val tableNumber: String,
    val message: String,
    val createdAt: Long
)

/**
 * Offline order persistence and same-LAN notification transport.
 * Only the table number and ready message are multicast; customer names,
 * prices and product details are deliberately kept local.
 */
object RoyalTVLocalOrderBus {
    private const val PREFS = "royal_tv_local_orders"
    private const val ORDERS_KEY = "orders"
    private const val ALERTS_ENABLED_KEY = "local_alerts_enabled"
    private const val INTERNET_ALERTS_KEY = "internet_alerts_enabled"
    private const val GROUP = "239.255.42.99"
    private const val PORT = 39873
    private const val MAGIC = "ROYAL_TV_LOCAL_ORDER_V1"
    private val running = AtomicBoolean(false)
    private var receiverJob: Job? = null
    private val _alerts = MutableStateFlow<RoyalTVLocalOrderAlert?>(null)
    val alerts: StateFlow<RoyalTVLocalOrderAlert?> = _alerts.asStateFlow()

    fun getOrders(context: Context): List<RoyalTVLocalOrder> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(ORDERS_KEY, "[]") ?: "[]"
        val array = runCatching { org.json.JSONArray(raw) }.getOrNull()
            ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(RoyalTVLocalOrder(
                    id = item.optString("id"),
                    tableNumber = item.optString("table"),
                    details = item.optString("details"),
                    createdAt = item.optLong("created_at"),
                    broadcast = item.optBoolean("broadcast")
                ))
            }
        }.sortedByDescending { it.createdAt }
    }

    fun addOrder(context: Context, table: String, details: String): RoyalTVLocalOrder {
        val order = RoyalTVLocalOrder(
            id = UUID.randomUUID().toString(),
            tableNumber = table.trim(),
            details = details.trim(),
            createdAt = System.currentTimeMillis(),
            broadcast = false
        )
        saveOrders(context, listOf(order) + getOrders(context))
        return order
    }

    fun markBroadcast(context: Context, id: String) {
        saveOrders(context, getOrders(context).map {
            if (it.id == id) it.copy(broadcast = true) else it
        })
    }

    fun removeOrder(context: Context, id: String) {
        saveOrders(context, getOrders(context).filterNot { it.id == id })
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

    suspend fun broadcastReady(context: Context, order: RoyalTVLocalOrder) =
        withContext(Dispatchers.IO) {
            val json = JSONObject()
                .put("magic", MAGIC)
                .put("id", order.id)
                .put("table", order.tableNumber)
                .put("message", "طلبك جاهز، يرجى التوجه للاستلام")
                .put("created_at", order.createdAt)
                .toString()
                .toByteArray(Charsets.UTF_8)
            val group = InetAddress.getByName(GROUP)
            MulticastSocket().use { socket ->
                socket.timeToLive = 1
                socket.broadcast = true
                socket.send(DatagramPacket(json, json.size, group, PORT))
            }
            markBroadcast(context.applicationContext, order.id)
        }

    fun startReceiver(context: Context) {
        if (!running.compareAndSet(false, true)) return
        val app = context.applicationContext
        receiverJob = CoroutineScope(Dispatchers.IO).launch {
            val wifi = app.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = runCatching {
                wifi?.createMulticastLock("royal-tv-local-orders")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()
            try {
                MulticastSocket(PORT).use { socket ->
                    socket.soTimeout = 1_000
                    val group = InetAddress.getByName(GROUP)
                    socket.joinGroup(group)
                    val buffer = ByteArray(4096)
                    while (isActive && running.get()) {
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            socket.receive(packet)
                            val json = JSONObject(String(packet.data, packet.offset, packet.length, Charsets.UTF_8))
                            if (json.optString("magic") != MAGIC) continue
                            if (!isLocalAlertsEnabled(app)) continue
                            val id = json.optString("id")
                            if (id.isBlank()) continue
                            _alerts.value = RoyalTVLocalOrderAlert(
                                id = id,
                                tableNumber = json.optString("table"),
                                message = json.optString("message", "طلب جاهز"),
                                createdAt = json.optLong("created_at")
                            )
                        } catch (_: SocketTimeoutException) {
                            // Keep the receiver responsive to stop requests.
                        } catch (_: Exception) {
                            // Ignore malformed or unrelated local multicast packets.
                        }
                    }
                    runCatching { socket.leaveGroup(group) }
                }
            } finally {
                runCatching { lock?.release() }
                running.set(false)
            }
        }
    }

    fun stopReceiver() {
        running.set(false)
        receiverJob?.cancel()
        receiverJob = null
    }

    fun dismissAlert(id: String) {
        if (_alerts.value?.id == id) _alerts.value = null
    }

    private fun saveOrders(context: Context, orders: List<RoyalTVLocalOrder>) {
        val array = org.json.JSONArray()
        orders.take(200).forEach { order ->
            array.put(JSONObject()
                .put("id", order.id)
                .put("table", order.tableNumber)
                .put("details", order.details)
                .put("created_at", order.createdAt)
                .put("broadcast", order.broadcast))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(ORDERS_KEY, array.toString()).apply()
    }
}
