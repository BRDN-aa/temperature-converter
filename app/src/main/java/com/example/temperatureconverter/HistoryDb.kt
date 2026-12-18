package com.example.temperatureconverter

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class HistoryEntry(
    val id: Long, val input: Double, val from: String, val to: String,
    val result: Double, val note: String, val time: Long, val favorite: Boolean
) {
    companion object { const val ID = "history_id" }
}

class HistoryDb(context: Context) : SQLiteOpenHelper(context, "history.db", null, 1) {
    fun <T> use(block: (HistoryDb) -> T): T {
        try {
            return block(this)
        } finally {
            close()
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY AUTOINCREMENT, input REAL NOT NULL, source TEXT NOT NULL, target TEXT NOT NULL, result REAL NOT NULL, note TEXT NOT NULL, stamp INTEGER NOT NULL, favorite INTEGER NOT NULL DEFAULT 0)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    private fun values(input: Double, from: String, to: String, result: Double, note: String) =
        ContentValues().apply {
            put("input", input)
            put("source", from)
            put("target", to)
            put("result", result)
            put("note", note)
        }

    fun add(input: Double, from: String, to: String, result: Double, note: String = ""): Long {
        val row = values(input, from, to, result, note)
        row.put("stamp", System.currentTimeMillis())
        return writableDatabase.insertOrThrow("entries", null, row)
    }

    fun update(id: Long, input: Double, from: String, to: String, result: Double, note: String) =
        writableDatabase.update("entries", values(input, from, to, result, note), "id = ?", arrayOf(id.toString()))

    fun setFavorite(id: Long, value: Boolean): Int {
        val row = ContentValues().apply { put("favorite", if (value) 1 else 0) }
        return writableDatabase.update("entries", row, "id = ?", arrayOf(id.toString()))
    }

    fun delete(id: Long) = writableDatabase.delete("entries", "id = ?", arrayOf(id.toString()))

    private fun query(where: String? = null, args: Array<String>? = null): List<HistoryEntry> {
        val result = mutableListOf<HistoryEntry>()
        readableDatabase.query(
            "entries", arrayOf("id", "input", "source", "target", "result", "note", "stamp", "favorite"),
            where, args, null, null, "stamp DESC, id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(HistoryEntry(cursor.getLong(0), cursor.getDouble(1), cursor.getString(2),
                    cursor.getString(3), cursor.getDouble(4), cursor.getString(5),
                    cursor.getLong(6), cursor.getInt(7) != 0))
            }
        }
        return result
    }

    fun merge(entries: List<HistoryEntry>): Int {
        require(entries.size <= 200)
        val db = writableDatabase
        var inserted = 0
        db.beginTransaction()
        try {
            for (entry in entries) {
                require(entry.input.isFinite() && entry.result.isFinite() && entry.time > 0)
                val args = arrayOf(entry.input.toString(), entry.from, entry.to,
                    entry.result.toString(), entry.note, entry.time.toString())
                val exists = db.query("entries", arrayOf("id"),
                    "input = ? AND source = ? AND target = ? AND result = ? AND note = ? AND stamp = ?",
                    args, null, null, null, "1").use { it.moveToFirst() }
                if (!exists) {
                    val row = values(entry.input, entry.from, entry.to, entry.result, entry.note)
                    row.put("stamp", entry.time)
                    row.put("favorite", if (entry.favorite) 1 else 0)
                    db.insertOrThrow("entries", null, row)
                    inserted++
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    fun all() = query()
    fun find(id: Long) = query("id = ?", arrayOf(id.toString())).firstOrNull()
}
