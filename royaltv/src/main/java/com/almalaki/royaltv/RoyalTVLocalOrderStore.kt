package com.almalaki.royaltv

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Durable local order store. Writes are committed to SQLite transactions and
 * order IDs are unique, so retries/migration cannot create duplicate rows.
 */
internal class RoyalTVLocalOrderStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_ORDERS (
                id TEXT PRIMARY KEY NOT NULL,
                table_number TEXT NOT NULL,
                details TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                broadcast INTEGER NOT NULL DEFAULT 0,
                ready_notified INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_royal_local_orders_created ON $TABLE_ORDERS(created_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_ORDERS ADD COLUMN ready_notified INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            val legacyDetails = mutableListOf<Pair<String, String>>()
            db.query(TABLE_ORDERS, arrayOf("id", "details"), null, null, null, null, null).use { cursor ->
                while (cursor.moveToNext()) {
                    legacyDetails += cursor.getString(0) to cursor.getString(1).orEmpty()
                }
            }
            legacyDetails.forEach { (id, stored) ->
                if (!stored.startsWith(ENCRYPTED_PREFIX)) {
                    runCatching { encryptDetails(stored) }.getOrNull()?.let { encrypted ->
                        db.update(
                            TABLE_ORDERS,
                            ContentValues().apply { put("details", encrypted) },
                            "id = ?",
                            arrayOf(id)
                        )
                    }
                }
            }
        }
    }

    @Synchronized
    fun listOrders(): List<RoyalTVLocalOrder> {
        val result = ArrayList<RoyalTVLocalOrder>()
        readableDatabase.query(
            TABLE_ORDERS,
            arrayOf("id", "table_number", "details", "created_at", "broadcast", "ready_notified"),
            null, null, null, null, "created_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += RoyalTVLocalOrder(
                    id = cursor.getString(0),
                    tableNumber = cursor.getString(1),
                    details = decryptDetails(cursor.getString(2)),
                    createdAt = cursor.getLong(3),
                    broadcast = cursor.getInt(4) != 0,
                    readyNotified = cursor.getInt(5) != 0
                )
            }
        }
        return result
    }

    @Synchronized
    fun insert(order: RoyalTVLocalOrder) {
        val values = ContentValues().apply {
            put("id", order.id)
            put("table_number", order.tableNumber)
            put("details", encryptDetails(order.details))
            put("created_at", order.createdAt)
            put("broadcast", if (order.broadcast) 1 else 0)
            put("ready_notified", if (order.readyNotified) 1 else 0)
        }
        check(
            writableDatabase.insertWithOnConflict(
                TABLE_ORDERS, null, values, SQLiteDatabase.CONFLICT_REPLACE
            ) != -1L
        ) { "تعذر حفظ الطلب المحلي في قاعدة البيانات" }
    }

    @Synchronized
    fun insertIfAbsent(order: RoyalTVLocalOrder): Boolean {
        val exists = readableDatabase.query(
            TABLE_ORDERS,
            arrayOf("id"),
            "id = ?",
            arrayOf(order.id),
            null,
            null,
            null,
            "1"
        ).use { it.moveToFirst() }
        if (exists) return false
        val values = ContentValues().apply {
            put("id", order.id)
            put("table_number", order.tableNumber)
            put("details", encryptDetails(order.details))
            put("created_at", order.createdAt)
            put("broadcast", if (order.broadcast) 1 else 0)
            put("ready_notified", if (order.readyNotified) 1 else 0)
        }
        return writableDatabase.insertWithOnConflict(
            TABLE_ORDERS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    @Synchronized
    fun insertAll(orders: List<RoyalTVLocalOrder>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            orders.forEach { order ->
                val values = ContentValues().apply {
                    put("id", order.id)
                    put("table_number", order.tableNumber)
                    put("details", order.details)
                    put("created_at", order.createdAt)
                    put("broadcast", if (order.broadcast) 1 else 0)
                    put("ready_notified", if (order.readyNotified) 1 else 0)
                }
                check(
                    db.insertWithOnConflict(
                        TABLE_ORDERS, null, values, SQLiteDatabase.CONFLICT_REPLACE
                    ) != -1L
                ) { "تعذر ترحيل الطلبات المحلية إلى قاعدة البيانات" }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun markBroadcast(id: String) {
        writableDatabase.update(
            TABLE_ORDERS,
            ContentValues().apply { put("broadcast", 1) },
            "id = ?",
            arrayOf(id)
        )
    }

    @Synchronized
    fun markReadyNotified(id: String) {
        writableDatabase.update(
            TABLE_ORDERS,
            ContentValues().apply { put("ready_notified", 1) },
            "id = ?",
            arrayOf(id)
        )
    }

    @Synchronized
    fun delete(id: String) {
        writableDatabase.delete(TABLE_ORDERS, "id = ?", arrayOf(id))
    }

    private fun encryptDetails(plainText: String): String =
        ENCRYPTED_PREFIX + RoyalTVDeviceAuthManager.encryptLocalPayload(plainText)

    private fun decryptDetails(stored: String): String =
        if (stored.startsWith(ENCRYPTED_PREFIX)) {
            RoyalTVDeviceAuthManager.decryptLocalPayload(stored.removePrefix(ENCRYPTED_PREFIX))
        } else stored

    private companion object {
        const val ENCRYPTED_PREFIX = "enc:"
        const val DATABASE_NAME = "royal_tv_local_orders.db"
        const val DATABASE_VERSION = 3
        const val TABLE_ORDERS = "local_orders"
    }
}
