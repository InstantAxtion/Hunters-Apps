package com.instantaxtion.hunters.organizer

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.DateFormat
import java.util.Date
import kotlin.math.max

private fun stamp(time: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))

@Suppress("DEPRECATION")
internal fun OrganizerActivity.render(screen: Screen, keepScroll: Boolean = false) {
    val offset = if (keepScroll) scroll.scrollY else 0
    page = screen
    shell.removeAllViews()
    val title = when (screen) {
        Screen.PLACE -> "Home screen"
        Screen.MAIN -> "App organizer"
        Screen.PREVIEW -> "Preview"
        Screen.BACKUPS -> "Backups"
        Screen.RULES -> "Customize"
        Screen.EDIT -> "Edit apps"
        Screen.FOLDERS -> "Folders"
        Screen.FOLDER -> showFolder ?: "Folder"
    }
    shell.row {
        pad(12, 8)
        val back = label("‹", 34, LILAC).apply {
            contentDescription = "Back"
            gravity = Gravity.CENTER
            tap { onBackPressed() }
        }
        place(back, dp(42), dp(48))
        place(label(title, 22, TEXT, true).apply { limit() }, 0, WRAP, 1f)
        if (screen == Screen.MAIN || screen == Screen.PREVIEW) {
            val prefs = label("Customize", 14, LILAC, true).apply {
                pad(10, 14)
                tap { render(Screen.RULES) }
            }
            place(prefs, WRAP)
        }
    }
    scroll = ScrollView(this).apply { isFillViewport = true }
    body = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val edge = max(dp(18), (resources.displayMetrics.widthPixels - dp(680)) / 2)
        setPadding(edge, 0, edge, dp(36))
    }
    scroll.addView(body, FrameLayout.LayoutParams(MATCH, WRAP))
    shell.place(scroll, MATCH, 0, 1f)
    if (banner.isNotEmpty()) {
        body.line(banner, 15, BLUE, true).apply {
            pad(14, 12)
            background = round("#142A3C", 14, context)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        banner = ""
    }
    when (screen) {
        Screen.PLACE -> placement()
        Screen.MAIN -> dashboard()
        Screen.PREVIEW -> proposal()
        Screen.BACKUPS -> backups()
        Screen.RULES -> preferences()
        Screen.EDIT -> editApps()
        Screen.FOLDERS -> folderSettings()
        Screen.FOLDER -> folder()
    }
    if (offset != 0) scroll.post { scroll.scrollTo(0, offset) }
}

private fun OrganizerActivity.dashboard() {
    val state = data.state
    val visible = layout.board(surface)
    val folders = visible.slots.count { it?.name != null }
    val pending = visible.ids.count { it !in visible.processed }
    val hero = body.box(6, space = 18) {
        row {
            val words = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                line("ON THIS PHONE", 11, "#D6C8FF", true).letterSpacing = 0.12f
                line("${apps.size} apps", 32, TEXT, true, 4)
                val subtitle = if (visible.processed.isEmpty()) "Ready to group" else
                    "$folders folders" + if (pending > 0) "  ·  $pending ungrouped" else ""
                line(subtitle, 14, "#DBD8F3", top = 2)
            }
            place(words, 0, WRAP, 1f)
            if (apps.isNotEmpty()) icon(Tile("Hunters", apps.keys.take(4)), 76)
        }
        action(if (rules.newOnly) "Organize new apps" else "Organize all apps", true, 16) {
            scan(Screen.PREVIEW)
        }
        action("Preview organization", false, 8) { render(Screen.PREVIEW) }
    }
    hero.background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.parseColor("#493476"), Color.parseColor("#26213E"), Color.parseColor("#152D47"))).apply {
        cornerRadius = dp(24).toFloat()
    }
    body.action("Add to home screen", top = 14) { startPlacement() }
    body.line("Place a grid or pin shortcuts. Existing One UI icons, folders and widgets stay in place.", 14, MUTED, top = 10)
    val latest = state.records.firstOrNull()
    if (latest?.result?.startsWith("Interrupted") == true) {
        body.line("A change was interrupted before commit. Review the last saved layout in Backups.", 14, PEACH, true, 10)
    }
    if (state.previous != null) body.action("Undo last organization", top = 12) { confirmRestore(state.previous) }
    body.row(6) {
        place(label("Manage backups", 15, LILAC, true).apply {
            pad(0, 14)
            tap { render(Screen.BACKUPS) }
        }, 0, WRAP, 1f)
        place(label("Refresh apps", 14, BLUE, true).apply { pad(0, 14); tap { scan() } }, WRAP)
    }
    body.segment(listOf("Hunters drawer", "Home widget"), if (surface == Surface.HOME) 1 else 0) {
        surface = if (it == 0) Surface.DRAWER else Surface.HOME
        render(Screen.MAIN, true)
    }
    if (surface == Surface.HOME) {
        body.action("Add home widget") { pin() }
        body.line("Four slots per page. Use the arrows on the widget to change pages.", 13, MUTED, top = 9)
    }
    tiles(visible.slots, surface == Surface.HOME)
}

