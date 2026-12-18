package com.bhangarkhata.app.sync

import androidx.room.execSQL
import androidx.room.immediateTransaction
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLITE_DATA_FLOAT
import androidx.sqlite.SQLITE_DATA_INTEGER
import androidx.sqlite.SQLITE_DATA_NULL
import androidx.sqlite.SQLiteStatement
import com.bhangarkhata.app.account.CloudChange
import com.bhangarkhata.database.BhangarDatabase

/**
 * The tables that make up the khata, parents before children, so applying them in this order
 * never leaves a slip line without its slip.
 */
val SYNCED_TABLES: List<String> = listOf(
    "category",
    "party",
    "daily_rate",
    "purchase",
    "purchase_line",
    "sale",
    "sale_line",
    "payment",
    "expense",
    "day_close",
    "market_rate",
    "lead"
)

/**
 * Reads and writes any synced table as plain column maps, straight through SQLite, so the sync
 * needs no code per table. Room still sees every write and refreshes the screens.
 */
class LocalTables(private val db: BhangarDatabase) {
    private val columnsCache = mutableMapOf<String, List<Column>>()

    private class Column(val name: String, val pkOrder: Int)

    private suspend fun columns(table: String): List<Column> = columnsCache[table] ?: db.useReaderConnection { conn ->
        conn.usePrepared("PRAGMA table_info(`$table`)") { st ->
            val list = mutableListOf<Column>()
            // table_info: cid, name, type, notnull, dflt_value, pk
            while (st.step()) list += Column(st.getText(1), st.getLong(5).toInt())
            list
        }
    }.also { columnsCache[table] = it }

    private suspend fun primaryKey(table: String): List<String> =
        columns(table).filter { it.pkOrder > 0 }.sortedBy { it.pkOrder }.map { it.name }

    /** A row's id: its primary key, with "|" between the parts of a two-part key. */
    suspend fun rowId(table: String, row: Map<String, Any?>): String =
        primaryKey(table).joinToString("|") { row[it].toString() }

    /** Every row of [table], by id. */
    suspend fun readAll(table: String): Map<String, Map<String, Any?>> {
        val pk = primaryKey(table)
        return db.useReaderConnection { conn ->
            conn.usePrepared("SELECT * FROM `$table`") { st ->
                val out = LinkedHashMap<String, Map<String, Any?>>()
                val names = (0 until st.getColumnCount()).map { st.getColumnName(it) }
                while (st.step()) {
                    val row = LinkedHashMap<String, Any?>(names.size)
                    names.forEachIndexed { i, name -> row[name] = st.value(i) }
                    out[pk.joinToString("|") { row[it].toString() }] = row
                }
                out
            }
        }
    }

