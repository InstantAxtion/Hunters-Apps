package com.instantaxtion.hunters.notes

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.util.concurrent.Executors

internal data class Note(val id: String, val title: String = "", val body: String = "", val modified: Long = 0) {
    val blank get() = title.isBlank() && body.isBlank()
}

// Separate from the organizer database and every layout backup. Only this app can access the file.
internal class NoteStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext, File(context.noBackupFilesDir, "notes.db").absolutePath, null, 1
) {
    companion object {
        val io = Executors.newSingleThreadExecutor()
        const val MAX_TITLE = 200
        const val MAX_BODY = 100_000
    }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE notes (
            id TEXT PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL, modified INTEGER NOT NULL
        )""")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = error("Unknown notes format")

    fun previews(query: String): List<Note> {
        val term = query.trim()
        // Bound literal search keeps punctuation such as % and _ meaningful.
        val where = if (term.isEmpty()) "" else
            "WHERE instr(lower(title), lower(?)) > 0 OR instr(lower(body), lower(?)) > 0"
        val args = if (term.isEmpty()) emptyArray() else arrayOf(term, term)
        return readableDatabase.rawQuery(
            "SELECT id, title, substr(body,1,240), modified FROM notes $where ORDER BY modified DESC, rowid DESC", args
        ).use { rows ->
            buildList {
                while (rows.moveToNext()) add(Note(rows.getString(0), rows.getString(1), rows.getString(2), rows.getLong(3)))
            }
        }
    }

    fun get(id: String): Note? = readableDatabase.rawQuery(
        "SELECT title,body,modified FROM notes WHERE id=?", arrayOf(id)
    ).use { if (it.moveToFirst()) Note(id, it.getString(0), it.getString(1), it.getLong(2)) else null }

    fun save(note: Note) {
        require(!note.blank && note.title.length <= MAX_TITLE && note.body.length <= MAX_BODY)
        val data = ContentValues().apply {
            put("id", note.id)
            put("title", note.title)
            put("body", note.body)
            put("modified", System.currentTimeMillis())
        }
        check(writableDatabase.insertWithOnConflict("notes", null, data, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    fun delete(id: String) {
        writableDatabase.delete("notes", "id=?", arrayOf(id))
    }
}
