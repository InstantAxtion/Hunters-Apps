package com.instantaxtion.hunters

import android.content.Context
import android.content.Intent
import android.os.Looper
import java.io.File
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35])
class BrowserDownloadTest {
    @Test fun upgradeRemovesOnlyLegacyApksAndDownloadsRequireAUserChoice() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        prefs.edit().putString("release.hunters", "9.9.9").putString("release.timer", "9.9").commit()
        val oldFiles = listOf("player.apk", "hunters-new.apk", "bills.apk").map {
            File(context.filesDir, it).apply { writeText("cached") }
        }
        val keep = File(context.filesDir, "notes-test").apply { writeText("keep") }
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val library = Library.get(context)
        fun settle() {
            library.io.submit {}.get(10, TimeUnit.SECONDS)
            shadowOf(Looper.getMainLooper()).idle()
        }
        settle()
        assertTrue(oldFiles.none { it.exists() })
        assertEquals("keep", keep.readText())
        assertNull(shadowOf(context).nextStartedActivity)
        val apps = JSONObject(library.snapshot).getJSONObject("apps")
        assertFalse(apps.has("timer"))
        assertFalse(prefs.contains("release.timer"))
        library.download(App.TIMER, activity)
        library.download(App.VAULT, activity)
        settle()
        assertNull(shadowOf(context).nextStartedActivity)
        for ((app, path) in listOf(
            App.PLAYER to "Drift/raw/refs/heads/downloads/DriftPlayer.apk",
            App.BILLS to "WIMPD/raw/refs/heads/main/downloads/WIMPD.apk",
            App.HUNTERS to "Hunters-Apps/raw/refs/tags/v9.9.9/downloads/Hunters-Everything-App.apk"
        )) {
            library.download(app, activity)
            settle()
            val intent = shadowOf(context).nextStartedActivity
            assertNotNull(app.label, intent)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertTrue(intent.hasCategory(Intent.CATEGORY_BROWSABLE))
            assertEquals("https://github.com/InstantAxtion/$path", intent.dataString)
            assertNull(intent.type)
            assertNull(shadowOf(context).nextStartedActivity)
        }
        controller.pause().stop().destroy()
    }
}
