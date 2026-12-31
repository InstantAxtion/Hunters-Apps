package com.instantaxtion.hunters.organizer

import android.content.Context
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HistoryTest {
    private lateinit var context: Context
    private lateinit var db: History
    private val apps = listOf("Zoey", "Amy", "Camera", "Travel", "WIMPD", "Bank", "Find", "Track", "Mail", "Messages")
        .mapIndexed { i, name -> LaunchApp("demo.$i/.Main", name, "Folder " + (i / 2), 10 + (i % 2)) }
    private val initial = Layout().append(apps)
    private val first = Planner.arrange(initial, apps, Rules())

    @Before fun create() {
        context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("organizer.db")
        db = History(context)
    }
    @After fun done() = db.close()

    private fun reopen() { db.close(); db = History(context) }
    private fun restore(target: Backup, installed: List<LaunchApp> = apps) {
        db.apply(installed, db.current(installed), db.restoreTarget(target, installed), target)
    }

    @Test fun undoChecksEverySlotFolderAndMemberOnBothSurfacesAfterReopen() {
        assertEquals(initial, db.current(apps))
        assertEquals(5, first.drawer.slots.size)
        db.apply(apps, initial, first)
        reopen()
        assertEquals(first, db.current(apps))
        restore(db.state(apps).previous!!)
        reopen()
        assertEquals(initial.encode(), db.current(apps).encode())
        assertNull(db.state(apps).previous)
        assertEquals("Undo", db.state(apps).records.first().action)
    }

    @Test fun originalAndNamedCopiesSurviveMultipleChanges() {
        val plain = db.save("Before", apps, initial)
        db.apply(apps, initial, first)
        val grouped = db.save("Travel", apps, first)
        val second = Planner.arrange(first, apps, Rules(Surface.HOME, frequent = true, preserve = false))
        assertNotEquals(first.home, second.home)
        assertEquals(first.drawer, second.drawer)
        db.apply(apps, first, second)
        reopen()
        restore(db.state(apps).previous!!)
        assertEquals(first, db.current(apps))
        restore(db.state(apps).original!!)
        assertEquals(initial, db.current(apps))
        restore(grouped)
        assertEquals(first, db.current(apps))
        restore(plain)
        assertEquals(initial, db.current(apps))
        assertEquals(2, db.state(apps).backups.size)
    }

    @Test fun cancelAtEveryBoundaryPreservesPriorUndoAndOriginal() {
        db.apply(apps, initial, first)
        val second = Planner.arrange(first, apps, Rules(preserve = false, frequent = true))
        for (step in listOf(10, 30, 55, 80, 95)) {
            assertThrows(CancellationException::class.java) {
                db.apply(apps, first, second) { if (it == step) throw CancellationException() }
            }
            reopen()
            assertEquals(first, db.current(apps))
            assertEquals(initial, db.restoreTarget(db.state(apps).previous!!, apps))
            assertEquals(initial, db.restoreTarget(db.state(apps).original!!, apps))
        }
        assertEquals("Canceled", db.state(apps).records.first().result)
    }

    @Test fun interruptedDuringWriteLeavesNoPartialStateAndJournalRecovers() {
        // A non-Exception interruption skips the normal failure handling.
        assertThrows(AssertionError::class.java) {
            db.apply(apps, initial, first) { if (it == 95) throw AssertionError("interrupted") }
        }
        reopen()
        assertEquals(initial, db.current(apps))
        assertNull(db.state(apps).original)
        assertEquals("Interrupted before commit", db.state(apps).records.first().result)
        db.apply(apps, initial, first)
        restore(db.state(apps).previous!!)
        assertEquals(initial, db.current(apps))
    }

    @Test fun corruptedRecoveryCopyAndCorruptedUndoCannotChangeLayout() {
        assertThrows(IllegalStateException::class.java) {
            db.apply(apps, initial, first) {
                if (it == 30) db.writableDatabase.execSQL("UPDATE snapshots SET body='bad' WHERE key='pending'")
            }
        }
        assertEquals(initial, db.current(apps))
        db.apply(apps, initial, first)
        db.writableDatabase.execSQL("UPDATE snapshots SET body='bad' WHERE key='undo'")
        assertThrows(IllegalStateException::class.java) { restore(db.state(apps).previous!!) }
        assertEquals(first, db.current(apps))
        restore(db.state(apps).original!!)
        assertEquals(initial, db.current(apps))
    }

    @Test fun stalePreviewMissingAppsAndNewInstallAreHandledSafely() {
        db.apply(apps, initial, first)
        val undo = db.state(apps).previous!!
        assertThrows(IllegalStateException::class.java) { db.apply(apps, initial, first) }
        assertThrows(IllegalStateException::class.java) { restore(undo, apps.drop(1)) }
        val more = apps + LaunchApp("new/.Main", "New", "Folder 0")
        val newOnly = Planner.arrange(first.append(more), more, Rules(newOnly = true))
        assertEquals(first.home.slots[0]!!.ids + "new/.Main", newOnly.home.slots[0]!!.ids)
        restore(undo, more)
        assertEquals(initial.append(more), db.current(more))
    }

    @Test fun locksKeepIndexesAndPreventImplicitFolderChanges() {
        val last = initial.home.ids.last()
        val rules = Rules(lockedApps = setOf(last), surface = Surface.HOME)
        val result = Planner.arrange(initial, apps, rules)
        assertEquals(initial.home.slots.last(), result.home.slots.last())
        assertEquals(initial.drawer, result.drawer)
        val both = Planner.arrange(first, apps, Rules(lockedFolders = setOf("Folder 0"),
            assigned = mapOf(apps.last().id to "Folder 0"), preserve = false))
        assertEquals(first.drawer.slots[0], both.drawer.slots[0])
        assertEquals(apps.size, both.drawer.ids.distinct().size)
        assertEquals(rules, Rules.decode(rules.encode()))
        assertEquals(result, Layout.decode(result.encode()))
    }

    @Test fun compactRowsLeaveUnknownAppsLooseAndUndoEveryEntry() {
        val unknown = (1..47).map {
            LaunchApp("local.$it/.Launch", "Zeta " + it.toString().padStart(2, '0'), "")
        }
        val known = Groups.choices.dropLast(1).flatMapIndexed { i, name ->
            (0..12).map { LaunchApp("sample.$i.$it/.Launch", "App $i $it", name) }
        }
        val all = known + unknown.reversed()
        val base = Layout().append(all)
        val organized = Planner.arrange(base, all, Rules())
        val tiles = organized.home.slots.map { checkNotNull(it) }
        val folders = tiles.takeWhile { it.name != null }
        assertEquals(13, folders.size)
        assertEquals(13, folders.map { FolderColors.color(it.name!!) }.distinct().size)
        val colors = folders.map { FolderColors.order(it.name) }
        assertEquals(colors.sorted(), colors)
        assertEquals(unknown.map { it.id }, tiles.drop(13).map { assertNull(it.name); it.ids.single() })
        assertEquals(listOf(16, 16, 16, 12), organized.home.pages(16).map { it.size })
        assertEquals(organized.home, organized.drawer)
        db.apply(all, base, organized)
        reopen()
        restore(db.state(all).previous!!, all)
        assertEquals(base.encode(), db.current(all).encode())
        val last = Layout().append(known).home.ids.last()
        val sparse = Planner.arrange(Layout().append(known), known, Rules(lockedApps = setOf(last)))
        assertEquals(Layout().append(known).home.positions()[last], sparse.home.positions()[last])
        assertTrue(sparse.home.pages(16).all { row -> row.any { it != null } })
        assertTrue(sparse.home.pages(16).size <= 2)
    }

    @Test fun catalogRecognitionUsesPackagesAndHonorsOverrides() {
        val info = android.content.pm.ApplicationInfo()
        val targets = mapOf("app.drift.player" to "Entertainment", "app.drift.player.solo" to "Entertainment",
            "com.instantaxtion.hunters" to "Utilities", "com.instantaxtion.wimpd" to "Finance & Banking")
        val detected = targets.map { (pkg, category) ->
            val guess = Groups.guess(pkg, "Renamed", info)
            assertEquals(category, guess)
            LaunchApp("$pkg/.Main", pkg, guess)
        }
        assertEquals("", Groups.guess("local.xyz", "Zeta", info))
        val custom = Rules(groupHunters = true, assigned = mapOf(detected.last().id to ""))
        val result = Planner.arrange(Layout().append(detected), detected, Rules.decode(custom.encode()))
        assertEquals(Groups.HUNTERS, result.home.slots.first()?.name)
        assertEquals(3, result.home.slots.first()?.ids?.size)
        assertNull(result.home.slots.last()?.name)
        assertEquals(detected.last().id, result.home.slots.last()?.ids?.single())
        val tools = Inventory.scan(context).filter { Inventory.builtIn(Inventory.intent(it.id).component!!) != null }
        assertEquals(setOf("Notes", "App Organizer"), tools.map { it.label }.toSet())
        assertTrue(Inventory.keys(context).containsAll(tools.map { it.id }))
    }
}
