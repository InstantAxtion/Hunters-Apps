package com.instantaxtion.hunters

import android.appwidget.AppWidgetManager
import android.content.ComponentName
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
}
