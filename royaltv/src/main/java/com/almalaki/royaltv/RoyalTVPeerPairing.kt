package com.almalaki.royaltv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

internal data class RoyalTVPrimaryDiscovery(
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val port: Int
)

internal data class RoyalTVIncomingPairRequest(
    val requestId: String,
    val peerId: String,
    val peerName: String,
    val verificationCode: String
)

internal data class RoyalTVOutgoingPairConfirmation(
    val requestId: String,
    val primaryName: String,
    val verificationCode: String
)

/**
 * First-time peer enrollment over TCP.
 *
 * UDP is used only to announce the primary's endpoint. The actual enrollment
 * uses ephemeral P-256 ECDH, nonces, a six-digit SAS, mutual user confirmation,
 * and an authenticated confirmation proof. No order data travels over UDP.
 */
internal object RoyalTVPeerPairing {
    private const val DISCOVERY_GROUP = "239.255.42.100"
    private const val DISCOVERY_PORT = 39874
    private const val TCP_PORT = 39875
    private const val PROTOCOL = "ROYAL_TV_PEER_V2"
    private const val ROLE_PREFS = "royal_tv_peer_role"
    private const val ROLE_KEY = "role"
    private const val SOCKET_TIMEOUT_MS = 120_000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val incomingApprovals = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val outgoingApprovals = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val _discoveries = MutableStateFlow<List<RoyalTVPrimaryDiscovery>>(emptyList())
    val discoveries: StateFlow<List<RoyalTVPrimaryDiscovery>> = _discoveries.asStateFlow()
    private val _incoming = MutableStateFlow<RoyalTVIncomingPairRequest?>(null)
    val incoming: StateFlow<RoyalTVIncomingPairRequest?> = _incoming.asStateFlow()
    private val _outgoing = MutableStateFlow<RoyalTVOutgoingPairConfirmation?>(null)
    val outgoing: StateFlow<RoyalTVOutgoingPairConfirmation?> = _outgoing.asStateFlow()
    private val _primaryStatus = MutableStateFlow("لم يتم تشغيل الشاشة الأساسية بعد.")
    val primaryStatus: StateFlow<String> = _primaryStatus.asStateFlow()
    private var primaryJob: Job? = null
    private var discoveryJob: Job? = null
    private var server: ServerSocket? = null
    private val activePeerSockets: MutableSet<Socket> =
        Collections.newSetFromMap(ConcurrentHashMap<Socket, Boolean>())

    fun startPrimary(context: Context) {
        val app = context.applicationContext
        check(RoyalTVDeviceAuthManager.pairedRestaurantId(app).isNullOrBlank().not()) {
            "اربط الشاشة الأساسية بمتجر صالح أولاً."
        }
        if (isSecondary(app)) {
            RoyalTVPeerTransport.stopSecondary()
            RoyalTVPeerStore(app).use { it.clearAllPeers() }
            RoyalTVStoreSync.clearPeerSnapshot(app)
        } else {
            RoyalTVPeerTransport.stopSecondary()
        }
        stopDiscovery()
        val activeTenantId = RoyalTVDeviceAuthManager.pairedRestaurantId(app).orEmpty()
        RoyalTVPeerStore(app).use { store ->
            store.peers().filter { it.tenantId != activeTenantId }
                .forEach { stalePeer -> store.revokePeer(stalePeer.peerId) }
        }
        app.getSharedPreferences(ROLE_PREFS, Context.MODE_PRIVATE).edit()
            .putString(ROLE_KEY, "primary").apply()
        if (primaryJob?.isActive == true) return
        primaryJob = scope.launch {
            var listener: ServerSocket? = null
            var advertJob: Job? = null
            try {
                val opened = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(TCP_PORT))
                    soTimeout = 1_000
                }
                listener = opened
                server = opened
                _primaryStatus.value = "الشاشة الأساسية جاهزة لاستقبال طلبات الاقتران."
                advertJob = launch { advertisePrimary(app) }
                while (isActive) {
                    try {
                        val socket = opened.accept()
                        activePeerSockets.add(socket)
                        launch {
                            try {
                                handleIncoming(app, socket)
                            } finally {
                                activePeerSockets.remove(socket)
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Allows cooperative shutdown.
                    }
                }
            } catch (error: Exception) {
                _primaryStatus.value = error.message
                    ?: "تعذر تشغيل خادم الاقتران المحلي."
            } finally {
                advertJob?.cancel()
                runCatching { listener?.close() }
                server = null
                if (!isActive) _primaryStatus.value = "تم إيقاف الشاشة الأساسية."
            }
        }
    }

