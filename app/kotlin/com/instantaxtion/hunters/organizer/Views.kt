package com.instantaxtion.hunters.organizer

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import kotlin.math.roundToInt

internal const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
internal const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
internal const val BG = "#101116"
internal const val PANEL = "#1B1B29"
internal const val MUTED = "#BABACF"
internal const val LILAC = "#C8B7FF"
internal const val BLUE = "#72DDFF"
internal const val TEXT = "#F6F5FF"
internal const val PEACH = "#FFB48B"
internal val Context.density get() = resources.displayMetrics.density
internal fun Context.dp(size: Int) = (size * density).roundToInt()
internal fun round(color: String, radius: Int, c: Context) = GradientDrawable().apply {
    setColor(Color.parseColor(color))
    cornerRadius = c.dp(radius).toFloat()
}

internal fun View.tap(block: () -> Unit) {
    foreground = RippleDrawable(ColorStateList.valueOf(0x25ffffff), null, round("#ffffff", 14, context))
    isFocusable = true
    setOnClickListener { block() }
}

internal fun Context.label(value: String, size: Int = 15, color: String = TEXT, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(Color.parseColor(color))
        typeface = Typeface.create("sans-serif" + if (bold) "-medium" else "", Typeface.NORMAL)
        includeFontPadding = false
        setLineSpacing(0f, 1.1f)
        if (bold) letterSpacing = -0.015f
    }

internal fun View.pad(x: Int, y: Int = x) = setPadding(context.dp(x), context.dp(y), context.dp(x), context.dp(y))

internal fun LinearLayout.place(view: View, width: Int = MATCH, height: Int = WRAP, weight: Float = 0f, top: Int = 0) {
    addView(view, LinearLayout.LayoutParams(width, height, weight).apply { topMargin = context.dp(top) })
}

internal fun LinearLayout.line(text: String, size: Int = 15, color: String = TEXT, bold: Boolean = false,
                               top: Int = 0): TextView =
    context.label(text, size, color, bold).also { place(it, top = top) }

internal fun LinearLayout.row(top: Int = 0, block: LinearLayout.() -> Unit): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        block()
    }.also { place(it, top = top) }

internal fun LinearLayout.box(top: Int = 12, fill: String = PANEL, space: Int = 16,
                              block: LinearLayout.() -> Unit): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = round(fill, 20, context)
        pad(space)
        block()
    }.also { place(it, top = top) }

internal fun Context.button(title: String, primary: Boolean = false, action: () -> Unit): Button =
    Button(this).apply {
        text = title
        isAllCaps = false
        textSize = 15f
        letterSpacing = 0f
        setTextColor(Color.parseColor(if (primary) "#151128" else "#E3DAFF"))
        stateListAnimator = null
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(48)
        pad(12, 10)
        background = round(if (primary) LILAC else "#302942", 16, context)
        tap(action)
    }

internal fun LinearLayout.action(title: String, primary: Boolean = false, top: Int = 10, run: () -> Unit) =
    context.button(title, primary, run).also { place(it, top = top) }

internal fun LinearLayout.option(title: String, subtitle: String = "", accent: String = TEXT,
                                 action: () -> Unit): LinearLayout =
    row {
        pad(4, 13)
        val words = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            line(title, 16, accent, true)
            if (subtitle.isNotBlank()) line(subtitle, 13, MUTED, top = 4)
        }
        place(words, 0, WRAP, 1f)
        place(context.label("›", 24, LILAC).apply { pad(7, 0) }, WRAP)
    }.apply { minimumHeight = context.dp(50); tap(action) }

internal fun LinearLayout.toggle(title: String, detail: String, checked: Boolean, changed: (Boolean) -> Unit) {
    row {
        pad(4, 12)
        val words = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            line(title, 16, TEXT, true)
            line(detail, 13, MUTED, top = 4)
        }
        place(words, 0, WRAP, 1f)
        val control = Switch(context).apply {
            isChecked = checked
            contentDescription = title
            setOnCheckedChangeListener { _, value -> changed(value) }
        }
        place(control, WRAP)
        tap { control.toggle() }
    }
}

internal fun LinearLayout.segment(choices: List<String>, selected: Int, change: (Int) -> Unit) {
    row(12) {
        background = round("#202130", 16, context)
        pad(4)
        choices.forEachIndexed { i, name ->
            val chosen = i == selected
            val control = context.label(name, 14, if (chosen) TEXT else MUTED, true).apply {
                gravity = Gravity.CENTER
                minimumHeight = context.dp(42)
                pad(4, 7)
                isSelected = chosen
                if (chosen) background = round("#493A72", 13, context)
                tap { change(i) }
            }
            place(control, 0, WRAP, 1f)
        }
    }
}

internal fun LinearLayout.icon(tile: Tile, size: Int) {
    val image = ImageView(context)
    place(image, context.dp(size), context.dp(size))
    val c = context.applicationContext
    Inventory.icons.execute {
        val bitmap = runCatching { Art.image(c, tile) }.getOrNull()
        image.post { image.setImageBitmap(bitmap) }
    }
}

internal fun TextView.limit(lines: Int = 2) {
    maxLines = lines
    ellipsize = TextUtils.TruncateAt.END
}
