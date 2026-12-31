package com.instantaxtion.hunters

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.instantaxtion.hunters.notes.NotesActivity
import com.instantaxtion.hunters.organizer.HomePins
import com.instantaxtion.hunters.organizer.OrganizerActivity
import com.instantaxtion.hunters.organizer.Surface
import com.instantaxtion.hunters.organizer.Tile

class NotesWidget : QuickAccessWidget(BuiltIn.NOTES)
class OrganizerWidget : QuickAccessWidget(BuiltIn.ORGANIZER)

enum class BuiltIn(val key: String, val label: Int, val image: Int, val target: Class<*>, val provider: Class<*>) {
    NOTES("notes", R.string.notes_short, R.drawable.builtin_notes, NotesActivity::class.java, NotesWidget::class.java),
    ORGANIZER("organizer", R.string.organizer_short, R.drawable.builtin_organizer,
        OrganizerActivity::class.java, OrganizerWidget::class.java);

    // Only ship the icon, name and explicit launch intent to the launcher. No note or layout data.
    fun views(c: Context, options: Bundle = Bundle.EMPTY) = RemoteViews(c.packageName, R.layout.quick_access).apply {
        // Reserve space for a caption only when the full system-sized icon still fits.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val fontScale = c.resources.configuration.fontScale.coerceAtLeast(1f)
        val iconSize = c.resources.getDimension(android.R.dimen.app_icon_size) / c.resources.displayMetrics.density
        val compact = width < 62 * fontScale || height < iconSize + 20 * fontScale
        setViewVisibility(R.id.quick_label, if (compact) View.GONE else View.VISIBLE)
        setContentDescription(R.id.quick_access, c.getString(label))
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
        for (id in ids) manager.updateAppWidget(id, app.views(context, manager.getAppWidgetOptions(id)))
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        manager.updateAppWidget(id, app.views(context, options))
    }

    companion object {
        @JvmStatic fun refreshAfterUpgrade(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            for (app in BuiltIn.entries) {
                for (id in manager.getAppWidgetIds(ComponentName(context, app.provider))) {
                    manager.updateAppWidget(id, app.views(context, manager.getAppWidgetOptions(id)))
                }
            }
        }

        // Share the organizer's shortcut ID and explicit target, so either entry point detects a pin.
        @JvmStatic fun requestIcon(context: Context, key: String): String {
            val app = BuiltIn.entries.find { it.key == key } ?: return "invalid"
            val tile = Tile(null, listOf(ComponentName(context, app.target).flattenToString()))
            return try {
                val pinned = HomePins.pinned(context) ?: return "unsupported"
                if (HomePins.id(Surface.HOME, tile) in pinned) return "pinned"
                HomePins.request(context, Surface.HOME, tile, context.getString(app.label))
                "requested"
            } catch (_: RuntimeException) { "unsupported" }
        }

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
