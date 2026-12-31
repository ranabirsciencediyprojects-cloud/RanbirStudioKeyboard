package com.ranbirstudio.keyboard

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class VaultItem(val id: Long, val name: String, val phone: String)

class VaultDbHelper(ctx: Context) : SQLiteOpenHelper(ctx, "ranbir_vault.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE entries (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL, ts INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE clips (id INTEGER PRIMARY KEY AUTOINCREMENT, body TEXT NOT NULL UNIQUE, ts INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldV: Int, newV: Int) {
        db.execSQL("DROP TABLE IF EXISTS entries")
        db.execSQL("DROP TABLE IF EXISTS clips")
        onCreate(db)
    }

    fun addEntry(name: String, phone: String): Long {
        val v = ContentValues().apply {
            put("name", name.trim())
            put("phone", phone.trim())
            put("ts", System.currentTimeMillis())
        }
        return writableDatabase.insert("entries", null, v)
    }

    fun listEntries(): List<VaultItem> {
        val out = ArrayList<VaultItem>()
        readableDatabase.rawQuery("SELECT id, name, phone FROM entries ORDER BY ts DESC", null).use { c ->
            while (c.moveToNext()) {
                out.add(VaultItem(c.getLong(0), c.getString(1), c.getString(2)))
            }
        }
        return out
    }

    fun removeEntry(id: Long) {
        writableDatabase.delete("entries", "id = ?", arrayOf(id.toString()))
    }

    fun putClip(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > 1500) return
        val db = writableDatabase
        db.delete("clips", "body = ?", arrayOf(clean))
        val v = ContentValues().apply {
            put("body", clean)
            put("ts", System.currentTimeMillis())
        }
        db.insert("clips", null, v)
        db.execSQL("DELETE FROM clips WHERE id NOT IN (SELECT id FROM clips ORDER BY ts DESC LIMIT 30)")
    }

    fun listClips(): List<String> {
        val out = ArrayList<String>()
        readableDatabase.rawQuery("SELECT body FROM clips ORDER BY ts DESC", null).use { c ->
            while (c.moveToNext()) {
                out.add(c.getString(0))
            }
        }
        return out
    }

    fun clearAllClips() {
        writableDatabase.delete("clips", null, null)
    }
}