private fun OrganizerActivity.tiles(tiles: List<Tile?>, paged: Boolean) {
    val columns = if (paged) 4 else (resources.displayMetrics.widthPixels / dp(88)).coerceIn(3, 6)
    tiles.chunked(columns).filter { row -> row.any { it != null } }.forEachIndexed { n, line ->
        if (paged) body.line("PAGE ${n + 1}", 11, LILAC, true, 18).letterSpacing = .1f
        body.row(8) {
            gravity = Gravity.TOP
            repeat(columns) { index ->
                val item = line.getOrNull(index)
                val cell = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; pad(2, 9) }
                place(cell, 0, WRAP, 1f)
                if (item != null) {
                    val text = item.name ?: apps.getValue(item.ids.single()).label
                    cell.icon(item, 50)
                    cell.line(text, 13, TEXT, top = 7).apply { gravity = Gravity.CENTER; limit() }
                    cell.contentDescription = if (item.name == null) text else "$text folder, ${item.ids.size} apps"
                    cell.tap {
                        if (item.name == null) open(item.ids.first())
                        else { showFolder = item.name; render(Screen.FOLDER) }
                    }
                }
            }
        }
    }
}

private fun OrganizerActivity.folder() {
    val tile = layout.board(surface).slots.filterNotNull().find { it.name == showFolder }
    if (tile == null) {
        body.line("This folder changed. Open the organizer to see the current layout.", 16, MUTED, top = 14)
        body.action("Open organizer") { render(Screen.MAIN) }
        return
    }
    body.line("${tile.ids.size} apps", 14, MUTED, top = 8)
    tiles(tile.ids.map { Tile(null, listOf(it)) }, false)
}

private fun placeText(place: Place): String {
    val position = "#${place.slot + 1}"
    return if (place.folder == null) position else "$position ${place.folder} (${place.order + 1})"
}

