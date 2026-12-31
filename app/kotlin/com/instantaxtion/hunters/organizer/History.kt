package com.instantaxtion.hunters.organizer

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException

internal fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

data class Backup(val key: String, val label: String, val time: Long, val hash: String)
data class Record(val action: String, val result: String, val time: Long)
data class LibraryState(
    val current: Layout, val previous: Backup?, val original: Backup?,
    val backups: List<Backup>, val records: List<Record>
)

/** The only writable surface is the pair of Hunters boards. No launcher database access. */
class History(context: Context) : SQLiteOpenHelper(context.applicationContext, "organizer.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE snapshots (key TEXT PRIMARY KEY, label TEXT NOT NULL, stamp INTEGER, body TEXT NOT NULL, hash TEXT NOT NULL)")
        db.execSQL("CREATE TABLE journal (id INTEGER PRIMARY KEY, stamp INTEGER, action TEXT, result TEXT, beforeHash TEXT, afterHash TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, version: Int) = error("Unsupported organizer storage")
    override fun onOpen(db: SQLiteDatabase) {
        // The head, undo and success marker change in a single SQLite transaction.
        // A PREPARED row can only survive if that transaction never committed.
        db.execSQL("UPDATE journal SET result='Interrupted before commit' WHERE result='Prepared'")
    }

    private fun load(key: String, expected: String? = null): Layout? {
        readableDatabase.rawQuery("SELECT body, hash FROM snapshots WHERE key=?", arrayOf(key)).use {
            if (!it.moveToFirst()) return null
            val text = it.getString(0)
            check(digest(text) == it.getString(1) && (expected == null || expected == it.getString(1))) {
                "Backup failed verification. No changes applied."
            }
            return Layout.decode(text)
        }
    }

    private fun write(key: String, label: String, value: Layout) {
        val text = value.encode()
        check(Layout.decode(text) == value)
        writableDatabase.insertWithOnConflict("snapshots", null, ContentValues().apply {
            put("key", key)
            put("label", label)
            put("body", text)
            put("stamp", System.currentTimeMillis())
            put("hash", digest(text))
        }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
        check(load(key) == value) { "Layout read-back failed" }
    }

    private inline fun <T> transaction(run: () -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        return try { run().also { db.setTransactionSuccessful() } } finally { db.endTransaction() }
    }

    @Synchronized fun current(apps: List<LaunchApp>): Layout {
        // Remove only absent entries in the live view. Never rewrite a historical snapshot.
        val available = apps.map { it.id }.toSet()
        fun active(b: Board): Board {
            if (available.containsAll(b.ids)) return b
            val tiles = b.slots.map { t ->
                t?.ids?.filter { it in available }?.takeIf { it.isNotEmpty() }?.let { Tile(t.name, it) }
            }
            return Board(tiles.dropLastWhile { it == null }, b.processed.intersect(available))
        }
        val layout = load("current") ?: Layout()
        return Layout(active(layout.home), active(layout.drawer)).append(apps)
    }

    @Synchronized fun state(apps: List<LaunchApp>): LibraryState {
        val live = current(apps)
        val items = mutableListOf<Backup>()
        readableDatabase.rawQuery("SELECT key,label,stamp,hash FROM snapshots ORDER BY stamp DESC", null).use {
            while (it.moveToNext()) items += Backup(it.getString(0), it.getString(1), it.getLong(2), it.getString(3))
        }
        val events = mutableListOf<Record>()
        readableDatabase.rawQuery("SELECT action,result,stamp FROM journal ORDER BY id DESC LIMIT 12", null).use {
            while (it.moveToNext()) events += Record(it.getString(0), it.getString(1), it.getLong(2))
        }
        return LibraryState(live, items.find { it.key == "undo" }, items.find { it.key == "original" },
            items.filter { it.key.startsWith("saved-") }, events)
    }

    @Synchronized fun save(name: String, apps: List<LaunchApp>, shown: Layout): Backup {
        val label = name.trim()
        require(label.length in 1..48) { "Choose a name with 1–48 characters." }
        val before = state(apps)
        check(before.current == shown) { "The layout changed. Refresh and try again." }
        require(before.backups.none { it.label.equals(label, true) }) { "Choose a different backup name." }
        val key = "saved-" + UUID.randomUUID()
        transaction { write(key, label, shown) }
        check(load(key) == shown)
        return state(apps).backups.first { it.key == key }
    }

    @Synchronized fun restoreTarget(backup: Backup, apps: List<LaunchApp>): Layout {
        val saved = checkNotNull(load(backup.key, backup.hash)) { "Backup is unavailable." }
        val missing = saved.drawer.ids.toSet() - apps.map { it.id }.toSet()
        check(missing.isEmpty()) {
            "Restore paused. Missing apps: " + missing.take(4).joinToString { it.substringBefore('/') }
        }
        // Newly installed icons go after all saved positions, never displace them.
        return saved.append(apps)
    }

    /** checkpoint runs off the UI thread and may cancel up to the last commit boundary. */
    @Synchronized fun apply(
        apps: List<LaunchApp>, before: Layout, proposed: Layout, restore: Backup? = null,
        checkpoint: (Int) -> Unit = {}
    ) {
        val action = when (restore?.key) {
            null -> "Organize"
            "undo" -> "Undo"
            "original" -> "Restore original"
            else -> "Restore " + restore.label
        }
        check(before != proposed) { "Already in this layout." }
        check(current(apps) == before) { "The layout changed. Preview it again." }
        check(proposed.drawer.ids.toSet() == apps.map { it.id }.toSet()) { "App list changed." }
        if (restore != null) check(restoreTarget(restore, apps) == proposed)
        checkpoint(10)
        val db = writableDatabase
        val event = transaction {
            write("pending", "Before change", before)
            db.insertOrThrow("journal", null, ContentValues().apply {
                put("action", action)
                put("stamp", System.currentTimeMillis())
                put("result", "Prepared")
                put("beforeHash", digest(before.encode()))
                put("afterHash", digest(proposed.encode()))
            })
        }
        try {
            checkpoint(30)
            check(load("pending") == before) { "Could not verify the recovery copy." }
            transaction {
                if (load("original") == null) write("original", "First layout", before)
                if (restore?.key == "undo") db.delete("snapshots", "key='undo'", null)
                else write("undo", "Previous layout", before)
                checkpoint(55)
                write("current", "Current", proposed)
                checkpoint(80)
                check(current(apps) == proposed) { "Layout verification failed." }
                db.execSQL("UPDATE journal SET result='Verified' WHERE id=?", arrayOf(event))
                db.delete("snapshots", "key='pending'", null)
                checkpoint(95)
            }
        } catch (e: Exception) {
            val result = if (e is CancellationException) "Canceled" else "Stopped"
            db.execSQL("UPDATE journal SET result=? WHERE id=? AND result='Prepared'", arrayOf<Any>(result, event))
            check(current(apps) == before) { "Could not verify rollback. Review backups." }
            throw e
        }
        check(current(apps) == proposed) { "Could not confirm the saved layout. Review backups." }
    }
}
