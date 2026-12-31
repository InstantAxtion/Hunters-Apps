package com.instantaxtion.hunters

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import java.io.File
import kotlin.math.roundToInt
import org.robolectric.annotation.GraphicsMode
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.instantaxtion.hunters.notes.NotesActivity
import com.instantaxtion.hunters.organizer.OrganizerActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35])
class QuickAccessTest {
    @Test fun bothWidgetsOpenTheirOwnActivityWithoutNoteContents() {
        val c = RuntimeEnvironment.getApplication()
        val host = shadowOf(AppWidgetManager.getInstance(c))
        val notes = host.createWidget(NotesWidget::class.java, R.layout.quick_access)
        val organizer = host.createWidget(OrganizerWidget::class.java, R.layout.quick_access)
        for ((id, name, target) in listOf(
            Triple(notes, "Notes", NotesActivity::class.java),
            Triple(organizer, "Organizer", OrganizerActivity::class.java))) {
            val view = host.getViewFor(id)
            assertEquals(name, view.findViewById<TextView>(R.id.quick_label).text.toString())
            assertNotNull(view.findViewById<ImageView>(R.id.quick_icon).drawable)
            assertTrue(view.findViewById<View>(R.id.quick_access).performClick())
            val intent = shadowOf(c).nextStartedActivity
            assertEquals(ComponentName(c, target), intent.component)
            assertNull(intent.data)
            assertTrue(intent.extras?.isEmpty != false)
        }
    }

    @Test fun pinRequestsRespectServiceSupportAndPreventDuplicates() {
        val c = RuntimeEnvironment.getApplication()
        val manager = AppWidgetManager.getInstance(c)
        val host = shadowOf(manager)
        host.setRequestPinAppWidgetSupported(false)
        assertEquals("manual", QuickAccessWidget.request(c, "notes"))
        host.setRequestPinAppWidgetSupported(true)
        assertEquals("invalid", QuickAccessWidget.request(c, "unrelated"))
        for (app in BuiltIn.entries) {
            assertEquals("requested", QuickAccessWidget.request(c, app.key))
            assertEquals("exists", QuickAccessWidget.request(c, app.key))
            assertEquals(1, manager.getAppWidgetIds(ComponentName(c, app.provider)).size)
        }
    }

    @Test fun launcherSizesBothAppIconsAndRejectsDuplicates() {
        val c = RuntimeEnvironment.getApplication()
        val manager = c.getSystemService(ShortcutManager::class.java)
        shadowOf(manager).setIsRequestPinShortcutSupported(false)
        assertEquals("unsupported", QuickAccessWidget.requestIcon(c, "notes"))
        shadowOf(manager).setIsRequestPinShortcutSupported(true)
        assertEquals("invalid", QuickAccessWidget.requestIcon(c, "other"))
        for (app in BuiltIn.entries) {
            assertEquals("requested", QuickAccessWidget.requestIcon(c, app.key))
            val pin = manager.pinnedShortcuts.single { it.shortLabel == c.getString(app.label) }
            assertEquals(ComponentName(c, app.target), pin.intent!!.component)
            assertNull(pin.intent!!.data)
            assertEquals("pinned", QuickAccessWidget.requestIcon(c, app.key))
            assertTrue(AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, app.provider)).isEmpty())
        }
        assertEquals(2, manager.pinnedShortcuts.size)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun widgetsStayAtSystemIconSizeEvenOnUpgradeFromTwoCells() {
        val c = RuntimeEnvironment.getApplication()
        val manager = AppWidgetManager.getInstance(c)
        val host = shadowOf(manager)
        val density = c.resources.displayMetrics.density
        val iconSize = c.resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
        fun dp(n: Int) = (n * density).roundToInt()

        for (app in BuiltIn.entries) {
            val provider = if (app == BuiltIn.NOTES) NotesWidget() else OrganizerWidget()
            val id = host.createWidget(provider.javaClass, R.layout.quick_access)
            fun resize(width: Int, height: Int, upgrade: Boolean = false): Int {
                val options = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
                }
                manager.updateAppWidgetOptions(id, options)
                if (upgrade) QuickAccessWidget.refreshAfterUpgrade(c)
                else provider.onAppWidgetOptionsChanged(c, manager, id, options)
                val view = host.getViewFor(id)
                val w = dp(width)
                val h = dp(height)
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                val label = view.findViewById<TextView>(R.id.quick_label)
                assertEquals(if (width < 62 || dp(height) < iconSize + dp(20)) View.GONE else View.VISIBLE, label.visibility)
                assertEquals(c.getString(app.label), view.contentDescription)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                view.draw(canvas)
                val icon = view.findViewById<ImageView>(R.id.quick_icon)
                assertTrue(kotlin.math.abs(w - (icon.left + icon.right)) <= 1)
                val y = icon.top + icon.height / 2
                val visiblePixels = (0 until w).count { Color.alpha(bitmap.getPixel(it, y)) > 100 }
                val directory = File("build/widget-previews").apply { mkdirs() }
                File(directory, "${app.key}-$width-$height.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
                assertTrue(view.performClick())
                assertEquals(ComponentName(c, app.target), shadowOf(c).nextStartedActivity.component)
                return visiblePixels
            }
            for ((width,height) in listOf(130 to 144, 48 to 52, 40 to 40, 210 to 220, 120 to 55, 72 to 90)) {
                val expected = minOf(dp(width), dp(height), iconSize)
                val actual = resize(width, height, upgrade = width == 130)
                assertTrue("${app.key} at $width x $height: $actual pixels, expected $expected",
                    actual in (expected - dp(2))..expected)
            }
            assertEquals(1, manager.getAppWidgetIds(ComponentName(c, app.provider)).size)
        }
    }
}