private fun OrganizerActivity.proposal() {
    val proposed = Planner.arrange(layout, data.apps, rules)
    preview = proposed
    val targets = listOf(Surface.DRAWER, Surface.HOME).filter { rules.surface == Surface.BOTH || rules.surface == it }
    val changes = targets.associateWith { target ->
        val old = layout.board(target).positions()
        proposed.board(target).positions().filter { (id, place) -> old[id] != place }
            .map { (id, place) -> apps.getValue(id).label + "    " + placeText(old.getValue(id)) +
                " → " + placeText(place) }
    }
    val total = targets.flatMap { target ->
        val old = layout.board(target).positions()
        proposed.board(target).positions().filter { (id, place) -> old[id] != place }.keys
    }.distinct().size
    val changed = targets.any { proposed.board(it).slots != layout.board(it).slots }
    body.box(6, "#23223A") {
        line(if (total == 1) "1 app will move" else if (changed) "$total apps will move" else "No moves needed", 23, TEXT, true)
        line(targets.joinToString("  ·  ") { it.title } + if (rules.newOnly) "  ·  New apps" else "", 14, LILAC, top = 5)
        line("Pages stay inside one Hunters widget. One UI icons, folders, dock and widgets stay in place.", 14, MUTED, top = 10)
        val hunters = data.apps.filter { it.isHunters }
        if (hunters.size > 1) {
            toggle("Group Hunters apps", "Use one folder instead of grouping by purpose. Locked and preserved folders stay put.", rules.groupHunters) {
                updateRules(rules.copy(groupHunters = it))
                render(Screen.PREVIEW, true)
            }
        }
        action("Edit categories & exclusions") { editingFrom = Screen.PREVIEW; render(Screen.EDIT) }
    }
    for (target in targets) {
        val board = proposed.board(target)
        body.line(target.title, 21, TEXT, true, 22)
        val pages = board.pages(16).size
        val count = board.slots.count { it?.name != null }
        val singles = board.slots.count { it != null && it.name == null }
        val grid = if (pages == 1) "1 grid page" else "$pages grid pages"
        body.line("$grid  ·  $count folders  ·  $singles individual apps", 14, BLUE, top = 4)
        val list = changes.getValue(target)
        if (list.isNotEmpty()) {
            body.action("View ${list.size} moves", top = 9) {
                AlertDialog.Builder(this).setTitle(target.title + " moves")
                    .setItems(list.toTypedArray(), null).setPositiveButton("Close", null).show()
            }
        }
        val loose = mutableListOf<String>()
        board.slots.forEachIndexed { index, t ->
            if (t == null) return@forEachIndexed
            if (t.name == null) loose.add("#${index + 1}  " + apps.getValue(t.ids.single()).label)
            else body.box(10, space = 13) {
                row {
                    icon(t, 42)
                    val name = label(t.name, 16, TEXT, true).apply { pad(10, 3) }
                    place(name, 0, WRAP, 1f)
                    place(label(if (rules.locked(t)) "Locked" else "#${index + 1}  ·  ${t.ids.size}", 13, LILAC, true), WRAP)
                }
                line(t.ids.joinToString("  ·  ") { apps.getValue(it).label }, 14, MUTED, top = 9)
                tap {
                    val choices = t.ids.map { apps.getValue(it).label }
                    AlertDialog.Builder(this@proposal).setTitle(t.name).setItems(choices.toTypedArray()) { _, i ->
                        assign(apps.getValue(t.ids[i]))
                    }.show()
                }
            }
        }
        if (loose.isNotEmpty()) body.box {
            line("Individual apps", 16, TEXT, true)
            line(loose.joinToString("  ·  "), 14, MUTED, top = 8)
        }
    }
    val footer = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        pad(18, 10)
        if (changed) {
            action("Apply organization", true, 0) {
                confirm("Apply this layout?", "Hunters will verify a recovery copy first. The selected layouts and any linked Hunters widgets will update. You can undo this from the organizer.", "Apply") { change() }
            }
            action("Apply & add to home screen", top = 6) {
                confirm("Apply and choose placement?", "Hunters will save and verify your layout first. Then choose a grid or individual shortcuts. Android asks before adding them. Undo restores the layout. Remove added icons or widgets on the home screen.", "Apply") { change(place = true) }
            }
        } else action("Add to home screen", true, 0) { startPlacement() }
    }
    shell.place(footer)
}

