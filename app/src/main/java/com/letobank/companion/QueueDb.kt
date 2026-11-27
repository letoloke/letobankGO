package com.letobank.companion

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** One transaction waiting for the desktop to accept it. */
data class Pending(
    val uuid: String,
    val date: String,
    val account: String,
    val payee: String,
    val category: String,
    val amount: Double,
    val memo: String,
    val payment: String,
    val number: String,
    val tags: String,
    val status: String,
    val createdAt: Long,
    val attempts: Int,
    val error: String?,
)

/**
 * Local outbox. Rows are deleted only when LetoBank answers `inserted` or
 * `duplicate`, so a dropped connection never loses a capture.
 */
class QueueDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE pending (
                uuid       TEXT PRIMARY KEY,
                date       TEXT NOT NULL,
                account    TEXT NOT NULL,
                payee      TEXT NOT NULL,
                category   TEXT NOT NULL,
                amount     REAL NOT NULL,
                memo       TEXT NOT NULL,
                payment    TEXT NOT NULL,
                number     TEXT NOT NULL,
                tags       TEXT NOT NULL,
                status     TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                attempts   INTEGER NOT NULL DEFAULT 0,
                error      TEXT
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(item: Pending) {
        val values = ContentValues().apply {
            put("uuid", item.uuid)
            put("date", item.date)
            put("account", item.account)
            put("payee", item.payee)
            put("category", item.category)
            put("amount", item.amount)
            put("memo", item.memo)
            put("payment", item.payment)
            put("number", item.number)
            put("tags", item.tags)
            put("status", item.status)
            put("created_at", item.createdAt)
            put("attempts", item.attempts)
            put("error", item.error)
        }
        writableDatabase.insertWithOnConflict(
            TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun pending(): List<Pending> =
        readableDatabase
            .query(TABLE, null, null, null, null, null, "created_at ASC")
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            Pending(
                                uuid = cursor.getString(cursor.getColumnIndexOrThrow("uuid")),
                                date = cursor.getString(cursor.getColumnIndexOrThrow("date")),
                                account = cursor.getString(cursor.getColumnIndexOrThrow("account")),
                                payee = cursor.getString(cursor.getColumnIndexOrThrow("payee")),
                                category = cursor.getString(cursor.getColumnIndexOrThrow("category")),
                                amount = cursor.getDouble(cursor.getColumnIndexOrThrow("amount")),
                                memo = cursor.getString(cursor.getColumnIndexOrThrow("memo")),
                                payment = cursor.getString(cursor.getColumnIndexOrThrow("payment")),
                                number = cursor.getString(cursor.getColumnIndexOrThrow("number")),
                                tags = cursor.getString(cursor.getColumnIndexOrThrow("tags")),
                                status = cursor.getString(cursor.getColumnIndexOrThrow("status")),
                                createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                                attempts = cursor.getInt(cursor.getColumnIndexOrThrow("attempts")),
                                error = cursor.getString(cursor.getColumnIndexOrThrow("error")),
                            ),
                        )
                    }
                }
            }

    fun delete(uuids: Collection<String>) {
        if (uuids.isEmpty()) return
        writableDatabase.delete(TABLE, "uuid IN (${placeholders(uuids)})", uuids.toTypedArray())
    }

    fun markError(uuids: Collection<String>, error: String?) {
        if (uuids.isEmpty()) return
        val args = ArrayList<Any?>(uuids.size + 1)
        args.add(error)
        args.addAll(uuids)
        writableDatabase.execSQL(
            "UPDATE $TABLE SET attempts = attempts + 1, error = ? " +
                "WHERE uuid IN (${placeholders(uuids)})",
            args.toTypedArray(),
        )
    }

    fun count(): Int =
        readableDatabase
            .rawQuery("SELECT COUNT(*) FROM $TABLE", null)
            .use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    private fun placeholders(uuids: Collection<String>): String =
        uuids.joinToString(",") { "?" }

    private companion object {
        const val NAME = "outbox.db"
        const val VERSION = 1
        const val TABLE = "pending"
    }
}
