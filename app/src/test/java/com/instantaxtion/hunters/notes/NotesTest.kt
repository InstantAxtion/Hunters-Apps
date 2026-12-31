package com.instantaxtion.hunters.notes

import android.app.AlertDialog
import android.content.DialogInterface
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File
import java.time.Duration
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class NotesTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var activity: NotesActivity
    private val root get() = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)

    @Before fun fresh() {
        NoteStore(app).use { it.writableDatabase.delete("notes", null, null) }
    }

    private fun drain() {
        repeat(3) {
            NoteStore.io.submit {}.get(20, TimeUnit.SECONDS)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
    private fun texts(v: View = root): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }
    private fun shows(label: String) = texts().any { it.text.toString().contains(label) }
    private fun click(label: String) {
        val control = texts().firstOrNull { it.text.toString() == label }
            ?: error("Missing $label in " + texts().map { it.text })
        val target = generateSequence<View>(control) { it.parent as? View }.first { it.isClickable }
        assertTrue(target.performClick())
        drain()
    }
    private fun field(name: String) = texts().filterIsInstance<EditText>().single { it.hint.toString() == name }
    private fun capture(name: String) {
        if (Build.VERSION.SDK_INT != 35) return
        val dir = File("build/notes-previews").apply { mkdirs() }
        val image = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888)
        root.measure(View.MeasureSpec.makeMeasureSpec(image.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(image.height, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, image.width, image.height)
        root.draw(Canvas(image))
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    @Test fun localStorageSurvivesReopenAndSearchKeepsFullBody() {
        val body = "🌲".repeat(500) + " 100%_ready 'next'\n再见"
        NoteStore(app).use {
            assertEquals(app.noBackupFilesDir.canonicalFile, File(it.writableDatabase.path).canonicalFile.parentFile)
            it.save(Note("one", "Picnic", body))
            it.save(Note("two", "Weekend", "Another trip"))
            assertThrows(IllegalArgumentException::class.java) { it.save(Note("three", "", "  ")) }
            assertEquals(2, it.previews("").size)
        }
        NoteStore(app).use {
            assertEquals(body, it.get("one")!!.body)
            assertEquals("one", it.previews("%_READY").single().id)
            assertEquals("one", it.previews("再见").single().id)
            assertEquals("two", it.previews("weekend").single().id)
            it.delete("two")
            assertEquals(1, it.previews("").size)
        }
    }

    @Test fun warningCreateAutosaveReopenSearchAndConfirmDelete() {
        val first = Robolectric.buildActivity(NotesActivity::class.java).setup()
        activity = first.get()
        drain()
        assertTrue(shows("aren’t backed up"))
        assertTrue(shows("Don’t keep anything important"))
        capture("empty")
        click("+ New note")
        assertTrue(shows("aren’t backed up"))
        field("Title").setText("Weekend walk")
        field("Write a note…").setText("Try the lake trail before lunch.\n\nBring water and a camera.")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        drain()
        assertTrue(shows("Saved on this phone"))
        capture("editor")
        click("Done")
        click("+ New note")
        field("Title").setText("Grocery list")
        field("Write a note…").setText("Peaches, coffee, oat milk")
        // Leave immediately, before the idle timer has fired.
        first.pause().stop().destroy()
        drain()
        val second = Robolectric.buildActivity(NotesActivity::class.java).setup()
        activity = second.get()
        drain()
        assertTrue(shows("Grocery list") && shows("Weekend walk"))
        capture("list")
        field("Search notes").setText("CAMERA")
        drain()
        assertTrue(shows("Weekend walk") && !shows("Grocery list"))
        click("Weekend walk")
        field("Write a note…").append("\nNew idea")
        click("Done")
        click("Weekend walk")
        assertTrue(field("Write a note…").text.toString().endsWith("New idea"))
        click("Delete")
        var dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        drain()
        assertTrue(shows("New idea"))
        field("Write a note…").append("\nA pending edit")
        click("Delete")
        dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        drain()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        drain()
        assertTrue(shows("Grocery list") && !shows("Weekend walk"))
        NoteStore(app).use { assertEquals("Grocery list", it.previews("").single().title) }
        second.pause().stop().destroy()
        drain()
    }

    @Test fun emptyDraftAndRotationDoNotDuplicateOrEraseAnExistingNote() {
        val c = Robolectric.buildActivity(NotesActivity::class.java).setup()
        activity = c.get()
        drain()
        click("+ New note")
        click("Done")
        assertTrue(shows("No notes yet"))
        click("+ New note")
        field("Write a note…").setText("Untitled list")
        c.recreate()
        activity = c.get()
        drain()
        assertEquals("Untitled list", field("Write a note…").text.toString())
        field("Write a note…").setText("")
        click("Done")
        (ShadowAlertDialog.getLatestAlertDialog() as AlertDialog)
            .getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        drain()
        assertTrue(shows("Untitled list"))
        NoteStore(app).use { assertEquals(1, it.previews("").size) }
        c.pause().stop().destroy()
        drain()
    }
}
