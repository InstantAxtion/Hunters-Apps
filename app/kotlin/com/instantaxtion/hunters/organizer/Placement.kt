package com.instantaxtion.hunters.organizer

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.view.Gravity
import android.widget.LinearLayout
import com.instantaxtion.hunters.MainActivity

/** Android owns placement. Never submit a batch or infer success from a request being accepted. */
internal object HomePins {
    fun id(source: Surface, tile: Tile): String {
        // One icon per launch component, even if both boards contain the app.
        val key = if (tile.name == null) "app/" + tile.ids.single() else "folder/$source/" + tile.name
        return "hunters-" + digest(key)
    }

    fun intent(c: Context, source: Surface, tile: Tile): Intent {
        if (tile.name == null) return Inventory.intent(tile.ids.single())
        return Intent(c, OrganizerActivity::class.java).setAction(Intent.ACTION_VIEW)
            .setData(Uri.Builder().scheme("hunters").authority("folder")
                .appendPath(source.name).appendPath(tile.name).build())
            .putExtra("folder", tile.name)
            .putExtra("drawer", source == Surface.DRAWER)
    }

    fun pinned(c: Context): Set<String>? = runCatching {
        val service = c.getSystemService(ShortcutManager::class.java)
        if (!service.isRequestPinShortcutSupported) null else service.pinnedShortcuts.map { it.id }.toSet()
    }.getOrNull()

    fun request(c: Context, source: Surface, tile: Tile, label: String) {
        val key = id(source, tile)
        val current = checkNotNull(pinned(c)) { "This launcher doesn’t support shortcut requests. Try the grid." }
        check(key !in current) { "Android already lists this shortcut as pinned." }
        val info = ShortcutInfo.Builder(c, key)
            .setActivity(ComponentName(c, MainActivity::class.java))
            .setShortLabel(label)
            .setIcon(Icon.createWithBitmap(Art.image(c, tile)))
            .setIntent(intent(c, source, tile))
            .build()
        check(c.getSystemService(ShortcutManager::class.java).requestPinShortcut(info, null)) {
            "Android couldn’t start placement. Try the grid."
        }
    }
}

internal fun OrganizerActivity.placement() {
    val source = placementSource
    val board = layout.board(source)
    val existing = runCatching { HuntersWidget.ids(this, true).isNotEmpty() }.getOrNull()
    val active = existing == true && HuntersWidget.gridSource(this) == source
    val pinned = HomePins.pinned(this)
    val pages = ((board.slots.size + 15) / 16).coerceAtLeast(1)
    placementPage = placementPage.coerceIn(0, pages - 1)
    body.line("Use this layout", 23, TEXT, true, 6)
    body.line("Add the full grid or tap an item below to pin a single shortcut. Your launcher controls placement.", 14, MUTED, top = 6)
    if (layout.drawer.slots != layout.home.slots || existing == true) {
        body.segment(listOf("Hunters drawer", "Home widget"), if (source == Surface.DRAWER) 0 else 1) {
            placementSource = if (it == 0) Surface.DRAWER else Surface.HOME
            placementPage = 0
            render(Screen.PLACE)
        }
    }
    body.box(14, "#242039", 12) {
        row {
            val back = button("‹") { placementPage--; render(Screen.PLACE, true) }
            val next = button("›") { placementPage++; render(Screen.PLACE, true) }
            back.contentDescription = "Previous page"
            next.contentDescription = "Next page"
            back.isEnabled = placementPage > 0
            next.isEnabled = placementPage + 1 < pages
            if (pages > 1) place(back, dp(44))
            val title = if (pages > 1) "Page ${placementPage + 1} of $pages" else "Home screen preview"
            place(label(title, 14, LILAC, true).apply { gravity = Gravity.CENTER }, 0, WRAP, 1f)
            if (pages > 1) place(next, dp(44))
        }
        val used = (board.slots.size - placementPage * 16).coerceIn(1, 16)
        for (r in 0 until (used + 3) / 4) {
            row(9) {
                gravity = Gravity.TOP
                for (col in 0..3) {
                    val cell = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        pad(1, 4)
                        minimumHeight = dp(66)
                    }
                    place(cell, 0, WRAP, 1f)
                    val tile = board.slots.getOrNull(placementPage * 16 + r * 4 + col) ?: continue
                    val title = tile.name ?: apps.getValue(tile.ids.single()).label
                    val placed = pinned?.contains(HomePins.id(source, tile)) == true
                    cell.icon(tile, 40)
                    cell.line(title, 12, TEXT, top = 5).apply { gravity = Gravity.CENTER; limit() }
                    if (placed) cell.line("Pinned", 11, BLUE, true, 2).gravity = Gravity.CENTER
                    cell.contentDescription = if (placed) "$title, pinned" else "Add shortcut for $title"
                    cell.tap {
                        when {
                            placed -> message("Android already lists this shortcut as pinned.")
                            pinned == null -> message("Shortcut pinning unavailable. Use the grid instead.")
                            else -> offerShortcut(source, tile, title)
                        }
                    }
                }
            }
        }
    }
    body.line("The grid follows your saved layout and Undo. Remove a grid or shortcut by long-pressing it on your home screen.", 14, MUTED, top = 12)
    if (pinned == null) body.line("Individual shortcuts are unavailable on this launcher.", 14, PEACH, top = 9)
    if (active) body.line("Your Hunters layout widget already follows this layout.", 15, BLUE, true, 12)
    else if (existing == null) body.line("Couldn’t check for a grid. Refresh before adding one.", 14, PEACH, top = 12)
    else {
        val caption = if (existing) "Use this layout on the grid" else "Add 4 × 4 grid"
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            pad(18, 10)
            action(caption, true, 0) { offerGrid(source, existing) }
        }
        shell.place(footer)
    }
    body.action("Back to organizer") { render(Screen.MAIN) }
}

