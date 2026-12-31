package com.instantaxtion.hunters.organizer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.util.LruCache
import android.view.View
import android.widget.RemoteViews
import com.instantaxtion.hunters.R

/** Shared by the widget and the native drawer. Pixel data is only cached in RAM. */
object Art {
    private val cache = LruCache<String, Bitmap>(160)
    fun clear() = cache.evictAll()
    fun image(c: Context, tile: Tile): Bitmap {
        val key = tile.name?.let { it + "|" + tile.ids.take(4).joinToString() } ?: tile.ids.first()
        cache.get(key)?.let { return it }
        val result = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val surface = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (tile.name == null) {
            val component = requireNotNull(ComponentName.unflattenFromString(key))
            val tool = Inventory.builtIn(component)
            val icon = runCatching { tool?.let { c.getDrawable(it.image) } ?: c.packageManager.getActivityIcon(component) }
                .getOrElse { c.packageManager.defaultActivityIcon }
            icon.setBounds(0, 0, 112, 112)
            icon.draw(surface)
        } else {
            val color = FolderColors.color(tile.name)
            paint.shader = LinearGradient(0f, 0f, 55f, 112f, color, 0xff000000.toInt() or ((color ushr 1) and 0x7f7f7f), Shader.TileMode.CLAMP)
            surface.drawRoundRect(0f, 0f, 112f, 112f, 28f, 28f, paint)
            paint.shader = null
            tile.ids.take(4).forEachIndexed { i, id ->
                val x = 10 + i % 2 * 48
                val y = 10 + i / 2 * 48
                surface.drawBitmap(image(c, Tile(null, listOf(id))), null, Rect(x, y, x + 44, y + 44), paint)
            }
        }
        cache.put(key, result)
        return result
    }
}

class HomeGridWidget : HuntersWidget()

open class HuntersWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PAGE && intent.action != AppWidgetManager.ACTION_APPWIDGET_UPDATE &&
            intent.action != AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED) {
            super.onReceive(context, intent)
            return
        }
        val result = goAsync()
        val c = context.applicationContext
        val grid = this is HomeGridWidget
        Inventory.io.execute {
            try {
                if (ids(c, grid).isNotEmpty()) {
                    val apps = Inventory.scan(c)
                    val layout = Inventory.history(c).current(apps)
                    val id = intent.getIntExtra("widget", -1)
                    val delta = intent.getIntExtra("delta", 0).coerceIn(-1, 1)
                    render(c, layout, apps, grid, id, delta)
                }
            } catch (_: Exception) {
                // Keep the previous page if storage or Android's widget host is unavailable.
            } finally { result?.finish() }
        }
    }

    companion object {
        private const val PAGE = "com.instantaxtion.hunters.PAGE"
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        private fun provider(c: Context, grid: Boolean) =
            ComponentName(c, if (grid) HomeGridWidget::class.java else HuntersWidget::class.java)

        fun ids(c: Context, grid: Boolean = false): IntArray =
            AppWidgetManager.getInstance(c).getAppWidgetIds(provider(c, grid))

        internal fun gridSource(c: Context) =
            if (c.getSharedPreferences("organizer", Context.MODE_PRIVATE).getBoolean("gridFromDrawer", false))
                Surface.DRAWER else Surface.HOME

        internal fun selectSource(c: Context, source: Surface) {
            require(source != Surface.BOTH)
            c.getSharedPreferences("organizer", Context.MODE_PRIVATE).edit()
                .putBoolean("gridFromDrawer", source == Surface.DRAWER).apply()
        }

        fun refresh(c: Context, layout: Layout, apps: List<LaunchApp>) {
            val compact = runCatching { render(c, layout, apps, false) }
            render(c, layout, apps, true)
            compact.getOrThrow()
        }

        private fun render(c: Context, layout: Layout, apps: List<LaunchApp>, grid: Boolean,
                           changed: Int = -1, delta: Int = 0) {
            val manager = AppWidgetManager.getInstance(c)
            val source = if (grid) gridSource(c) else Surface.HOME
            val board = layout.board(source)
            val labels = apps.associate { it.id to it.label }
            val perPage = if (grid) 16 else 4
            val content = board.pages(perPage)
            val pages = content.size
            for (id in ids(c, grid)) {
                if (changed >= 0 && id != changed) continue
                val options = manager.getAppWidgetOptions(id)
                val page = Math.floorMod(options.getInt("hunters.page", 0).coerceIn(0, pages - 1) + delta, pages)
                if (page != options.getInt("hunters.page", 0))
                    manager.updateAppWidgetOptions(id, Bundle().apply { putInt("hunters.page", page) })
                val views = RemoteViews(c.packageName, if (grid) R.layout.home_grid else R.layout.hunters_widget)
                fun nav(view: Int, direction: Int) {
                    val click = Intent(PAGE).setComponent(provider(c, grid))
                        .setData(Uri.parse("hunters://widget/$id/page/$direction"))
                        .putExtra("widget", id).putExtra("delta", direction)
                    views.setOnClickPendingIntent(view, PendingIntent.getBroadcast(c, id, click, FLAGS))
                    views.setViewVisibility(view, if (pages > 1) View.VISIBLE else View.GONE)
                }
                nav(R.id.prev, -1)
                nav(R.id.next, 1)
                views.setTextViewText(R.id.page, "${page + 1} / $pages")
                val open = Intent(c, OrganizerActivity::class.java)
                views.setOnClickPendingIntent(R.id.widget_title, PendingIntent.getActivity(c, id, open, FLAGS))
                views.removeAllViews(R.id.shortcuts)
                for (line in 0 until perPage / 4) {
                    val row = if (grid) RemoteViews(c.packageName, R.layout.grid_row) else views
                    for (column in 0..3) {
                        val tile = content[page].getOrNull(line * 4 + column)
                        val cell = RemoteViews(c.packageName, if (grid) R.layout.grid_cell else R.layout.widget_shortcut)
                        if (tile == null) cell.setViewVisibility(R.id.shortcut, View.INVISIBLE)
                        else {
                            val label = tile.name ?: labels.getValue(tile.ids.single())
                            cell.setTextViewText(R.id.shortcut_label, tile.name?.let(FolderColors::shortName) ?: label)
                            cell.setContentDescription(R.id.shortcut, label)
                            cell.setImageViewBitmap(R.id.shortcut_icon, Art.image(c, tile))
                            val intent = HomePins.intent(c, source, tile)
                            cell.setOnClickPendingIntent(R.id.shortcut, PendingIntent.getActivity(c, id, intent, FLAGS))
                        }
                        row.addView(if (grid) R.id.grid_row else R.id.shortcuts, cell)
                    }
                    if (grid) views.addView(R.id.shortcuts, row)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
