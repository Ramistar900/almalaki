package com.almalaki.royaltv

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.util.UUID

/**
 * Authenticated TCP transport for paired local screens.
 *
 * Every outgoing event is committed to SQLite before it is sent. The receiver
 * commits its UUID and payload before ACK. Retries therefore survive process
 * restarts and duplicate deliveries are idempotent.
 */
internal object RoyalTVPeerTransport {
    private const val PROTOCOL = "ROYAL_TV_PEER_V2"
    private const val SOCKET_TIMEOUT_MS = 30_000
    private const val MAX_FRAME_BYTES = 2 * 1024 * 1024
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var secondaryJob: Job? = null
    @Volatile private var secondarySocket: Socket? = null
    private val _inbound = kotlinx.coroutines.flow.MutableStateFlow<List<RoyalTVPeerInboundMessage>>(emptyList())
    val inbound: kotlinx.coroutines.flow.StateFlow<List<RoyalTVPeerInboundMessage>> = _inbound
    private val _connectionStatus = kotlinx.coroutines.flow.MutableStateFlow("لم يبدأ الاتصال بالشاشة الأساسية.")
    val connectionStatus: kotlinx.coroutines.flow.StateFlow<String> = _connectionStatus

    fun refreshInbox(context: Context) {
        val app = context.applicationContext
        scope.launch {
            _inbound.value = RoyalTVPeerStore(app).use { store ->
                store.pendingInbox().map { message ->
                    message.copy(
                        payload = runCatching {
                            RoyalTVDeviceAuthManager.decryptLocalPayload(
                                JSONObject(message.payload).getString("encrypted")
                            )
                        }.getOrElse {
                            JSONObject().put(
                                "message",
                                "تعذر فك تشفير رسالة محلية محفوظة. تحقق من سلامة مفاتيح هذا الجهاز."
                            ).toString()
                        }
                    )
                }
            }
        }
    }

    fun markInboxHandled(context: Context, messageId: String) {
        val app = context.applicationContext
        scope.launch {
            RoyalTVPeerStore(app).use { it.markInboxHandled(messageId) }
            refreshInbox(app)
        }
    }

    suspend fun sendStoreSnapshotToAll(context: Context, snapshot: RoyalTVStoreSnapshot): Int =
        withContext(Dispatchers.IO) {
            sendToAll(context, "STORE_SNAPSHOT", RoyalTVStoreSync.serializeSnapshot(snapshot))
        }

    fun sendToAll(
        context: Context,
        messageType: String,
        payload: JSONObject,
        eventKey: String? = null
    ): Int {
        require(messageType.matches(Regex("^[A-Z0-9_]{1,40}$")))
        val app = context.applicationContext
        return RoyalTVPeerStore(app).use { store ->
            val primaryRole = RoyalTVPeerPairing.isPrimary(app)
            val activeTenantId = if (primaryRole) {
                RoyalTVDeviceAuthManager.pairedRestaurantId(app)
            } else null
            val peers = store.peers().filter { peer ->
                (!primaryRole || (!activeTenantId.isNullOrBlank() && peer.tenantId == activeTenantId)) &&
                    when (messageType) {
                    "LOCAL_ORDER_RECEIVED", "LOCAL_ORDER_READY" -> peer.localAlertsEnabled
                    "INTERNET_ORDER" -> peer.internetAlertsEnabled
                    else -> true
                }
            }
            peers.forEach { peer ->
                val encryptedAtRest = RoyalTVDeviceAuthManager.encryptLocalPayload(payload.toString())
                val storedPayload = JSONObject().put("encrypted", encryptedAtRest)
                if (eventKey == null) store.enqueue(peer.peerId, messageType, storedPayload)
                else store.enqueueOnce(peer.peerId, eventKey, messageType, storedPayload)
            }
            peers.size
        }
    }

