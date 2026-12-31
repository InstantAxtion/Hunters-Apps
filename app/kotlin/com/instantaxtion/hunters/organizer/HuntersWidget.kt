package com.instantaxtion.hunters.organizer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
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
    private val colors = intArrayOf(0xff6b57b1.toInt(), 0xff326689.toInt(), 0xff983f61.toInt(),
        0xff356968.toInt(), 0xff995939.toInt(), 0xff504f9f.toInt())
    fun color(name: String) = colors[Math.floorMod(name.hashCode(), colors.size)]
    fun clear() = cache.evictAll()
    fun image(c: Context, tile: Tile): Bitmap {
        val key = tile.name?.let { it + "|" + tile.ids.take(4).joinToString() } ?: tile.ids.first()
        cache.get(key)?.let { return it }
        val result = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val surface = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (tile.name == null) {
            val icon = runCatching { c.packageManager.getActivityIcon(ComponentName.unflattenFromString(key)!!) }
                .getOrElse { c.packageManager.defaultActivityIcon }
            icon.setBounds(0, 0, 112, 112)
            icon.draw(surface)
        } else {
            paint.color = color(tile.name)
            surface.drawRoundRect(0f, 0f, 112f, 112f, 28f, 28f, paint)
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

class HuntersWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PAGE && intent.action != AppWidgetManager.ACTION_APPWIDGET_UPDATE &&
            intent.action != AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED) {
            super.onReceive(context, intent)
            return
        }
        val result = goAsync()
        val c = context.applicationContext
        Inventory.io.execute {
            try {
                val manager = AppWidgetManager.getInstance(c)
                val ids = manager.getAppWidgetIds(ComponentName(c, HuntersWidget::class.java))
                if (ids.isNotEmpty()) {
                    val apps = Inventory.scan(c)
                    val board = Inventory.history(c).current(apps).home
                    val id = intent.getIntExtra("widget", -1)
                    val delta = intent.getIntExtra("delta", 0).coerceIn(-1, 1)
                    refresh(c, board, apps, id, delta)
                }
            } catch (_: Exception) {
                // Keep the previously displayed page if storage cannot be read.
            } finally { result?.finish() }
        }
    }

    companion object {
        private const val PAGE = "com.instantaxtion.hunters.PAGE"
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        fun ids(c: Context): IntArray = AppWidgetManager.getInstance(c)
            .getAppWidgetIds(ComponentName(c, HuntersWidget::class.java))

        fun refresh(c: Context, board: Board, apps: List<LaunchApp>, changed: Int = -1, delta: Int = 0) {
            val manager = AppWidgetManager.getInstance(c)
            val labels = apps.associate { it.id to it.label }
            val pages = ((board.slots.size + 3) / 4).coerceAtLeast(1)
            for (id in ids(c)) {
                if (changed >= 0 && id != changed) continue
                val options = manager.getAppWidgetOptions(id)
                val page = Math.floorMod(options.getInt("hunters.page", 0).coerceIn(0, pages - 1) + delta, pages)
                if (page != options.getInt("hunters.page", 0))
                    manager.updateAppWidgetOptions(id, Bundle().apply { putInt("hunters.page", page) })
                val views = RemoteViews(c.packageName, R.layout.hunters_widget)
                fun nav(view: Int, direction: Int) {
                    val click = Intent(c, HuntersWidget::class.java).setAction(PAGE)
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
                for (offset in 0..3) {
                    val tile = board.slots.getOrNull(page * 4 + offset)
                    val cell = RemoteViews(c.packageName, R.layout.widget_shortcut)
                    if (tile == null) cell.setViewVisibility(R.id.shortcut, View.INVISIBLE)
                    else {
                        val label = tile.name ?: labels.getValue(tile.ids.single())
                        cell.setTextViewText(R.id.shortcut_label, label)
                        cell.setImageViewBitmap(R.id.shortcut_icon, Art.image(c, tile))
                        val intent = if (tile.name == null) Inventory.intent(tile.ids.single())
                        else Intent(c, OrganizerActivity::class.java)
                            .setData(Uri.parse("hunters://widget/$id/folder/" + Uri.encode(tile.name)))
                            .putExtra("folder", tile.name)
                        cell.setOnClickPendingIntent(R.id.shortcut, PendingIntent.getActivity(c, id, intent, FLAGS))
                    }
                    views.addView(R.id.shortcuts, cell)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