    fun startSecondary(context: Context) {
        val app = context.applicationContext
        if (isPrimary(app)) {
            stopPrimary()
            RoyalTVPeerStore(app).use { it.clearAllPeers() }
            RoyalTVStoreSync.clearPeerSnapshot(app)
        } else {
            stopPrimary()
        }
        app.getSharedPreferences(ROLE_PREFS, Context.MODE_PRIVATE).edit()
            .putString(ROLE_KEY, "secondary").apply()
        RoyalTVPeerTransport.startSecondary(app)
    }

    fun isPrimary(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(ROLE_PREFS, Context.MODE_PRIVATE)
            .getString(ROLE_KEY, null) == "primary"

    fun isSecondary(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(ROLE_PREFS, Context.MODE_PRIVATE)
            .getString(ROLE_KEY, null) == "secondary"

    fun clearRole(context: Context) {
        val app = context.applicationContext
        stopPrimary()
        RoyalTVPeerTransport.stopSecondary()
        app.getSharedPreferences(ROLE_PREFS, Context.MODE_PRIVATE).edit()
            .remove(ROLE_KEY).apply()
        RoyalTVPeerStore(app).use { it.clearAllPeers() }
        RoyalTVStoreSync.clearPeerSnapshot(app)
    }

    fun startSavedRole(context: Context) {
        when (context.applicationContext.getSharedPreferences(ROLE_PREFS, Context.MODE_PRIVATE)
            .getString(ROLE_KEY, null)) {
            "primary" -> startPrimary(context)
            "secondary" -> startSecondary(context)
        }
    }

    fun stopPrimary() {
        primaryJob?.cancel()
        primaryJob = null
        runCatching { server?.close() }
        server = null
        activePeerSockets.forEach { runCatching { it.close() } }
        activePeerSockets.clear()
        _primaryStatus.value = "تم إيقاف الشاشة الأساسية."
        incomingApprovals.values.forEach { it.complete(false) }
        incomingApprovals.clear()
        _incoming.value = null
    }

    fun startDiscovery(context: Context) {
        if (discoveryJob?.isActive == true) return
        val app = context.applicationContext
        discoveryJob = scope.launch {
            val found = linkedMapOf<String, Pair<RoyalTVPrimaryDiscovery, Long>>()
            val wifi = app.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val multicastLock = runCatching {
                wifi?.createMulticastLock("royal-tv-peer-discovery")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()
            try {
                MulticastSocket(DISCOVERY_PORT).use { socket ->
                    socket.soTimeout = 1_000
                    val group = InetAddress.getByName(DISCOVERY_GROUP)
                    socket.joinGroup(group)
                    val buffer = ByteArray(2048)
                    while (isActive) {
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            socket.receive(packet)
                            val json = JSONObject(
                                String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                            )
                            if (json.optString("protocol") != PROTOCOL ||
                                json.optString("type") != "PRIMARY" ||
                                json.optInt("port") != TCP_PORT) continue
                            val id = json.optString("device_id")
                            val name = json.optString("device_name")
                            if (id.isBlank() || name.isBlank() || id.length > 80 || name.length > 80) continue
                            found[id] = RoyalTVPrimaryDiscovery(
                                id, name, packet.address.hostAddress ?: continue, TCP_PORT
                            ) to System.currentTimeMillis()
                            _discoveries.value = found.values.map { it.first }
                        } catch (_: SocketTimeoutException) {
                            // Expire stale announcements.
                            val cutoff = System.currentTimeMillis() - 12_000L
                            found.entries.removeAll { it.value.second < cutoff }
                            _discoveries.value = found.values.map { it.first }
                        } catch (_: Exception) {
                            // Ignore malformed discovery packets.
                        }
                    }
                    runCatching { socket.leaveGroup(group) }
                }
            } catch (_: Exception) {
                _discoveries.value = emptyList()
            } finally {
                runCatching { multicastLock?.release() }
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        _discoveries.value = emptyList()
    }

    fun approveIncoming(requestId: String, approved: Boolean) {
        incomingApprovals[requestId]?.complete(approved)
    }

    fun confirmOutgoing(requestId: String, confirmed: Boolean) {
        outgoingApprovals[requestId]?.complete(confirmed)
    }

    suspend fun requestPairing(context: Context, primary: RoyalTVPrimaryDiscovery) =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            // شاشة مقترنة مسبقاً وما زالت محفوظة: لا نطلب رمز تحقق جديداً في كل مرة.
            if (primary.deviceId.isNotBlank() && !isPrimary(app) &&
                RoyalTVPeerStore(app).use { it.peer(primary.deviceId) != null }
            ) {
                startSecondary(app)
                return@withContext
            }
            val requestId = UUID.randomUUID().toString()
            val localId = RoyalTVDeviceIdentity.getDeviceId(app)
            val localName = RoyalTVDeviceIdentity.getDeviceName(app)
            val ephemeral = RoyalTVPeerSecurity.newEphemeralKey()
            val initiatorNonce = RoyalTVPeerSecurity.newNonce()
            if (isSecondary(app)) RoyalTVPeerTransport.stopSecondary()
            try {
                Socket().use { socket ->
                socket.connect(InetSocketAddress(primary.host, primary.port), 10_000)
                socket.soTimeout = SOCKET_TIMEOUT_MS
                val input = DataInputStream(socket.getInputStream())
                val output = DataOutputStream(socket.getOutputStream())
                writeFrame(output, JSONObject()
                    .put("protocol", PROTOCOL)
                    .put("type", "PAIR_REQUEST")
                    .put("request_id", requestId)
                    .put("device_id", localId)
                    .put("device_name", localName.take(80))
                    .put("public_key", ephemeral.publicKey)
                    .put("nonce", initiatorNonce))
                val challenge = readFrame(input)
                check(challenge.optString("type") == "PAIR_CHALLENGE") {
                    "رفضت الشاشة الأساسية طلب الاقتران"
                }
                val responderPublic = challenge.getString("public_key")
                val responderNonce = challenge.getString("nonce")
                val primaryId = challenge.getString("device_id")
                val tenantId = challenge.getString("restaurant_id")
                require(tenantId.isNotBlank()) { "الشاشة الأساسية غير مرتبطة بمتجر صالح" }
                if (primary.deviceId.isNotBlank()) {
                    check(primaryId == primary.deviceId) { "هوية الشاشة الأساسية لا تطابق الجهاز المكتشف" }
                }
                val key = RoyalTVPeerSecurity.deriveKey(
                    ephemeral.keyPair.private, responderPublic,
                    initiatorNonce, responderNonce, localId, primaryId, tenantId
                )
                val sas = RoyalTVPeerSecurity.verificationCode(
                    key, localId, primaryId, initiatorNonce, responderNonce,
                    ephemeral.publicKey, responderPublic, tenantId
                )
                val approval = CompletableDeferred<Boolean>()
                outgoingApprovals[requestId] = approval
                _outgoing.value = RoyalTVOutgoingPairConfirmation(
                    requestId, primary.deviceName, sas
                )
                try {
                    val confirmed = withTimeoutOrNull(SOCKET_TIMEOUT_MS.toLong()) {
                        approval.await()
                    } ?: false
                    if (!confirmed) {
                        writeFrame(output, JSONObject().put("type", "PAIR_REJECT"))
                        error("تم إلغاء الاقتران من الشاشة التابعة")
                    }
                    writeFrame(output, JSONObject()
                        .put("type", "PAIR_CONFIRM")
                        .put("proof", RoyalTVPeerSecurity.proof(key, "client-confirm", "$responderNonce:$tenantId")))
                    val accepted = readFrame(input)
                    check(accepted.optString("type") == "PAIR_ACCEPT" &&
                        RoyalTVPeerSecurity.verifyProof(
                            key, "server-accept", "$initiatorNonce:$tenantId", accepted.optString("proof")
                        )
                    ) { "لم تعتمد الشاشة الأساسية الاقتران" }
                    RoyalTVPeerStore(app).use { store ->
                        // A secondary is bound to one primary only. Replacing
                        // it clears old peer queues so data cannot cross stores.
                        store.peers().forEach { oldPeer -> store.revokePeer(oldPeer.peerId) }
                        store.savePeer(
                            primaryId,
                            primary.deviceName,
                            RoyalTVPeerSecurity.wrapKey(key),
                            primary.host,
                            primary.port,
                            tenantId
                        )
                    }
                    RoyalTVStoreSync.clearPeerSnapshot(app)
                    startSecondary(app)
                } finally {
                    key.fill(0)
                    outgoingApprovals.remove(requestId)
                    _outgoing.value = null
                }
                }
            } finally {
                if (isSecondary(app)) startDiscovery(app)
            }
        }

    private suspend fun advertisePrimary(context: Context) {
        val payload = JSONObject()
            .put("protocol", PROTOCOL)
            .put("type", "PRIMARY")
            .put("device_id", RoyalTVDeviceIdentity.getDeviceId(context))
            .put("device_name", RoyalTVDeviceIdentity.getDeviceName(context).take(80))
            .put("port", TCP_PORT)
            .toString().toByteArray(Charsets.UTF_8)
        while (scope.isActive && primaryJob?.isActive == true) {
            runCatching {
                MulticastSocket().use { socket ->
                    socket.timeToLive = 1
                    val packet = DatagramPacket(
                        payload, payload.size, InetAddress.getByName(DISCOVERY_GROUP), DISCOVERY_PORT
                    )
                    socket.send(packet)
                }
            }
            delay(3_000L)
        }
    }

    private suspend fun handleIncoming(context: Context, socket: Socket) {
        socket.use { connection ->
            connection.soTimeout = SOCKET_TIMEOUT_MS
            val input = DataInputStream(connection.getInputStream())
            val output = DataOutputStream(connection.getOutputStream())
            var sessionKey: ByteArray? = null
            var requestId: String? = null
            try {
                val request = readFrame(input)
                if (request.optString("protocol") == PROTOCOL &&
                    request.optString("type") == "PEER_AUTH"
                ) {
                    RoyalTVPeerTransport.serveAuthenticated(context, connection, request, input, output)
                    return
                }
                check(request.optString("protocol") == PROTOCOL &&
                    request.optString("type") == "PAIR_REQUEST") { "طلب اقتران غير صالح" }
                val peerId = request.getString("device_id")
                val peerName = request.getString("device_name").take(80)
                val peerPublic = request.getString("public_key")
                val initiatorNonce = request.getString("nonce")
                val tenantId = RoyalTVDeviceAuthManager.pairedRestaurantId(context)
                    ?: throw SecurityException("الشاشة الأساسية غير مرتبطة بمتجر صالح")
                val currentRequestId = request.getString("request_id")
                UUID.fromString(currentRequestId)
                require(incomingApprovals.size < 1) { "هناك طلب اقتران آخر قيد المراجعة" }
                requestId = currentRequestId
                require(peerId.isNotBlank() && peerId != RoyalTVDeviceIdentity.getDeviceId(context))
                require(peerName.isNotBlank() && initiatorNonce.length in 32..128)
                val ephemeral = RoyalTVPeerSecurity.newEphemeralKey()
                val responderNonce = RoyalTVPeerSecurity.newNonce()
                val localId = RoyalTVDeviceIdentity.getDeviceId(context)
                val key = RoyalTVPeerSecurity.deriveKey(
                    ephemeral.keyPair.private, peerPublic,
                    initiatorNonce, responderNonce, peerId, localId, tenantId
                )
                sessionKey = key
                val sas = RoyalTVPeerSecurity.verificationCode(
                    key, peerId, localId, initiatorNonce, responderNonce,
                    peerPublic, ephemeral.publicKey, tenantId
                )
                writeFrame(output, JSONObject()
                    .put("type", "PAIR_CHALLENGE")
                    .put("device_id", localId)
                    .put("restaurant_id", tenantId)
                    .put("public_key", ephemeral.publicKey)
                    .put("nonce", responderNonce))
                val deferred = CompletableDeferred<Boolean>()
                incomingApprovals[currentRequestId] = deferred
                _incoming.value = RoyalTVIncomingPairRequest(currentRequestId, peerId, peerName, sas)
                val clientConfirmation = readFrame(input)
                if (clientConfirmation.optString("type") != "PAIR_CONFIRM" ||
                    !RoyalTVPeerSecurity.verifyProof(
                        key, "client-confirm", "$responderNonce:$tenantId",
                        clientConfirmation.optString("proof")
                    )
                ) {
                    writeFrame(output, JSONObject().put("type", "PAIR_REJECT"))
                    return
                }
                val approved = withTimeoutOrNull(SOCKET_TIMEOUT_MS.toLong()) {
                    deferred.await()
                } ?: false
                if (!approved) {
                    writeFrame(output, JSONObject().put("type", "PAIR_REJECT"))
                    return
                }
                RoyalTVPeerStore(context).use {
                    it.savePeer(
                        peerId,
                        peerName,
                        RoyalTVPeerSecurity.wrapKey(key),
                        connection.inetAddress.hostAddress.orEmpty(),
                        TCP_PORT,
                        tenantId
                    )
                }
                // Immediately seed a newly paired display from the primary's
                // last authorized cache, even when the internet is temporarily down.
                RoyalTVStoreSync.loadCachedSnapshot(context)?.let { cached ->
                    RoyalTVPeerTransport.sendStoreSnapshotToAll(context, cached)
                }
                writeFrame(output, JSONObject()
                    .put("type", "PAIR_ACCEPT")
                    .put("proof", RoyalTVPeerSecurity.proof(key, "server-accept", "$initiatorNonce:$tenantId")))
            } catch (_: Exception) {
                // A failed or timed-out enrollment never creates a trusted peer.
                runCatching { writeFrame(output, JSONObject().put("type", "PAIR_REJECT")) }
            } finally {
                sessionKey?.fill(0)
                requestId?.let { incomingApprovals.remove(it) }
                _incoming.value = null
            }
        }
    }

    private fun writeFrame(output: DataOutputStream, json: JSONObject) {
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size in 2..16_384) { "حجم رسالة الاقتران غير صالح" }
        output.writeInt(bytes.size)
        output.write(bytes)
        output.flush()
    }

    private fun readFrame(input: DataInputStream): JSONObject {
        val length = try {
            input.readInt()
        } catch (error: EOFException) {
            throw EOFException("انقطع اتصال الاقتران")
        }
        require(length in 2..16_384) { "حجم رسالة الاقتران غير صالح" }
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return JSONObject(String(bytes, Charsets.UTF_8))
    }
}
