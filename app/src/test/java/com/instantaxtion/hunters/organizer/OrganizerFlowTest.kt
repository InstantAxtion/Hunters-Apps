package com.instantaxtion.hunters.organizer

import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.instantaxtion.hunters.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrganizerFlowTest {
    private fun drain() {
        repeat(3) {
            Inventory.io.submit {}.get(20, TimeUnit.SECONDS)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun texts(v: View): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }
    private fun click(v: View, title: String) {
        val labels = texts(v)
        val control = labels.firstOrNull { it.text.toString() == title }
            ?: error("Missing $title in " + labels.map { it.text })
        val target = generateSequence<View>(control) { it.parent as? View }.first { it.isClickable }
        assertTrue("Failed to press $title", target.performClick())
        drain()
    }
    private fun confirm(label: String) {
        val dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        val positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
        assertEquals(label, positive.text.toString())
        positive.performClick()
        drain()
    }
    private fun capture(v: View, name: String) {
        if (Build.VERSION.SDK_INT != 35) return
        val dir = File("build/organizer-previews").apply { mkdirs() }
        val w = 780
        val h = when (name) { "widget" -> 270; "grid" -> 780; else -> 1688 }
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(image))
        File(dir,"$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    @Test fun selectedReferenceIsPrivateAndCancelLeavesNoPartialPicture() {
        val app = RuntimeEnvironment.getApplication()
        val uri = Uri.parse("content://test.local/screenshot")
        val image = Bitmap.createBitmap(180, 240, Bitmap.Config.ARGB_8888)
        image.eraseColor(0xff463d89.toInt())
        val buffer = ByteArrayOutputStream()
        assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, buffer))
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { buffer.toByteArray().inputStream() }
        assertThrows(CancellationException::class.java) {
            References.save(app, "Work", uri) { if (it == 95) throw CancellationException() }
        }
        assertTrue(References.list(app).isEmpty())
        References.save(app, "Work", uri) {}
        val file = References.list(app).single()
        assertEquals("Work", References.label(file))
        assertEquals(app.noBackupFilesDir, file.parentFile?.parentFile)
        val stored = BitmapFactory.decodeFile(file.absolutePath)
        assertEquals(image.width, stored.width)
        assertEquals(image.height, stored.height)
        assertEquals(image.getPixel(3, 3), stored.getPixel(3, 3))
    }

    @Test fun pinningCreatesLauncherIntentsAndRejectsDuplicateAppAcrossLayouts() {
        val c = RuntimeEnvironment.getApplication()
        val manager = c.getSystemService(ShortcutManager::class.java)
        val target = android.content.ComponentName(c, com.instantaxtion.hunters.MainActivity::class.java)
        val app = Tile(null, listOf(target.flattenToString()))
        shadowOf(manager).setIsRequestPinShortcutSupported(false)
        assertNull(HomePins.pinned(c))
        assertThrows(IllegalStateException::class.java) { HomePins.request(c, Surface.HOME, app, "Hunters") }
        assertTrue(manager.pinnedShortcuts.isEmpty())
        shadowOf(manager).setIsRequestPinShortcutSupported(true)
        HomePins.request(c, Surface.HOME, app, "Hunters")
        val launch = manager.pinnedShortcuts.single().intent!!
        assertEquals(Intent.ACTION_MAIN, launch.action)
        assertEquals(target, launch.component)
        assertThrows(IllegalStateException::class.java) { HomePins.request(c, Surface.DRAWER, app, "Hunters") }
        val folder = Tile("Work & travel", app.ids)
        HomePins.request(c, Surface.DRAWER, folder, "Work & travel")
        val entry = manager.pinnedShortcuts.single { it.id == HomePins.id(Surface.DRAWER, folder) }
        assertEquals(OrganizerActivity::class.java.name, entry.intent!!.component!!.className)
        assertTrue(entry.intent!!.getBooleanExtra("drawer", false))
        assertEquals(folder.name, entry.intent!!.getStringExtra("folder"))
        assertEquals(folder.name, entry.intent!!.data!!.lastPathSegment)
        assertNotEquals(HomePins.id(Surface.HOME, folder), entry.id)
        assertEquals(2, manager.pinnedShortcuts.size)
    }

    @Suppress("DEPRECATION")
    @Test fun previewApproveRestartUndoAndRestoreOriginalUsingRealButtons() {
        val app = RuntimeEnvironment.getApplication()
        val pm = shadowOf(app.packageManager)
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val sample = listOf("Bank", "Calendar", "Camera", "ChatGPT", "Clock", "Discord", "Drift Player", "Gallery",
            "Gemini", "Maps", "Music", "Notes", "Phone", "WIMPD", "Weather", "Waze")
        for ((i, name) in sample.withIndex()) {
            val id = "example.demo.app$i"
            val info = ApplicationInfo().apply { packageName = id; enabled = true; nonLocalizedLabel = name }
            val activity = ActivityInfo().apply {
                applicationInfo = info
                packageName = id
                this.name = "$id.Launch"
                exported = true
                enabled = true
                nonLocalizedLabel = name
            }
            pm.installPackage(PackageInfo().apply {
                packageName = id
                applicationInfo = info
                activities = arrayOf(activity)
            })
            pm.addResolveInfoForIntent(intent, ResolveInfo().apply { activityInfo = activity; nonLocalizedLabel = name })
        }

        val controller = Robolectric.buildActivity(OrganizerActivity::class.java).setup()
        val a = controller.get()
        drain()
        assertTrue(texts(a.shell).map { it.text }.toString(), a.ready)
        assertTrue(a.apps.size >= sample.size)
        assertEquals("AI Tools", a.data.apps.first { it.label == "ChatGPT" }.category)
        val start = a.layout
        val host = shadowOf(AppWidgetManager.getInstance(app))
        val id = host.createWidget(HuntersWidget::class.java, R.layout.hunters_widget)
        // createWidget starts the same asynchronous callback as the system host.
        drain()
        assertEquals(4, host.getViewFor(id).findViewById<ViewGroup>(R.id.shortcuts).childCount)
        val before = texts(host.getViewFor(id)).map { it.text.toString() }
        assertTrue(before.toString(), "Bank" in before)
        capture(a.shell, "start")
        val pins = app.getSystemService(ShortcutManager::class.java)
        shadowOf(pins).setIsRequestPinShortcutSupported(true)
        click(a.shell, "Add to home screen")
        assertEquals(Screen.PLACE, a.page)
        click(a.shell, "Add 4 × 4 grid")
        (ShadowAlertDialog.getLatestAlertDialog() as AlertDialog)
            .getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        drain()
        assertTrue(HuntersWidget.ids(a, true).isEmpty())
        host.setRequestPinAppWidgetSupported(false)
        click(a.shell, "Add 4 × 4 grid")
        confirm("Continue")
        confirm("Got it")
        assertTrue(HuntersWidget.ids(a, true).isEmpty())
        host.setRequestPinAppWidgetSupported(true)
        click(a.shell, "Add 4 × 4 grid")
        confirm("Continue")
        val grid = HuntersWidget.ids(a, true).single()
        // Returning from the system placement prompt refreshes the bound widget.
        controller.pause().resume()
        drain()
        assertEquals(Screen.PLACE, a.page)
        val beforeGrid = texts(host.getViewFor(grid)).map { it.text.toString() }
        assertTrue(beforeGrid.toString(), "Bank" in beforeGrid && "1 / 2" in beforeGrid)
        assertEquals(4, host.getViewFor(grid).findViewById<ViewGroup>(R.id.shortcuts).childCount)
        assertTrue(host.getViewFor(grid).findViewById<View>(R.id.next).performClick())
        drain()
        assertTrue(texts(host.getViewFor(grid)).any { it.text.toString() == "2 / 2" })
        assertTrue(host.getViewFor(grid).findViewById<View>(R.id.prev).performClick())
        drain()
        assertEquals(beforeGrid, texts(host.getViewFor(grid)).map { it.text.toString() })
        click(a.shell, "Back to organizer")
        click(a.shell, "Preview organization")
        assertEquals(start, Inventory.history(app).current(a.data.apps))
        val proposed = a.preview!!
        assertNotEquals(start, proposed)
        assertTrue(proposed.home.slots.any { it?.name == "Finance & Banking" })
        capture(a.shell, "preview")
        click(a.shell, "Apply organization")
        // Hold the writer until the real progress screen receives the Cancel tap.
        val gate = CountDownLatch(1)
        Inventory.io.submit { gate.await(20, TimeUnit.SECONDS) }
        try {
            val dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(texts(a.shell).single { it.text.toString() == "Cancel" }.performClick())
        } finally { gate.countDown() }
        drain()
        assertEquals(start, a.layout)
        assertNull(a.data.state.previous)
        assertEquals(before, texts(host.getViewFor(id)).map { it.text.toString() })
        click(a.shell, "Organize all apps")
        click(a.shell, "Apply & add to home screen")
        confirm("Apply")
        assertEquals(proposed, a.layout)
        assertEquals(Screen.PLACE, a.page)
        assertTrue("AI Tools" in texts(host.getViewFor(grid)).map { it.text.toString() })
        capture(host.getViewFor(grid), "grid")
        capture(a.shell, "placement")
        click(a.shell, "Hunters drawer")
        click(a.shell, "Use this layout on the grid")
        confirm("Switch")
        assertEquals(Surface.DRAWER, HuntersWidget.gridSource(app))
        assertEquals(proposed, a.layout)
        assertFalse(texts(a.shell).any { it.text.toString() == "Add 4 × 4 grid" })
        click(a.shell, "AI Tools")
        (ShadowAlertDialog.getLatestAlertDialog() as AlertDialog)
            .getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        drain()
        assertTrue(pins.pinnedShortcuts.isEmpty())
        click(a.shell, "AI Tools")
        confirm("Continue")
        assertEquals("AI Tools", pins.pinnedShortcuts.single().shortLabel.toString())
        assertEquals(proposed, a.layout)
        click(a.shell, "Back to organizer")
        assertNotEquals(before, texts(host.getViewFor(id)).map { it.text.toString() })
        capture(a.shell, "organized")
        capture(host.getViewFor(id), "widget")
        val grouped = texts(host.getViewFor(id)).map { it.text.toString() }
        controller.pause().stop().destroy()
        // Simulate a widget host still showing the pre-commit layout on reopening.
        HuntersWidget.refresh(app, start, a.data.apps)
        drain()
        assertEquals(before, texts(host.getViewFor(id)).map { it.text.toString() })

        val second = Robolectric.buildActivity(OrganizerActivity::class.java).setup()
        val b = second.get()
        drain()
        assertEquals(proposed, b.layout)
        assertEquals(grouped, texts(host.getViewFor(id)).map { it.text.toString() })
        click(b.shell, "Undo last organization")
        confirm("Undo")
        assertEquals(start.encode(), b.layout.encode())
        assertEquals(before, texts(host.getViewFor(id)).map { it.text.toString() })
        assertEquals(beforeGrid, texts(host.getViewFor(grid)).map { it.text.toString() })
        // Android owns the shortcut. Undo rolls back both widgets without deleting user pins.
        assertEquals(1, pins.pinnedShortcuts.size)
        capture(b.shell, "undone")
        click(b.shell, "Organize all apps")
        click(b.shell, "Apply organization")
        confirm("Apply")
        click(b.shell, "Manage backups")
        capture(b.shell, "backups")
        click(b.shell, "Restore original layout")
        confirm("Restore")
        assertEquals(start, b.layout)
        click(b.shell, "Customize")
        capture(b.shell, "settings")
        second.pause().stop().destroy()
    }
}