    /**
     * Writes changes from the shared khata into the tables, and records each row's hash so the
     * write isn't sent back up. Unchanged rows are skipped. Returns the changes that couldn't be
     * written yet (a line whose slip hasn't arrived), to try again with the next batch.
     */
    suspend fun apply(changes: List<CloudChange>, known: Map<String, Map<String, Long>>): List<CloudChange> {
        if (changes.isEmpty()) return emptyList()
        // Latest change per row, parents first.
        val latest = changes.groupBy { it.table to it.id }.map { (_, list) -> list.maxBy { it.atMillis } }
            .filter { it.table in SYNCED_TABLES }
            .sortedBy { SYNCED_TABLES.indexOf(it.table) }
        val failed = mutableListOf<CloudChange>()
        for (change in latest) {
            try {
                val table = change.table
                val cols = columns(table)
                val values = change.values?.filterKeys { key -> cols.any { it.name == key } }
                val newHash = values?.let(::rowHash)
                if (newHash != null && known[table]?.get(change.id) == newHash) continue
                if (values == null && known[table]?.containsKey(change.id) != true && !exists(table, change.id)) continue
                db.useWriterConnection { conn ->
                    conn.immediateTransaction {
                        if (values == null) {
                            deleteRow(this, table, change.id)
                            usePrepared("DELETE FROM sync_row WHERE tableName = ? AND rowId = ?") { st ->
                                st.bindText(1, table)
                                st.bindText(2, change.id)
                                st.step()
                            }
                        } else {
                            upsertRow(this, table, values)
                            usePrepared(
                                "INSERT INTO sync_row (tableName, rowId, hash) VALUES (?, ?, ?) " +
                                    "ON CONFLICT(tableName, rowId) DO UPDATE SET hash = excluded.hash"
                            ) { st ->
                                st.bindText(1, table)
                                st.bindText(2, change.id)
                                st.bindLong(3, newHash!!)
                                st.step()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                failed += change
            }
        }
        db.invalidationTracker.refreshAsync()
        return failed
    }

    private suspend fun exists(table: String, id: String): Boolean {
        val pk = primaryKey(table)
        val parts = id.split("|")
        if (parts.size != pk.size) return false
        return db.useReaderConnection { conn ->
            conn.usePrepared("SELECT 1 FROM `$table` WHERE ${pk.joinToString(" AND ") { "`$it` = ?" }}") { st ->
                parts.forEachIndexed { i, part -> st.bindText(i + 1, part) }
                st.step()
            }
        }
    }

    private suspend fun upsertRow(conn: androidx.room.PooledConnection, table: String, values: Map<String, Any?>) {
        val pk = primaryKey(table)
        val names = values.keys.toList()
        val updates = names.filter { it !in pk }
        val sql = buildString {
            append("INSERT INTO `$table` (")
            append(names.joinToString(", ") { "`$it`" })
            append(") VALUES (")
            append(names.joinToString(", ") { "?" })
            append(") ON CONFLICT(")
            append(pk.joinToString(", ") { "`$it`" })
            if (updates.isEmpty()) {
                append(") DO NOTHING")
            } else {
                append(") DO UPDATE SET ")
                append(updates.joinToString(", ") { "`$it` = excluded.`$it`" })
            }
        }
        conn.usePrepared(sql) { st ->
            names.forEachIndexed { i, name -> st.bindValue(i + 1, values[name]) }
            st.step()
        }
    }

    private suspend fun deleteRow(conn: androidx.room.PooledConnection, table: String, id: String) {
        val pk = primaryKey(table)
        val parts = id.split("|")
        if (parts.size != pk.size) return
        conn.usePrepared("DELETE FROM `$table` WHERE ${pk.joinToString(" AND ") { "`$it` = ?" }}") { st ->
            parts.forEachIndexed { i, part -> st.bindText(i + 1, part) }
            st.step()
        }
    }

    /** Empties the khata on this phone: on signing out, or when the owner removes this person. */
    suspend fun clearAll() {
        db.useWriterConnection { conn ->
            conn.immediateTransaction {
                SYNCED_TABLES.reversed().forEach { execSQL("DELETE FROM `$it`") }
                execSQL("DELETE FROM sync_row")
            }
        }
        db.invalidationTracker.refreshAsync()
    }

    private fun SQLiteStatement.value(i: Int): Any? = when (getColumnType(i)) {
        SQLITE_DATA_NULL -> null
        SQLITE_DATA_INTEGER -> getLong(i)
        SQLITE_DATA_FLOAT -> getDouble(i)
        else -> getText(i)
    }

    private fun SQLiteStatement.bindValue(i: Int, value: Any?) {
        when (value) {
            null -> bindNull(i)
            is Boolean -> bindLong(i, if (value) 1 else 0)
            is Long -> bindLong(i, value)
            is Int -> bindLong(i, value.toLong())
            is Double -> bindDouble(i, value)
            is Float -> bindDouble(i, value.toDouble())
            is Number -> bindDouble(i, value.toDouble())
            else -> bindText(i, value.toString())
        }
    }
}

/**
 * A row's fingerprint: FNV-1a over its columns in name order, with each value's kind, so 5 and
 * 5.0 and "5" differ. Same row, same hash, on every phone.
 */
fun rowHash(row: Map<String, Any?>): Long {
    var h = -0x340d631b7bdddcdbL // FNV offset basis
    val prime = 0x100000001b3L
    fun mix(text: String) {
        for (ch in text) {
            h = h xor ch.code.toLong()
            h *= prime
        }
    }
    row.keys.sorted().forEach { key ->
        mix(key)
        mix("=")
        mix(
            when (val v = row[key]) {
                null -> "n"
                is Boolean -> "i" + (if (v) 1 else 0)
                is Long, is Int -> "i$v"
                is Double -> "f$v"
                is Float -> "f${v.toDouble()}"
                is Number -> "f${v.toDouble()}"
                else -> "s$v"
            }
        )
        mix(";")
    }
    return h
}