    fun sendToPeer(
        context: Context,
        peerId: String,
        messageType: String,
        payload: JSONObject,
        eventKey: String
    ): Boolean {
        require(messageType.matches(Regex("^[A-Z0-9_]{1,40}$")))
        val app = context.applicationContext
        if (!RoyalTVPeerPairing.isPrimary(app)) return false
        val tenantId = RoyalTVDeviceAuthManager.pairedRestaurantId(app)
            ?: return false
        return RoyalTVPeerStore(app).use { store ->
            val peer = store.peer(peerId) ?: return@use false
            if (peer.tenantId != tenantId) return@use false
            val encrypted = RoyalTVDeviceAuthManager.encryptLocalPayload(payload.toString())
            val storedPayload = JSONObject().put("encrypted", encrypted)
            val inserted = store.enqueueOnce(peerId, eventKey, messageType, storedPayload)
            inserted || store.hasPendingMessageType(peerId, messageType) ||
                store.enqueueOnce(
                    peerId,
                    "$eventKey:retry:${UUID.randomUUID()}",
                    messageType,
                    storedPayload
                )
        }
    }

    fun relayToOtherPeers(
        context: Context,
        sourcePeerId: String,
        sourceMessageId: String,
        messageType: String,
        payload: JSONObject
    ): Int {
        if (!RoyalTVPeerPairing.isPrimary(context)) return 0
        val app = context.applicationContext
        return RoyalTVPeerStore(app).use { store ->
            val activeTenantId = RoyalTVDeviceAuthManager.pairedRestaurantId(app)
            val peers = store.peers().filter { peer ->
                peer.peerId != sourcePeerId &&
                    peer.tenantId == activeTenantId && when (messageType) {
                    "LOCAL_ORDER_RECEIVED", "LOCAL_ORDER_READY" -> peer.localAlertsEnabled
                    "INTERNET_ORDER" -> peer.internetAlertsEnabled
                    else -> true
                }
            }
            peers.forEach { peer ->
                store.enqueueOnce(
                    peer.peerId,
                    "relay:$sourcePeerId:$sourceMessageId:$messageType",
                    messageType,
                    JSONObject().put(
                        "encrypted",
                        RoyalTVDeviceAuthManager.encryptLocalPayload(payload.toString())
                    )
                )
            }
            peers.size
        }
    }

