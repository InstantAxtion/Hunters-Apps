package com.instantaxtion.hunters.organizer

import com.instantaxtion.hunters.R
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.*
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

internal enum class Screen { MAIN, PREVIEW, RULES, BACKUPS, EDIT, FOLDER, FOLDERS, PLACE }
internal data class Device(val launcher: String, val size: String)
internal data class Scan(val apps: List<LaunchApp>, val state: LibraryState, val device: Device)
internal data class Result(val scan: Scan, val message: String = "")

class OrganizerActivity : Activity() {
    internal lateinit var shell: LinearLayout
    internal lateinit var body: LinearLayout
    internal lateinit var scroll: ScrollView
    internal var page = Screen.MAIN
    internal var surface = Surface.DRAWER
    internal var placementSource = Surface.HOME
    internal var placementPage = 0
    internal var showFolder: String? = null
    internal var editingFrom = Screen.PREVIEW
    internal var banner = ""
    internal var rules = Rules()
    internal lateinit var data: Scan
    internal lateinit var apps: Map<String, LaunchApp>
    internal val layout get() = data.state.current
    internal var preview: Layout? = null
    internal var query = ""
    internal var ready = false
    private val settings by lazy { getSharedPreferences("organizer", MODE_PRIVATE) }
    private var token: AtomicBoolean? = null
    private var reload = false
    private var requestingUsage = false

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(BG))
        }
        if (Build.VERSION.SDK_INT >= 35) shell.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(shell)
        rules = runCatching { Rules.decode(settings.getString("rules", "")!!) }.getOrDefault(Rules())
        if (rules.frequent && !Inventory.usageAllowed(this)) rules = rules.copy(frequent = false)
        showFolder = intent.getStringExtra("folder")
        if (showFolder != null) surface = if (intent.getBooleanExtra("drawer", false)) Surface.DRAWER else Surface.HOME
        scan(if (showFolder == null) Screen.MAIN else Screen.FOLDER)
    }

    override fun onPause() {
        super.onPause()
        token?.set(true)
        reload = true
    }

    override fun onResume() {
        super.onResume()
        if (!reload) return
        reload = false
        if (requestingUsage) {
            requestingUsage = false
            updateRules(rules.copy(frequent = Inventory.usageAllowed(this)))
        } else if (rules.frequent && !Inventory.usageAllowed(this)) updateRules(rules.copy(frequent = false))
        if (token == null) scan(when (page) {
            Screen.RULES, Screen.PLACE -> page
            else -> Screen.MAIN
        })
    }

    @Deprecated("Uses the platform back handler on Android 8+")
    override fun onBackPressed() {
        val job = token
        if (job != null) {
            job.set(true)
            if (!ready) finish()
            return
        }
        when (page) {
            Screen.MAIN -> finish()
            Screen.EDIT -> { query = ""; render(editingFrom) }
            Screen.FOLDERS -> render(Screen.RULES)
            Screen.FOLDER -> if (intent.hasExtra("folder")) finish() else render(Screen.MAIN)
            else -> render(Screen.MAIN)
        }
    }

    internal fun updateRules(value: Rules) {
        rules = value
        settings.edit().putString("rules", value.encode()).apply()
        preview = null
    }

    private fun device(): Device {
        val d = resources.displayMetrics
        return Device(Inventory.launcher(this), "${d.widthPixels} × ${d.heightPixels}")
    }

    internal fun scan(next: Screen = Screen.MAIN) {
        val usage = rules.frequent
        work("Reading launchable apps", next) { progress ->
            val found = Inventory.scan(this, usage) { progress(it * 85 / 100) }
            progress(90)
            val state = Inventory.history(this).state(found)
            val info = device()
            progress(98)
            // Also repair a stale widget if Android killed Hunters after the SQLite commit.
            val refreshed = runCatching { HuntersWidget.refresh(this, state.current, found) }
            Result(Scan(found, state, info), if (refreshed.isSuccess) ""
                else "Couldn’t refresh the home widget. Try Refresh apps.")
        }
    }

    // Each job is serialized with widget reads. Nothing touches One UI or a system database.
    private fun work(title: String, next: Screen, job: ((Int) -> Unit) -> Result) {
        if (token != null) return
        val stopped = AtomicBoolean()
        token = stopped
        shell.removeAllViews()
        val loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            pad(28)
        }
        shell.place(loading, MATCH, MATCH)
        loading.line(title, 23, TEXT, true)
        val meter = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        loading.place(meter, top = 18)
        val note = loading.line("Starting…", 14, MUTED, top = 6)
        val cancel = loading.action("Cancel", top = 18) { stopped.set(true) }
        Inventory.io.execute {
            var last = -1
            val report: (Int) -> Unit = { percent ->
                if (stopped.get()) throw CancellationException()
                if (last != percent) {
                    last = percent
                    runOnUiThread {
                        if (token === stopped) {
                            meter.progress = percent
                            note.text = getString(R.string.progress_percent, percent)
                            cancel.isEnabled = percent < 95
                        }
                    }
                }
            }
            val result = runCatching { job(report) }
            runOnUiThread {
                if (!isFinishing && !isDestroyed && token === stopped) {
                    token = null
                    result.onSuccess {
                        data = it.scan
                        apps = data.apps.associateBy { app -> app.id }
                        ready = true
                        preview = null
                        banner = it.message
                        render(next)
                    }.onFailure {
                        banner = when (it) {
                            is CancellationException -> "Canceled before commit."
                            is IllegalStateException, is IllegalArgumentException -> it.message ?: "Check the saved layouts."
                            else -> "Couldn’t verify the organizer. Check storage and refresh."
                        }
                        if (ready) render(Screen.MAIN) else {
                            loading.removeAllViews()
                            loading.line(banner, 18, PEACH, true)
                            loading.action("Try again", true) { scan() }
                            loading.action("Back to Hunters") { finish() }
                        }
                    }
                }
            }
        }
    }

    @Deprecated("Uses the system document picker on Android 8+")
    override fun onActivityResult(request: Int, result: Int, intent: Intent?) {
        super.onActivityResult(request, result, intent)
        if (request != References.PICK || !ready) return
        reload = false
        val uri = intent?.data ?: return
        if (result != RESULT_OK) return
        ask("Name this screen", "") { name ->
            work("Saving private reference", Screen.BACKUPS) { progress ->
                References.save(this, name, uri, progress)
                Result(data, "Reference saved. It’s a picture for manual comparison.")
            }
        }
    }

    internal fun saveBackup() = ask("Name this layout", "") { label ->
        val base = data
        work("Verifying backup", Screen.BACKUPS) { progress ->
            val db = Inventory.history(this)
            progress(25)
            check(Inventory.keys(this) == base.apps.map { it.id }.toSet()) { "Apps changed. Refresh first." }
            progress(95)
            db.save(label, base.apps, base.state.current)
            Result(base.copy(state = db.state(base.apps)), "Saved and verified “$label”.")
        }
    }

    internal fun confirmRestore(backup: Backup) {
        val title = when (backup.key) {
            "undo" -> "Undo last organization"
            "original" -> "Restore original layout"
            else -> "Restore “${backup.label}”"
        }
        confirm(title, "Restore the saved Hunters drawer and widget? Apps added later stay at the end. Your One UI screens, dock and widgets stay as they are.", if (backup.key == "undo") "Undo" else "Restore") {
            change(backup)
        }
    }

    internal fun startPlacement() {
        placementSource = if (rules.surface == Surface.DRAWER) Surface.DRAWER else Surface.HOME
        placementPage = 0
        render(Screen.PLACE)
    }

    internal fun change(backup: Backup? = null, place: Boolean = false) {
        if (place) {
            placementSource = if (rules.surface == Surface.DRAWER) Surface.DRAWER else Surface.HOME
            placementPage = 0
        }
        val base = data
        val proposed = preview
        val success = when (backup?.key) {
            null -> "Hunters layout verified. Undo is ready."
            "undo" -> "Undo verified. Previous Hunters layout restored."
            else -> "Verified the restored Hunters layout."
        }
        work(if (backup == null) "Organizing apps" else "Restoring layout", if (place) Screen.PLACE else Screen.MAIN) { report ->
            val db = Inventory.history(this)
            fun verify() {
                check(device() == base.device && Inventory.keys(this) == base.apps.map { it.id }.toSet()) {
                    "Apps, launcher or display changed. Preview again."
                }
            }
            verify()
            val target = if (backup == null) checkNotNull(proposed) else db.restoreTarget(backup, base.apps)
            db.apply(base.apps, base.state.current, target, backup) { percent ->
                if (percent == 95) verify()
                report(percent)
            }
            val readBack = db.state(base.apps)
            check(readBack.current == target) { "Couldn’t confirm the saved layout. Review backups." }
            val widget = runCatching { HuntersWidget.refresh(this, target, base.apps) }
            Result(base.copy(state = readBack), if (widget.isSuccess) success
                else "Hunters layout saved. Widget refresh failed. Reopen the widget or undo.")
        }
    }

    internal fun open(id: String) {
        if (id !in apps) return
        runCatching { startActivity(Inventory.intent(id)) }
            .onFailure { message("This app is no longer available. Refresh the list.") }
    }

    internal fun pin() {
        confirm("Add Hunters folders", "Android will ask where to place a 4 × 2 widget. Choose an empty area. Undo changes its contents only. Remove the widget through One UI.", "Continue") {
            val manager = AppWidgetManager.getInstance(this)
            val requested = runCatching {
                manager.isRequestPinAppWidgetSupported &&
                    manager.requestPinAppWidget(ComponentName(this, HuntersWidget::class.java), null, null)
            }.getOrDefault(false)
            if (!requested) message("Long-press an empty home area, open Widgets and select Hunters folders.")
        }
    }

    internal fun usage() {
        if (Inventory.usageAllowed(this)) {
            updateRules(rules.copy(frequent = true))
            scan(Screen.RULES)
        } else confirm("Sort by frequency", "Optional Usage access counts app foreground visits over the last 7 days, on this phone only. In Android settings select Hunters Everything App and enable Usage access. You can turn it off any time.", "Open settings") {
            requestingUsage = true
            try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            catch (_: RuntimeException) { requestingUsage = false; message("Usage access settings unavailable.") }
        }
    }

    internal fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    internal fun confirm(title: String, text: String, yes: String, run: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(text)
            .setNegativeButton("Cancel", null).setPositiveButton(yes) { _, _ -> run() }.show()
    }
    internal fun ask(title: String, initial: String, set: (String) -> Unit) {
        val input = EditText(this).apply {
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(48))
            setText(initial)
            selectAll()
        }
        val panel = FrameLayout(this).apply { pad(22, 4); addView(input) }
        AlertDialog.Builder(this).setTitle(title).setView(panel)
            .setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) set(value) else message("Enter a name first.")
            }.show()
    }
}