private fun OrganizerActivity.backups() {
    val state = data.state
    body.line("Hunters layouts", 24, TEXT, true, 10)
    body.line("Private to this phone. Includes both Hunters layouts, app order, folder names and contents. No One UI screen, widget placement or app data is backed up.", 14, MUTED, top = 9)
    body.action("Save named layout", true, 14) { saveBackup() }
    body.box {
        val undo = state.previous
        if (undo != null) option("Undo last organization", stamp(undo.time), LILAC) { confirmRestore(undo) }
        else line("Undo becomes available after a layout change.", 14, MUTED)
        val first = state.original
        if (first != null) option("Restore original layout", stamp(first.time), BLUE) { confirmRestore(first) }
        else line("The first layout is saved before your first change.", 14, MUTED, top = 10)
    }
    body.line("Saved layouts", 19, TEXT, true, 20)
    if (state.backups.isEmpty()) body.line("No named layouts yet.", 14, MUTED, top = 8)
    else body.box { state.backups.forEach { item -> option(item.label, stamp(item.time)) { confirmRestore(item) } } }
    body.line("One UI references", 19, TEXT, true, 20)
    body.line("For manual comparison only. Choose a screenshot of a page, folder, dock or widget. The picture stays on this device and cannot be applied as a layout.", 14, MUTED, top = 6)
    body.action("Add a screenshot") { pickReference() }
    val references = References.list(this)
    if (references.isNotEmpty()) body.box {
        references.forEach { file -> option(References.label(file), stamp(file.lastModified())) { viewReference(file) } }
    }
    body.line("Layout history", 19, TEXT, true, 20)
    body.line("Verified means Hunters read back the saved positions and order. Android controls the widget display.", 13, MUTED, top = 6)
    for (entry in state.records) body.box(8, space = 12) {
        line(entry.action + "  ·  " + entry.result, 14, if (entry.result == "Verified") BLUE else PEACH, true)
        line(stamp(entry.time), 13, MUTED, top = 4)
    }
}

private fun OrganizerActivity.preferences() {
    body.line("Where to organize", 18, TEXT, true, 6)
    body.segment(Surface.entries.map { it.title }, rules.surface.ordinal) {
        updateRules(rules.copy(surface = Surface.entries[it]))
        render(Screen.RULES, true)
    }
    body.line("Home means the Hunters widget. Drawer means the app list inside Hunters.", 14, MUTED, top = 9)
    body.line("Sort apps", 18, TEXT, true, 20)
    body.segment(listOf("Alphabetical", "Most used"), if (rules.frequent) 1 else 0) {
        if (it == 1) usage()
        else { updateRules(rules.copy(frequent = false)); render(Screen.RULES, true) }
    }
    body.line("Most used counts foreground visits over 7 days. Usage access is optional.", 13, MUTED, top = 8)
    body.box {
        toggle("Preserve folders", "Keep existing Hunters folders and their order. New matches can join unlocked folders.", rules.preserve) {
            updateRules(rules.copy(preserve = it))
        }
        toggle("New apps only", "Group apps added since the last organization. Preview before applying.", rules.newOnly) {
            updateRules(rules.copy(newOnly = it))
        }
        option("Edit apps", "Set categories, exclude apps or lock their positions.") {
            editingFrom = Screen.RULES
            render(Screen.EDIT)
        }
        option("Folders", "Rename categories and lock existing folders.") { render(Screen.FOLDERS) }
    }
    body.action("Preview organization", true, 16) { scan(Screen.PREVIEW) }
    body.box {
        line(data.device.launcher, 16, TEXT, true)
        line(data.device.size + " px  ·  Android " + android.os.Build.VERSION.RELEASE, 14, LILAC, top = 5)
        line("This launcher has no verified layout restore interface for Hunters. System pages, dock, widgets and folders always stay protected. No accessibility service is needed.", 14, MUTED, top = 9)
        option("Add home widget", "Android asks you to confirm placement.", BLUE) { pin() }
    }
}