    suspend fun serveAuthenticated(
        context: Context,
        socket: Socket,
        firstFrame: JSONObject,
        input: DataInputStream,
        output: DataOutputStream
    ) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val peerId = firstFrame.optString("device_id")
        val nonce = firstFrame.optString("nonce")
        val peer = RoyalTVPeerStore(app).use { it.peer(peerId) }
            ?: throw SecurityException("هذه الشاشة غير مقترنة")
        if (RoyalTVPeerPairing.isPrimary(app)) {
            val activeTenantId = RoyalTVDeviceAuthManager.pairedRestaurantId(app)
            if (activeTenantId.isNullOrBlank() || peer.tenantId != activeTenantId) {
                throw SecurityException("تم تغيير المتجر المرتبط؛ أعد اقتران هذه الشاشة")
            }
        }
        val key = RoyalTVPeerSecurity.unwrapKey(peer.wrappedKey)
        try {
            if (firstFrame.optString("protocol") != PROTOCOL ||
                firstFrame.optString("type") != "PEER_AUTH" ||
                !RoyalTVPeerSecurity.verifyProof(
                    key, "client-auth", nonce, firstFrame.optString("proof")
                )
            ) throw SecurityException("فشل التحقق من هوية الشاشة التابعة")

            val serverNonce = RoyalTVPeerSecurity.newNonce()
            writeFrame(output, JSONObject()
                .put("type", "PEER_AUTH_OK")
                .put("nonce", serverNonce)
                .put("proof", RoyalTVPeerSecurity.proof(key, "server-auth", "$nonce:$serverNonce")))
            runSession(app, socket, input, output, peerId, key)
        } finally {
            key.fill(0)
        }
    }

    fun startSecondary(context: Context) {
        if (secondaryJob?.isActive == true) return
        val app = context.applicationContext
        RoyalTVPeerPairing.startDiscovery(app)
        secondaryJob = scope.launch {
            val localId = RoyalTVDeviceIdentity.getDeviceId(app)
            while (isActive) {
                val primary = runCatching {
                    RoyalTVPeerStore(app).use { store ->
                        val paired = store.peers()
                        val discovery = RoyalTVPeerPairing.discoveries.value
                        paired.firstNotNullOfOrNull { peer ->
                            val discovered = discovery.firstOrNull { it.deviceId == peer.peerId }
                            val endpoint = discovered ?: peer.remoteHost.takeIf { it.isNotBlank() }?.let {
                                RoyalTVPrimaryDiscovery(
                                    peer.peerId,
                                    peer.deviceName,
                                    it,
                                    peer.remotePort.takeIf { port -> port in 1..65535 } ?: 39875
                                )
                            }
                            endpoint?.let { peer to it }
                        }
                    }
                }.getOrNull()
                if (primary != null) {
                    val (peer, endpoint) = primary
                    _connectionStatus.value = "جارٍ الاتصال بالشاشة الأساسية: ${peer.deviceName}"
                    try {
                        val connection = Socket()
                        secondarySocket = connection
                        connection.use { socket ->
                            socket.connect(InetSocketAddress(endpoint.host, endpoint.port), 8_000)
                            socket.soTimeout = SOCKET_TIMEOUT_MS
                            val input = DataInputStream(socket.getInputStream())
                            val output = DataOutputStream(socket.getOutputStream())
                            val key = RoyalTVPeerSecurity.unwrapKey(peer.wrappedKey)
                            try {
                                val nonce = RoyalTVPeerSecurity.newNonce()
                                writeFrame(output, JSONObject()
                                    .put("protocol", PROTOCOL)
                                    .put("type", "PEER_AUTH")
                                    .put("device_id", localId)
                                    .put("nonce", nonce)
                                    .put("proof", RoyalTVPeerSecurity.proof(key, "client-auth", nonce)))
                                val response = readFrame(input)
                                if (response.optString("type") != "PEER_AUTH_OK") {
                                    throw SecurityException(
                                        response.optString("message", "رفضت الشاشة الأساسية الاتصال")
                                    )
                                }
                                val serverNonce = response.optString("nonce")
                                if (!RoyalTVPeerSecurity.verifyProof(
                                        key, "server-auth", "$nonce:$serverNonce",
                                        response.optString("proof")
                                    )
                                ) throw SecurityException("فشل التحقق من الشاشة الأساسية")
                                _connectionStatus.value = "متصل بالشاشة الأساسية: ${peer.deviceName}"
                                runSession(app, socket, input, output, peer.peerId, key)
                            } finally {
                                key.fill(0)
                            }
                        }
                        _connectionStatus.value = "انقطع الاتصال بالشاشة الأساسية؛ تتم إعادة المحاولة."
                        if (secondarySocket === connection) secondarySocket = null
                    } catch (error: Exception) {
                        val rejection = error.message.orEmpty()
                        if (rejection.contains("غير مقترنة") || rejection.contains("أعد اقتران")) {
                            RoyalTVPeerStore(app).use { it.revokePeer(peer.peerId) }
                            RoyalTVStoreSync.clearPeerSnapshot(app)
                            _connectionStatus.value = "ألغت الشاشة الأساسية هذا الاقتران؛ يمكنك اختيار شاشة أساسية جديدة."
                        } else {
                            _connectionStatus.value = "الشاشة الأساسية غير متاحة؛ يتم عرض آخر نسخة محفوظة."
                        }
                        delay(1_500L)
                    }
                } else {
                    _connectionStatus.value = "بانتظار ظهور الشاشة الأساسية على الشبكة؛ يتم عرض آخر نسخة محفوظة."
                    delay(1_000L)
                }
            }
        }
    }

    fun stopSecondary() {
        secondaryJob?.cancel()
        secondaryJob = null
        runCatching { secondarySocket?.close() }
        secondarySocket = null
        RoyalTVPeerPairing.stopDiscovery()
        _connectionStatus.value = "توقف الاتصال بالشاشة الأساسية."
    }

    private suspend fun runSession(
        context: Context,
        socket: Socket,
        input: DataInputStream,
        output: DataOutputStream,
        peerId: String,
        key: ByteArray
    ) = coroutineScope {
        val app = context.applicationContext
        val localId = RoyalTVDeviceIdentity.getDeviceId(app)
        socket.soTimeout = SOCKET_TIMEOUT_MS
        val writer = launch(Dispatchers.IO) {
            var lastPing = 0L
            while (isActive && !socket.isClosed) {
                val pending = RoyalTVPeerStore(app).use { it.pending(peerId, 50) }
                for (message in pending) {
                    if (RoyalTVPeerPairing.isPrimary(app)) {
                        val activeTenant = RoyalTVDeviceAuthManager.pairedRestaurantId(app)
                        val peerTenant = RoyalTVPeerStore(app).use { it.peer(peerId)?.tenantId }
                        if (activeTenant.isNullOrBlank() || activeTenant != peerTenant) {
                            throw SecurityException("تغير المتجر المرتبط بهذه الشاشة؛ أوقف النقل وأعد الاقتران")
                        }
                    }
                    val aad = associatedData(localId, peerId, message.id, message.sequence, message.messageType)
                    val stored = JSONObject(message.payload).getString("encrypted")
                    val clearPayload = RoyalTVDeviceAuthManager.decryptLocalPayload(stored)
                    val sealed = RoyalTVPeerSecurity.encrypt(
                        key, aad, clearPayload.toByteArray(Charsets.UTF_8)
                    )
                    val frame = JSONObject()
                        .put("type", "MESSAGE")
                        .put("from", localId)
                        .put("to", peerId)
                        .put("id", message.id)
                        .put("sequence", message.sequence)
                        .put("message_type", message.messageType)
                        .put("nonce", sealed.nonce)
                        .put("ciphertext", sealed.ciphertext)
                    RoyalTVPeerStore(app).use { it.markAttempt(message.id, message.attempts + 1) }
                    writeFrame(output, frame)
                }
                val now = System.currentTimeMillis()
                if (now - lastPing >= 10_000L) {
                    writeFrame(output, JSONObject().put("type", "PING").put("at", now))
                    lastPing = now
                }
                delay(500L)
            }
        }

        try {
            refreshInbox(app)
            while (isActive && !socket.isClosed) {
                val frame = try {
                    readFrame(input)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                when (frame.optString("type")) {
                    "PING" -> writeFrame(output, JSONObject().put("type", "PONG").put("at", frame.optLong("at")))
                    "PONG" -> Unit
                    "ACK" -> {
                        val id = frame.optString("id")
                        val sequence = frame.optLong("sequence", -1L)
                        if (sequence > 0L && RoyalTVPeerSecurity.verifyProof(
                                key, "ack", "$id:$sequence", frame.optString("proof")
                            )
                        ) {
                            val acknowledgedType = RoyalTVPeerStore(app).use {
                                it.acknowledge(peerId, id, sequence)
                            }
                            if (acknowledgedType == "PEER_REVOKE" && RoyalTVPeerPairing.isPrimary(app)) {
                                RoyalTVPeerStore(app).use { it.revokePeer(peerId) }
                                runCatching { socket.close() }
                                break
                            }
                        }
                    }
                    "MESSAGE" -> {
                        if (frame.optString("from") != peerId || frame.optString("to") != localId) {
                            throw SecurityException("وجهة الرسالة أو مصدرها غير صحيح")
                        }
                        val id = frame.optString("id")
                        UUID.fromString(id)
                        val sequence = frame.optLong("sequence", -1L)
                        val messageType = frame.optString("message_type")
                        if (RoyalTVPeerPairing.isPrimary(app)) {
                            val activeTenant = RoyalTVDeviceAuthManager.pairedRestaurantId(app)
                            val peerTenant = RoyalTVPeerStore(app).use { it.peer(peerId)?.tenantId }
                            if (activeTenant.isNullOrBlank() || activeTenant != peerTenant) {
                                throw SecurityException("تغير المتجر المرتبط بهذه الشاشة؛ أوقف النقل وأعد الاقتران")
                            }
                        }
                        require(sequence > 0L && messageType in setOf(
                            "LOCAL_ORDER_RECEIVED", "LOCAL_ORDER_READY",
                            "INTERNET_ORDER", "STORE_SNAPSHOT", "UPDATE_ORDER_STATUS", "PEER_REVOKE"
                        ))
                        if (messageType == "UPDATE_ORDER_STATUS" && !RoyalTVPeerPairing.isPrimary(app)) {
                            throw SecurityException("لا تملك هذه الشاشة صلاحية تنفيذ تحديث حالة الطلب")
                        }
                        if (messageType == "PEER_REVOKE" && !RoyalTVPeerPairing.isSecondary(app)) {
                            throw SecurityException("لا يسمح للشاشة التابعة بإلغاء اقتران الشاشة الأساسية")
                        }
                        if (messageType == "STORE_SNAPSHOT" && !RoyalTVPeerPairing.isSecondary(app)) {
                            throw SecurityException("نسخة المتجر مخصصة للشاشات التابعة")
                        }
                        val aad = associatedData(peerId, localId, id, sequence, messageType)
                        val clear = RoyalTVPeerSecurity.decrypt(
                            key, aad, frame.getString("nonce"), frame.getString("ciphertext")
                        )
                        val payload = String(clear, Charsets.UTF_8)
                        clear.fill(0)
                        val accepted = RoyalTVPeerStore(app).use {
                            it.acceptIncoming(
                                peerId, id, sequence, messageType,
                                JSONObject().put(
                                    "encrypted",
                                    RoyalTVDeviceAuthManager.encryptLocalPayload(payload)
                                ).toString()
                            )
                        }
                        // ACK is sent only after durable inbox commit (or an already committed duplicate).
                        val alreadyCommitted = !accepted && runCatching {
                            RoyalTVPeerStore(app).use { store ->
                                store.pendingInbox(500).any { it.id == id } ||
                                    store.peer(peerId)?.lastIncomingSequence?.let { it >= sequence } == true
                            }
                        }.getOrDefault(false)
                        if (accepted || alreadyCommitted) {
                            if (RoyalTVPeerPairing.isPrimary(app) &&
                                messageType == "UPDATE_ORDER_STATUS"
                            ) {
                                val unhandled = RoyalTVPeerStore(app).use { store ->
                                    store.inboxMessage(id)
                                }
                                if (unhandled != null) {
                                    val command = JSONObject(
                                        RoyalTVDeviceAuthManager.decryptLocalPayload(
                                            JSONObject(unhandled.payload).getString("encrypted")
                                        )
                                    )
                                    try {
                                        RoyalTVStoreSync.updateOrderStatus(
                                            app,
                                            command.optLong("order_id"),
                                            command.optString("status")
                                        )
                                    } catch (error: SecurityException) {
                                        throw error
                                    } catch (error: Exception) {
                                        val terminal = error.message in setOf(
                                            "الطلب غير موجود أو أُغلق مسبقاً.",
                                            "حالة الطلب المطلوبة غير صالحة.",
                                            "لا يمكن نقل الطلب إلى هذه الحالة من حالته الحالية."
                                        )
                                        if (!terminal) throw error
                                    }
                                    // Success and terminal conflicts are both final for this command.
                                    RoyalTVPeerStore(app).use { it.markInboxHandled(id) }
                                }
                            }
                            if (RoyalTVPeerPairing.isPrimary(app) &&
                                messageType in setOf("LOCAL_ORDER_RECEIVED", "LOCAL_ORDER_READY", "INTERNET_ORDER")
                            ) {
                                RoyalTVPeerTransport.relayToOtherPeers(
                                    app, peerId, id, messageType, JSONObject(payload)
                                )
                            }
                            writeFrame(output, JSONObject()
                                .put("type", "ACK")
                                .put("id", id)
                                .put("sequence", sequence)
                                .put("proof", RoyalTVPeerSecurity.proof(key, "ack", "$id:$sequence")))
                            refreshInbox(app)
                        }
                    }
                    else -> throw SecurityException("نوع رسالة محلية غير معروف")
                }
            }
        } finally {
            writer.cancelAndJoin()
        }
    }

    private fun associatedData(
        senderId: String,
        recipientId: String,
        messageId: String,
        sequence: Long,
        messageType: String
    ): ByteArray =
        "$PROTOCOL|$senderId|$recipientId|$messageId|$sequence|$messageType"
            .toByteArray(Charsets.UTF_8)

    private fun writeFrame(output: DataOutputStream, json: JSONObject) {
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size in 2..MAX_FRAME_BYTES)
        synchronized(output) {
            output.writeInt(bytes.size)
            output.write(bytes)
            output.flush()
        }
    }

    private fun readFrame(input: DataInputStream): JSONObject {
        val length = input.readInt()
        require(length in 2..MAX_FRAME_BYTES)
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return JSONObject(String(bytes, Charsets.UTF_8))
    }
}
