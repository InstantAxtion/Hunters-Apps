package com.instantaxtion.hunters.organizer

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.ImageView
import java.io.File
import java.util.UUID

// Optional user-selected reference pictures. They never become restore targets.
internal object References {
    const val PICK = 520
    private fun folder(c: Context) = File(c.noBackupFilesDir, "screen-references")
    fun list(c: Context) = folder(c).listFiles().orEmpty()
        .filter { it.name.endsWith(".png") }.sortedByDescending { it.lastModified() }

    fun label(file: File) = file.nameWithoutExtension.substringAfter('_')

    fun save(c: Context, name: String, uri: Uri, progress: (Int) -> Unit) {
        require(uri.scheme == "content") { "Choose a picture from this device." }
        val safe = name.replace(Regex("[\\p{Cntrl}/\\\\]"), " ").trim().take(48)
        require(safe.isNotEmpty()) { "Enter a page name." }
        val resolver = c.contentResolver
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0) { "Picture unavailable." }
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 2400)
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        options.inJustDecodeBounds = false
        progress(20)
        val id = UUID.randomUUID()
        val dir = folder(c).apply { mkdirs() }
        val tmp = File(dir, "$id.tmp")
        val file = File(dir, "${id}_$safe.png")
        try {
            val image = requireNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) })
            progress(50)
            tmp.outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                it.fd.sync()
            }
            val saved = BitmapFactory.decodeFile(tmp.absolutePath)
            check(saved != null && saved.width == image.width && saved.height == image.height)
            progress(95)
            check(tmp.renameTo(file)) { "Couldn’t save the picture." }
        } finally { tmp.delete() }
    }
}

internal fun OrganizerActivity.pickReference() {
    val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
        .setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY, true)
    try { startActivityForResult(pick, References.PICK) }
    catch (_: RuntimeException) { message("This device has no compatible picture picker.") }
}

internal fun OrganizerActivity.viewReference(file: File) {
    val name = References.label(file)
    Inventory.io.execute {
        val image = BitmapFactory.decodeFile(file.absolutePath)
        runOnUiThread {
            if (isFinishing || isDestroyed || page != Screen.BACKUPS) return@runOnUiThread
            if (image == null) return@runOnUiThread message("Reference unavailable.")
            AlertDialog.Builder(this).setTitle(name)
                .setView(ImageView(this).apply { adjustViewBounds = true; setImageBitmap(image) })
                .setPositiveButton("Close", null)
                .setNeutralButton("Remove copy") { _, _ ->
                    confirm("Remove this reference?", "Only the private copy in Hunters will be removed. The source picture and layouts stay untouched.", "Remove") {
                        if (!file.delete()) message("Couldn’t remove the copy.")
                        render(Screen.BACKUPS)
                    }
                }.show()
        }
    }
}
