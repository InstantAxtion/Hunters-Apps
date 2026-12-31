package com.instantaxtion.hunters

import android.appwidget.AppWidgetManager
import android.content.ComponentName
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

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun existingWidgetsFillOneCellAndGrowWhenResized() {
        val c = RuntimeEnvironment.getApplication()
        val manager = AppWidgetManager.getInstance(c)
        val host = shadowOf(manager)
        val density = c.resources.displayMetrics.density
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
                assertEquals(if (width < 84 || height < 88) View.GONE else View.VISIBLE, label.visibility)
                assertEquals(c.getString(app.label), view.contentDescription)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                view.draw(canvas)
                val y = view.findViewById<ImageView>(R.id.quick_icon).height / 2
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
            assertTrue(resize(48, 52, upgrade = true) >= dp(46))
            assertTrue(resize(130, 144) >= dp(115))
            assertTrue(resize(210, 220) >= dp(180))
            assertTrue(resize(120, 55) >= dp(53))
            assertEquals(1, manager.getAppWidgetIds(ComponentName(c, app.provider)).size)
        }
    }
}