private fun OrganizerActivity.folderSettings() {
    body.line("Lock existing folders", 19, TEXT, true, 10)
    val existing = (layout.home.slots + layout.drawer.slots).mapNotNull { it?.name }.distinct().sorted()
    if (existing.isEmpty()) body.line("No Hunters folders yet.", 14, MUTED, top = 8)
    else body.box {
        existing.forEach { name ->
            toggle(name, "Keep position and contents", name in rules.lockedFolders) { locked ->
                updateRules(rules.copy(lockedFolders = if (locked) rules.lockedFolders + name else rules.lockedFolders - name))
            }
        }
    }
    body.line("Category names", 19, TEXT, true, 20)
    body.line("Tap a name to change it for the next preview. Turn off Preserve folders to regroup existing folders.", 14, MUTED, top = 7)
    body.box {
        for (key in Groups.choices) {
            val title = rules.names[key] ?: key
            option(title, if (title == key) "" else key) {
                ask("Rename category", title) { value ->
                    updateRules(rules.copy(names = rules.names + (key to value),
                        assigned = rules.assigned.mapValues { if (it.value == title) value else it.value }))
                    render(Screen.FOLDERS, true)
                }
            }
        }
        for (custom in rules.assigned.values.filter { it.isNotBlank() }.distinct() -
            Groups.choices.map { rules.names[it] ?: it }.toSet()) {
            option(custom, "Custom") {
                ask("Rename folder", custom) { name ->
                    updateRules(rules.copy(assigned = rules.assigned.mapValues {
                        if (it.value == custom) name else it.value
                    }))
                    render(Screen.FOLDERS, true)
                }
            }
        }
    }
}

private fun OrganizerActivity.editApps() {
    body.line("Tap an app to change its category or keep it in place. Excluding a member protects its whole folder.", 14, MUTED, top = 6)
    if (rules.preserve && (layout.home.slots + layout.drawer.slots).any { it?.name != null }) {
        body.toggle("Preserve existing folders", "Turn off to reassign apps already in a folder.", true) {
            updateRules(rules.copy(preserve = it))
        }
    }
    val search = EditText(this).apply {
        setSingleLine()
        hint = "Find an app"
        setText(query)
        setSelection(query.length)
        textSize = 16f
        pad(14, 12)
        background = round("#202132", 16, context)
    }
    body.place(search, top = 12)
    val list = body.box(12, space = 9) {}
    fun populate() {
        list.removeAllViews()
        for (app in data.apps.filter { it.label.contains(query, true) || it.id.contains(query, true) }) {
            list.row {
                pad(7, 10)
                icon(Tile(null, listOf(app.id)), 40)
                val words = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    pad(12, 0)
                    line(app.label, 15, TEXT, true)
                    val locked = app.id in rules.lockedApps
                    val category = rules.category(app).ifEmpty { "Individual app" }
                    line(if (locked) "Excluded · locked" else if (app.isHunters) "Hunters · $category" else category,
                        13, if (locked) PEACH else LILAC, top = 3)
                }
                place(words, 0, WRAP, 1f)
                place(label("›", 20, MUTED), WRAP)
                tap { assign(app) }
            }
        }
        if (list.childCount == 0) list.line("No matching apps", 14, MUTED)
    }
    search.addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(e: Editable?) { query = e.toString(); populate() }
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
    })
    populate()
    shell.place(button("Preview organization", true) { query = ""; render(Screen.PREVIEW) })
}

private fun OrganizerActivity.assign(app: LaunchApp) {
    val id = app.id
    val locked = id in rules.lockedApps
    val targets = (Groups.choices.map { rules.names[it] ?: it } +
        rules.assigned.values.filter { it.isNotEmpty() } +
        (layout.home.slots + layout.drawer.slots).mapNotNull { it?.name }).distinct()
    val options = listOf(if (locked) "Unlock and include" else "Exclude and lock in place",
        "Automatic · " + rules.automatic(app).ifBlank { "Individual app" }, "Keep as individual app", "New folder…") + targets
    fun apply(value: String?) {
        updateRules(rules.copy(lockedApps = rules.lockedApps - id,
            assigned = if (value == null) rules.assigned - id else rules.assigned + (id to value)))
        render(page, true)
    }
    AlertDialog.Builder(this).setTitle(app.label).setItems(options.toTypedArray()) { _, i ->
        when (i) {
            0 -> {
                updateRules(rules.copy(lockedApps = if (locked) rules.lockedApps - id else rules.lockedApps + id))
                render(page, true)
            }
            1 -> apply(null)
            2 -> apply("")
            3 -> ask("New folder for at least two apps", "") { apply(it) }
            else -> apply(targets[i - 4])
        }
    }.show()
}
