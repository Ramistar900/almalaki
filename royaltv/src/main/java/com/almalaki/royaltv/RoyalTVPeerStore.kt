package com.almalaki.royaltv

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import java.util.UUID

internal data class RoyalTVPairedPeer(
    val peerId: String,
    val deviceName: String,
    val wrappedKey: String,
    val lastIncomingSequence: Long,
    val nextOutgoingSequence: Long,
    val localAlertsEnabled: Boolean,
    val internetAlertsEnabled: Boolean,
    val remoteHost: String,
    val remotePort: Int,
    val tenantId: String
)

internal data class RoyalTVPeerInboundMessage(
    val id: String,
    val peerId: String,
    val sequence: Long,
    val messageType: String,
    val payload: String,
    val receivedAt: Long
)

internal data class RoyalTVOutboxMessage(
    val id: String,
    val peerId: String,
    val sequence: Long,
    val messageType: String,
    val payload: String,
    val createdAt: Long,
    val attempts: Int,
    val nextAttemptAt: Long = 0L
)

/**
 * Durable peer registry and exactly-once inbox/outbox bookkeeping.
 *
 * Outgoing records are committed before a socket write. Incoming message IDs
 * are committed before ACK, making retries idempotent across process restarts.
 */
internal class RoyalTVPeerStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE peers (
                peer_id TEXT PRIMARY KEY NOT NULL,
                device_name TEXT NOT NULL,
                wrapped_key TEXT NOT NULL,
                last_in_sequence INTEGER NOT NULL DEFAULT 0,
                next_out_sequence INTEGER NOT NULL DEFAULT 1,
                local_alerts_enabled INTEGER NOT NULL DEFAULT 1,
                internet_alerts_enabled INTEGER NOT NULL DEFAULT 1,
                remote_host TEXT NOT NULL DEFAULT '',
                remote_port INTEGER NOT NULL DEFAULT 0,
                tenant_id TEXT NOT NULL DEFAULT '',
                approved_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE outbox (
                message_id TEXT PRIMARY KEY NOT NULL,
                peer_id TEXT NOT NULL REFERENCES peers(peer_id) ON DELETE CASCADE,
                sequence INTEGER NOT NULL,
                message_type TEXT NOT NULL,
                payload TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                attempts INTEGER NOT NULL DEFAULT 0,
                next_attempt_at INTEGER NOT NULL DEFAULT 0,
                UNIQUE(peer_id, sequence)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_peer_outbox_due ON outbox(peer_id, next_attempt_at, sequence)")
        db.execSQL(
            """
            CREATE TABLE sent_events (
                peer_id TEXT NOT NULL REFERENCES peers(peer_id) ON DELETE CASCADE,
                event_key TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                PRIMARY KEY(peer_id, event_key)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE inbox (
                message_id TEXT PRIMARY KEY NOT NULL,
                peer_id TEXT NOT NULL REFERENCES peers(peer_id) ON DELETE CASCADE,
                sequence INTEGER NOT NULL,
                message_type TEXT NOT NULL DEFAULT 'UNKNOWN',
                payload TEXT NOT NULL DEFAULT '{}',
                received_at INTEGER NOT NULL,
                handled INTEGER NOT NULL DEFAULT 0,
                UNIQUE(peer_id, sequence)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE inbox ADD COLUMN message_type TEXT NOT NULL DEFAULT 'UNKNOWN'")
            db.execSQL("ALTER TABLE inbox ADD COLUMN payload TEXT NOT NULL DEFAULT '{}'")
            db.execSQL("ALTER TABLE inbox ADD COLUMN handled INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            db.execSQL(
                """
                CREATE TABLE sent_events (
                    peer_id TEXT NOT NULL REFERENCES peers(peer_id) ON DELETE CASCADE,
                    event_key TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    PRIMARY KEY(peer_id, event_key)
                )
                """.trimIndent()
            )
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE peers ADD COLUMN remote_host TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE peers ADD COLUMN remote_port INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE peers ADD COLUMN tenant_id TEXT NOT NULL DEFAULT ''")
        }
    }

    @Synchronized
    fun savePeer(
        peerId: String,
        name: String,
        wrappedKey: String,
        remoteHost: String = "",
        remotePort: Int = 0,
        tenantId: String = ""
    ) {
        require(peerId.isNotBlank() && name.isNotBlank() && wrappedKey.isNotBlank())
        writableDatabase.insertWithOnConflict(
            TABLE_PEERS,
            null,
            ContentValues().apply {
                put("peer_id", peerId)
                put("device_name", name.take(80))
                put("wrapped_key", wrappedKey)
                put("remote_host", remoteHost)
                put("remote_port", remotePort)
                put("tenant_id", tenantId)
                put("approved_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE
        ).also { check(it != -1L) { "تعذر حفظ الشاشة المقترنة" } }
    }

    @Synchronized
    fun peers(): List<RoyalTVPairedPeer> {
        val result = mutableListOf<RoyalTVPairedPeer>()
        readableDatabase.query(
            TABLE_PEERS,
            arrayOf("peer_id", "device_name", "wrapped_key", "last_in_sequence",
                "next_out_sequence", "local_alerts_enabled", "internet_alerts_enabled",
                "remote_host", "remote_port", "tenant_id"),
            null, null, null, null, "device_name COLLATE NOCASE"
        ).use { cursor ->
            while (cursor.moveToNext()) result += RoyalTVPairedPeer(
                peerId = cursor.getString(0),
                deviceName = cursor.getString(1),
                wrappedKey = cursor.getString(2),
                lastIncomingSequence = cursor.getLong(3),
                nextOutgoingSequence = cursor.getLong(4),
                localAlertsEnabled = cursor.getInt(5) != 0,
                internetAlertsEnabled = cursor.getInt(6) != 0,
                remoteHost = cursor.getString(7),
                remotePort = cursor.getInt(8),
                tenantId = cursor.getString(9)
            )
        }
        return result
    }

    @Synchronized
    fun peer(peerId: String): RoyalTVPairedPeer? =
        peers().firstOrNull { it.peerId == peerId }

    @Synchronized
    fun revokePeer(peerId: String) {
        writableDatabase.delete(TABLE_PEERS, "peer_id = ?", arrayOf(peerId))
    }

    @Synchronized
    fun clearAllPeers() {
        writableDatabase.delete(TABLE_PEERS, null, null)
    }

    @Synchronized
    fun setNotificationPreferences(
        peerId: String,
        localEnabled: Boolean,
        internetEnabled: Boolean
    ) {
        writableDatabase.update(
            TABLE_PEERS,
            ContentValues().apply {
                put("local_alerts_enabled", if (localEnabled) 1 else 0)
                put("internet_alerts_enabled", if (internetEnabled) 1 else 0)
            },
            "peer_id = ?",
            arrayOf(peerId)
        )
    }

    /** Atomically allocate a sequence and persist the outbox record. */
    @Synchronized
    fun enqueue(peerId: String, messageType: String, payload: JSONObject): RoyalTVOutboxMessage {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val peer = peer(peerId) ?: error("الشاشة غير مقترنة")
            val sequence = peer.nextOutgoingSequence
            check(
                db.update(
                    TABLE_PEERS,
                    ContentValues().apply { put("next_out_sequence", sequence + 1L) },
                    "peer_id = ? AND next_out_sequence = ?",
                    arrayOf(peerId, sequence.toString())
                ) == 1
            ) { "تغير تسلسل رسائل الشاشة؛ أعد المحاولة" }
            val message = RoyalTVOutboxMessage(
                id = UUID.randomUUID().toString(),
                peerId = peerId,
                sequence = sequence,
                messageType = messageType,
                payload = payload.toString(),
                createdAt = System.currentTimeMillis(),
                attempts = 0
            )
            db.insertOrThrow(
                TABLE_OUTBOX,
                null,
                ContentValues().apply {
                    put("message_id", message.id)
                    put("peer_id", peerId)
                    put("sequence", sequence)
                    put("message_type", messageType)
                    put("payload", message.payload)
                    put("created_at", message.createdAt)
                }
            )
            db.setTransactionSuccessful()
            return message
        } finally {
            db.endTransaction()
        }
    }

    /** Persist a domain event once per peer, even if its upstream cursor is replayed. */
    @Synchronized
    fun enqueueOnce(
        peerId: String,
        eventKey: String,
        messageType: String,
        payload: JSONObject
    ): Boolean {
        require(eventKey.isNotBlank() && eventKey.length <= 240)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val exists = db.query(
                "sent_events", arrayOf("event_key"),
                "peer_id = ? AND event_key = ?", arrayOf(peerId, eventKey),
                null, null, null, "1"
            ).use { it.moveToFirst() }
            if (exists) {
                db.setTransactionSuccessful()
                return false
            }
            val peer = peer(peerId) ?: error("الشاشة غير مقترنة")
            val sequence = peer.nextOutgoingSequence
            check(
                db.update(
                    TABLE_PEERS,
                    ContentValues().apply { put("next_out_sequence", sequence + 1L) },
                    "peer_id = ? AND next_out_sequence = ?",
                    arrayOf(peerId, sequence.toString())
                ) == 1
            ) { "تغير تسلسل رسائل الشاشة؛ أعد المحاولة" }
            val messageId = UUID.randomUUID().toString()
            db.insertOrThrow(
                TABLE_OUTBOX,
                null,
                ContentValues().apply {
                    put("message_id", messageId)
                    put("peer_id", peerId)
                    put("sequence", sequence)
                    put("message_type", messageType)
                    put("payload", payload.toString())
                    put("created_at", System.currentTimeMillis())
                }
            )
            db.insertOrThrow(
                "sent_events",
                null,
                ContentValues().apply {
                    put("peer_id", peerId)
                    put("event_key", eventKey)
                    put("created_at", System.currentTimeMillis())
                }
            )
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun hasPendingMessageType(peerId: String, messageType: String): Boolean =
        readableDatabase.query(
            TABLE_OUTBOX,
            arrayOf("message_id"),
            "peer_id = ? AND message_type = ?",
            arrayOf(peerId, messageType),
            null,
            null,
            null,
            "1"
        ).use { it.moveToFirst() }

    @Synchronized
    fun pending(peerId: String, limit: Int = 100): List<RoyalTVOutboxMessage> {
        // Send only the head of each peer's sequence. Later messages must not
        // overtake an earlier message whose ACK is delayed or being retried.
        val first = readableDatabase.query(
            TABLE_OUTBOX,
            arrayOf("message_id", "peer_id", "sequence", "message_type", "payload",
                "created_at", "attempts", "next_attempt_at"),
            "peer_id = ?", arrayOf(peerId), null, null, "sequence ASC", "1"
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else RoyalTVOutboxMessage(
                id = cursor.getString(0),
                peerId = cursor.getString(1),
                sequence = cursor.getLong(2),
                messageType = cursor.getString(3),
                payload = cursor.getString(4),
                createdAt = cursor.getLong(5),
                attempts = cursor.getInt(6),
                nextAttemptAt = cursor.getLong(7)
            )
        }
        return if (first != null && first.nextAttemptAt <= System.currentTimeMillis()) {
            listOf(first)
        } else {
            emptyList()
        }
    }

    @Synchronized
    fun acknowledge(peerId: String, messageId: String, sequence: Long): String? {
        val db = writableDatabase
        var acknowledgedType: String? = null
        db.beginTransaction()
        try {
            val type = db.query(
                TABLE_OUTBOX,
                arrayOf("message_type"),
                "peer_id = ? AND message_id = ? AND sequence = ?",
                arrayOf(peerId, messageId, sequence.toString()),
                null,
                null,
                null
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            if (type != null && db.delete(
                    TABLE_OUTBOX,
                    "peer_id = ? AND message_id = ? AND sequence = ?",
                    arrayOf(peerId, messageId, sequence.toString())
                ) == 1
            ) {
                acknowledgedType = type
                db.setTransactionSuccessful()
            }
        } finally {
            db.endTransaction()
        }
        return acknowledgedType
    }

    @Synchronized
    fun markAttempt(messageId: String, attempts: Int) {
        val delay = (1_000L shl attempts.coerceIn(0, 8)).coerceAtMost(300_000L)
        writableDatabase.update(
            TABLE_OUTBOX,
            ContentValues().apply {
                put("attempts", attempts)
                put("next_attempt_at", System.currentTimeMillis() + delay)
            },
            "message_id = ?",
            arrayOf(messageId)
        )
    }

    /**
     * Returns true for a newly accepted message, false for an already-committed
     * duplicate. A sequence gap is rejected so missing messages are retried first.
     */
    @Synchronized
    fun acceptIncoming(
        peerId: String,
        messageId: String,
        sequence: Long,
        messageType: String,
        payload: String
    ): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val peer = peer(peerId) ?: return false
            val existing = db.query(
                TABLE_INBOX, arrayOf("message_id"),
                "message_id = ?", arrayOf(messageId), null, null, null, "1"
            ).use { it.moveToFirst() }
            if (existing) {
                db.setTransactionSuccessful()
                return false
            }
            if (sequence != peer.lastIncomingSequence + 1L) {
                throw IllegalStateException("تسلسل الرسائل غير متصل")
            }
            db.insertOrThrow(
                TABLE_INBOX,
                null,
                ContentValues().apply {
                    put("message_id", messageId)
                    put("peer_id", peerId)
                    put("sequence", sequence)
                    put("message_type", messageType)
                    put("payload", payload)
                    put("received_at", System.currentTimeMillis())
                    put("handled", 0)
                }
            )
            check(
                db.update(
                    TABLE_PEERS,
                    ContentValues().apply { put("last_in_sequence", sequence) },
                    "peer_id = ? AND last_in_sequence = ?",
                    arrayOf(peerId, peer.lastIncomingSequence.toString())
                ) == 1
            ) { "تغير تسلسل الرسائل المستلمة" }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun pendingInbox(limit: Int = 100): List<RoyalTVPeerInboundMessage> {
        val result = mutableListOf<RoyalTVPeerInboundMessage>()
        readableDatabase.query(
            TABLE_INBOX,
            arrayOf("message_id", "peer_id", "sequence", "message_type", "payload", "received_at"),
            "handled = 0", null, null, null, "received_at ASC", limit.coerceIn(1, 500).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) result += RoyalTVPeerInboundMessage(
                id = cursor.getString(0),
                peerId = cursor.getString(1),
                sequence = cursor.getLong(2),
                messageType = cursor.getString(3),
                payload = cursor.getString(4),
                receivedAt = cursor.getLong(5)
            )
        }
        return result
    }

    @Synchronized
    fun inboxMessage(messageId: String): RoyalTVPeerInboundMessage? =
        readableDatabase.query(
            TABLE_INBOX,
            arrayOf("message_id", "peer_id", "sequence", "message_type", "payload", "received_at"),
            "message_id = ? AND handled = 0",
            arrayOf(messageId), null, null, null, "1"
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else RoyalTVPeerInboundMessage(
                id = cursor.getString(0),
                peerId = cursor.getString(1),
                sequence = cursor.getLong(2),
                messageType = cursor.getString(3),
                payload = cursor.getString(4),
                receivedAt = cursor.getLong(5)
            )
        }

    @Synchronized
    fun markInboxHandled(messageId: String) {
        writableDatabase.update(
            TABLE_INBOX,
            ContentValues().apply { put("handled", 1) },
            "message_id = ?",
            arrayOf(messageId)
        )
    }

    private companion object {
        const val DATABASE_NAME = "royal_tv_peer_transport.db"
        const val DATABASE_VERSION = 5
        const val TABLE_PEERS = "peers"
        const val TABLE_OUTBOX = "outbox"
        const val TABLE_INBOX = "inbox"
    }
}