private fun OrganizerActivity.offerShortcut(source: Surface, tile: Tile, label: String) {
    val detail = if (tile.name == null) "Opens the app directly."
        else "Opens this folder in Hunters. If the folder changes, the shortcut follows its name."
    confirm("Pin “$label”?", "$detail Android will ask you to place the icon. Undo can’t remove shortcuts. Long-press the icon and choose Remove.", "Continue") {
        try {
            if (layout.board(source).slots.none { it == tile } || !Inventory.keys(this).containsAll(tile.ids)) {
                message("Apps changed. Refresh before adding a shortcut.")
                scan()
                return@confirm
            }
            HomePins.request(this, source, tile, label)
            // Some launchers show the confirmation in a floating window without pausing us.
            shell.postDelayed({
                if (!isFinishing && !isDestroyed && page == Screen.PLACE && shell.indexOfChild(scroll) >= 0)
                    render(Screen.PLACE, true)
            }, 1200)
        } catch (e: IllegalStateException) {
            message(e.message ?: "Shortcut unavailable.")
        } catch (_: RuntimeException) { message("Couldn’t request this shortcut. Try the grid.") }
    }
}

private fun OrganizerActivity.offerGrid(source: Surface, existing: Boolean) {
    val title = if (existing) "Switch grid layout?" else "Add Hunters layout?"
    val details = if (existing) "Every Hunters layout grid will follow the selected layout. You can switch back here."
        else "Place the 4 × 4 widget in an empty area. One UI will ask you to confirm. Undo restores the contents. Long-press the widget to remove it."
    confirm(title, details, if (existing) "Switch" else "Continue") {
        try {
            if (HuntersWidget.ids(this, true).isNotEmpty() != existing ||
                Inventory.keys(this) != apps.keys) {
                message("Your apps or widgets changed. Review the layout again.")
                scan(Screen.PLACE)
                return@confirm
            }
            HuntersWidget.selectSource(this, source)
            if (existing) scan(Screen.PLACE) else {
                val manager = AppWidgetManager.getInstance(this)
                val requested = manager.isRequestPinAppWidgetSupported &&
                    manager.requestPinAppWidget(ComponentName(this, HomeGridWidget::class.java), null, null)
                if (!requested) gridInstructions()
            }
        } catch (_: RuntimeException) { gridInstructions() }
    }
}

private fun OrganizerActivity.gridInstructions() {
    android.app.AlertDialog.Builder(this).setTitle("Add the grid from Widgets")
        .setMessage("Long-press empty space on your home screen. Choose Widgets, find Hunters Everything App, then drag Hunters layout to an empty area.")
        .setPositiveButton("Got it", null).show()
}
