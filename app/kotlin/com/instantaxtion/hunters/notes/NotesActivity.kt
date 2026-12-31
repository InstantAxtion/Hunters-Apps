package com.instantaxtion.hunters.notes

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import com.instantaxtion.hunters.R
import com.instantaxtion.hunters.organizer.*
import java.text.DateFormat
import java.util.Date
import java.util.UUID

private const val GOLD = "#FFC492"
private const val WARNING = "Notes aren’t backed up. Don’t keep anything important here."

class NotesActivity : Activity() {
    private val store by lazy { NoteStore(applicationContext) }
    private val handler = Handler(Looper.getMainLooper())
    private val autosave = Runnable { save() }
    private lateinit var root: LinearLayout
    private lateinit var cards: LinearLayout
    private lateinit var subject: EditText
    private lateinit var content: EditText
    private lateinit var status: TextView
    private var editing: String? = null
    private var search = ""
    private var generation = 0
    private var dirty = false
    private var leaving = false
    private var hasCopy = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(BG))
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        if (Build.VERSION.SDK_INT >= 35) root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(root)
        val id = state?.getString("editing")
        if (id == null) listNotes() else load(id)
    }

    // Keep only the row ID in Android state. Note text stays in the editor and private database.
    override fun onSaveInstanceState(out: Bundle) {
        if (editing != null) out.putString("editing", editing)
        super.onSaveInstanceState(out)
    }

    override fun onPause() {
        if (dirty && !leaving) save()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        NoteStore.io.execute { store.close() }
        super.onDestroy()
    }

    @Deprecated("Android 8+ back navigation")
    override fun onBackPressed() {
        when {
            leaving -> return
            editing != null -> save(true)
            search.isNotEmpty() -> { search = ""; listNotes() }
            else -> finish()
        }
    }

    private fun <T> work(task: () -> T, error: () -> Unit, done: (T) -> Unit) {
        val ticket = ++generation
        NoteStore.io.execute {
            val result = runCatching(task)
            runOnUiThread {
                if (isDestroyed || isFinishing || ticket != generation) return@runOnUiThread
                result.fold(done) { error() }
            }
        }
    }

    private fun header(editor: Boolean) {
        root.removeAllViews()
        root.row {
            pad(10, 8)
            val back = label("‹", 34, GOLD).apply {
                gravity = Gravity.CENTER
                contentDescription = if (editor) "Back to notes" else "Back to built-in apps"
                tap { if (editor) save(true) else finish() }
            }
            place(back, dp(42), dp(48))
            place(label("Notes", 25, TEXT, true), 0, WRAP, 1f)
            if (editor) {
                val delete = label("Delete", 14, "#FFACAE", true).apply { pad(12, 14); tap { deleteNote() } }
                place(delete, WRAP)
            }
            val action = button(if (editor) "Done" else "+ New note", true) {
                if (editor) save(true) else edit(Note(UUID.randomUUID().toString()))
            }.apply {
                setTextColor(Color.parseColor("#30190F"))
                background = round(GOLD, 24, context)
                pad(17, 10)
            }
            place(action, WRAP)
        }
        val area = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val edge = maxOf(dp(18), (resources.displayMetrics.widthPixels - dp(680)) / 2)
            setPadding(edge, 0, edge, dp(12))
        }
        root.place(area, MATCH, 0, 1f)
        area.box(6, "#38272A", 13) {
            line(WARNING, 14, GOLD, true)
            if (!editor) line("Notes stay on this phone. Uninstalling Hunters or clearing its data erases them.", 13, "#E7CBC3", top = 6)
        }
    }

    private val area get() = root.getChildAt(1) as LinearLayout

    private fun field(hintText: String, size: Int, maximum: Int, multi: Boolean = false) = EditText(this).apply {
        hint = hintText
        contentDescription = hintText
        textSize = size.toFloat()
        isSaveEnabled = false
        setTextColor(Color.parseColor(TEXT))
        setHintTextColor(Color.parseColor("#AAA6BC"))
        setSingleLine(!multi)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
            (if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            (if (multi) EditorInfo.IME_ACTION_NONE else EditorInfo.IME_ACTION_NEXT)
        filters = arrayOf(InputFilter.LengthFilter(maximum))
        background = null
        pad(4, 10)
    }

    private fun EditText.watch(change: () -> Unit) = addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(text: Editable?) = change()
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
    })

    private fun listNotes() {
        handler.removeCallbacks(autosave)
        val previous = editing
        editing = null
        dirty = false
        leaving = false
        if (previous != null) {
            search = ""
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(root.windowToken, 0)
        }
        header(false)
        val filter = field("Search notes", 16, 200).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_ACTION_SEARCH
            background = round(PANEL, 15, context)
            pad(15, 13)
            setText(search)
            watch { search = text.toString(); results() }
        }
        area.place(filter, top = 16)
        cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; pad(0, 5) }
        val scroll = ScrollView(this).apply { addView(cards) }
        area.place(scroll, MATCH, 0, 1f, 8)
        results()
    }

    private fun results() {
        val q = search
        work({ store.previews(q) }, {
            cards.removeAllViews()
            cards.line("Couldn’t read notes from this phone.", 16, PEACH, top = 18)
            cards.action("Try again") { results() }
        }) { notes ->
            cards.removeAllViews()
            if (notes.isEmpty()) {
                val empty = q.isBlank()
                cards.line(if (empty) "No notes yet" else "No matching notes", 21, TEXT, true, 48)
                    .gravity = Gravity.CENTER
                cards.line(if (empty) "Tap + New note to jot something down." else "Try a different word.", 15, MUTED, top = 8)
                    .gravity = Gravity.CENTER
            } else {
                val dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                for (note in notes) cards.box(10) {
                    val lines = note.body.trim()
                    val title = note.title.trim().ifEmpty { lines.substringBefore('\n') }
                    val preview = if (note.title.isBlank()) lines.substringAfter('\n', "").trim() else lines
                    line(title.ifBlank { "Untitled" }, 18, TEXT, true).limit(1)
                    if (preview.isNotBlank()) line(preview, 15, MUTED, top = 6).limit(2)
                    line(dates.format(Date(note.modified)), 12, GOLD, top = 12)
                    tap { load(note.id) }
                }
            }
        }
    }

    private fun load(id: String) {
        work({ store.get(id) }, {
            listNotes()
            Toast.makeText(this, "Couldn’t open this note.", Toast.LENGTH_LONG).show()
        }) { if (it == null) listNotes() else edit(it) }
    }

    private fun edit(note: Note) {
        ++generation
        editing = note.id
        hasCopy = note.modified != 0L
        leaving = false
        dirty = false
        header(true)
        subject = field("Title", 24, NoteStore.MAX_TITLE).apply {
            setText(note.title)
            setSelection(text.length)
        }
        content = field("Write a note…", 18, NoteStore.MAX_BODY, true).apply {
            gravity = Gravity.TOP or Gravity.START
            setLineSpacing(0f, 1.23f)
            setText(note.body)
        }
        area.place(subject, top = 10)
        area.place(View(this).apply { setBackgroundColor(Color.parseColor("#363345")) }, MATCH, dp(1))
        area.place(content, MATCH, 0, 1f, 6)
        status = area.line(if (hasCopy) getString(R.string.note_saved) else "Saves on this phone as you type", 13, MUTED, top = 6)
        val onChange = {
            ++generation
            dirty = true
            status.setText(R.string.note_editing)
            handler.removeCallbacks(autosave)
            handler.postDelayed(autosave, 400)
            Unit
        }
        subject.watch(onChange)
        content.watch(onChange)
        if (!hasCopy) {
            subject.requestFocus()
            subject.post {
                if (editing == note.id && subject.hasFocus())
                    getSystemService(InputMethodManager::class.java).showSoftInput(subject, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    private fun lock(value: Boolean) {
        leaving = value
        subject.isEnabled = !value
        content.isEnabled = !value
    }

    private fun save(exit: Boolean = false) {
        val id = editing ?: return
        if (leaving) return
        handler.removeCallbacks(autosave)
        if (!dirty) {
            if (exit) listNotes()
            return
        }
        val note = Note(id, subject.text.toString(), content.text.toString())
        if (note.blank) {
            if (hasCopy) {
                status.setText(R.string.note_empty)
                if (exit) AlertDialog.Builder(this).setTitle("Leave this note empty?")
                    .setMessage("Leaving will keep the last saved text. Choose Delete in the editor to remove the note.")
                    .setNegativeButton("Keep editing", null).setPositiveButton("Leave") { _, _ -> listNotes() }.show()
            } else if (exit) listNotes() else status.setText(R.string.note_nothing)
            return
        }
        if (exit) lock(true)
        hasCopy = true
        status.setText(R.string.note_saving)
        work({ store.save(note) }, {
            lock(false)
            status.setText(R.string.note_error)
            status.setTextColor(Color.parseColor(PEACH))
        }) {
            dirty = false
            if (exit) listNotes() else {
                status.setTextColor(Color.parseColor(MUTED))
                status.setText(R.string.note_saved)
            }
        }
    }

    private fun deleteNote() {
        val id = editing ?: return
        if (leaving) return
        AlertDialog.Builder(this).setTitle("Delete this note?")
            .setMessage("This permanently removes the note. There’s no backup to restore.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                handler.removeCallbacks(autosave)
                lock(true)
                // A pending save, if any, completes before the deletion on this same queue.
                work({ store.delete(id) }, {
                    lock(false)
                    status.setText(R.string.note_delete_error)
                }) { listNotes() }
            }.show()
    }
}
