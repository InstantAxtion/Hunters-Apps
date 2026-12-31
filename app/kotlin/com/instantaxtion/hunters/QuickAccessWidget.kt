package com.instantaxtion.hunters

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.instantaxtion.hunters.notes.NotesActivity
import com.instantaxtion.hunters.organizer.OrganizerActivity

class NotesWidget : QuickAccessWidget(BuiltIn.NOTES)
class OrganizerWidget : QuickAccessWidget(BuiltIn.ORGANIZER)

enum class BuiltIn(val key: String, val label: Int, val image: Int, val target: Class<*>, val provider: Class<*>) {
    NOTES("notes", R.string.notes_short, R.drawable.builtin_notes, NotesActivity::class.java, NotesWidget::class.java),
    ORGANIZER("organizer", R.string.organizer_short, R.drawable.builtin_organizer,
        OrganizerActivity::class.java, OrganizerWidget::class.java);

    // Only ship the icon, name and explicit launch intent to the launcher. No note or layout data.
    fun views(c: Context) = RemoteViews(c.packageName, R.layout.quick_access).apply {
        setImageViewResource(R.id.quick_icon, image)
        setTextViewText(R.id.quick_label, c.getString(label))
        val open = Intent(c, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        setOnClickPendingIntent(R.id.quick_access, PendingIntent.getActivity(
            c, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    }
}

abstract class QuickAccessWidget(private val app: BuiltIn) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) manager.updateAppWidget(id, app.views(context))
    }

    companion object {
        @JvmStatic fun request(context: Context, key: String): String {
            val app = BuiltIn.entries.find { it.key == key } ?: return "invalid"
            return try {
                val manager = AppWidgetManager.getInstance(context)
                val name = ComponentName(context, app.provider)
                when {
                    manager.getAppWidgetIds(name).isNotEmpty() -> "exists"
                    !manager.isRequestPinAppWidgetSupported -> "manual"
                    else -> {
                        val extras = Bundle().apply {
                            putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, app.views(context))
                        }
                        if (manager.requestPinAppWidget(name, extras, null)) "requested" else "manual"
                    }
                }
            } catch (_: RuntimeException) { "manual" }
        }
    }
}
