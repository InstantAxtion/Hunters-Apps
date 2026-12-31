package com.instantaxtion.hunters.organizer

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.Process
import com.instantaxtion.hunters.App
import com.instantaxtion.hunters.BuiltIn
import com.instantaxtion.hunters.R
import java.util.Locale
import java.util.concurrent.Executors

object Groups {
    private val hints = linkedMapOf(
        "AI Tools" to "chatgpt|chat gpt|openai|open ai|anthropic|claude|gemini|bard|perplexity|copilot|deepseek|grok|mistral|chatbot|luma ai|character ai|poe ai",
        "Food & Delivery" to "doordash|ubereats|uber eats|grubhub|deliveroo|postmates|food|delivery|domino|mcdonald|starbucks|pizza|swiggy|zomato|just eat|instacart|dunkin|burger king|wendy",
        "Finance & Banking" to "wimpd|bank|wallet|paypal|cash app|venmo|credit|finance|capital one|chase|monzo|revolut|fidelity|robinhood|coinbase|money|budget|zelle|chime|amex|mint|wise|sofi|tax|paytm|google pay|gpay",
        "Travel & Navigation" to "maps|navigation|waze|lyft|uber|transit|trip|hotel|airbnb|airlines|flight|booking|travel|expedia|moovit|train|citymapper",
        "Photography" to "camera|photos|gallery|snapseed|lightroom|picsart|photoshop|canva|capcut|photo|videocut|lens",
        "Health & Fitness" to "health|fitness|fitbit|strava|workout|garmin|peloton|medical|mychart|nike run|google fit|sleep|calm|nutrition|headspace",
        "Entertainment" to "drift player|app drift|stremio|youtube|netflix|disney|hulu|spotify|music|podcast|video|primevideo|twitch|paramount|peacock|audible|plex|vlc|soundcloud|roku|max hbo|kindle|pandora|crunchyroll|player|movie|news|stream",
        "Gaming" to "game|gaming|playstation|xbox|roblox|minecraft|supercell|steam|fortnite|puzzle|chess|candy crush|pubg|nintendo",
        "Social & Communication" to "whatsapp|facebook|instagram|snapchat|signal|messenger|telegram|discord|reddit|tiktok|pinterest|linkedin|twitter|threads|bluesky|phone|dialer|contact|message|messaging|sms|gmail|mail|meet|zoom|slack|wechat|teams|viber|lineage chat|facetime|outlook",
        "Shopping" to "shop|store|amazon|ebay|etsy|walmart|target|aliexpress|shein|temu|costco|bestbuy|kroger|shopping|craigslist|offerup|depop",
        "Productivity" to "calendar|office|docs|sheet|slide|notion|notes|drive|dropbox|todo|task|word|excel|pdf|keep|onenote|trello|education|classroom|duolingo|onenote|adobe|reminder|planner|work|evernote",
        "Utilities" to "calculator|clock|alarm|torch|weather|file|chrome|firefox|browser|safari|internet|opera|edge|brave|authenticator|password|scanner|vpn|translator|translate|speedtest|recorder|tools|hunters|automation|smartthings|home|security",
        "Samsung & System Apps" to "samsung|settings|systemui|galaxy|bixby|android settings"
    ).mapValues { (_, words) -> Regex("(?:^| )(?:" + words + ")(?:s|ing)?(?: |$)") }
    const val HUNTERS = "Hunters apps"
    val choices get() = hints.keys.toList() + HUNTERS

    @Suppress("DEPRECATION")
    fun guess(pkg: String, label: String, info: ApplicationInfo): String {
        // Match both Drift editions and the Hunters catalog even with localized launcher names.
        when (App.forPackage(pkg)) {
            App.PLAYER, App.TIMER -> return "Entertainment"
            App.BILLS -> return "Finance & Banking"
            App.HUNTERS, App.VAULT -> return "Utilities"
            null -> Unit
        }
        if (info.category == ApplicationInfo.CATEGORY_GAME || info.flags and ApplicationInfo.FLAG_IS_GAME != 0) return "Gaming"
        val tokens = (label + " " + pkg).replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ")
        hints.entries.firstOrNull { it.value.containsMatchIn(tokens) }?.let { return it.key }
        return when (info.category) {
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_NEWS -> "Entertainment"
            ApplicationInfo.CATEGORY_IMAGE -> "Photography"
            ApplicationInfo.CATEGORY_SOCIAL -> "Social & Communication"
            ApplicationInfo.CATEGORY_MAPS -> "Travel & Navigation"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
            else -> if (info.flags and ApplicationInfo.FLAG_SYSTEM != 0) "Samsung & System Apps" else ""
        }
    }
}

object Inventory {
    val io = Executors.newSingleThreadExecutor()
    val icons = Executors.newFixedThreadPool(2)
    @Volatile private var database: History? = null
    @Synchronized fun history(context: Context) = database ?: History(context).also { database = it }

    @Suppress("DEPRECATION")
    fun usageAllowed(c: Context) = c.getSystemService(AppOpsManager::class.java)
        .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED

    @Suppress("DEPRECATION")
    private fun counts(c: Context): Map<String, Int> {
        check(usageAllowed(c)) { "Enable Usage access or choose alphabetical sorting." }
        val now = System.currentTimeMillis()
        val events = c.getSystemService(UsageStatsManager::class.java)
            .queryEvents(now - 7L * 86400000L, now) ?: return emptyMap()
        val e = UsageEvents.Event()
        val result = mutableMapOf<String, Int>()
        var last: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && e.packageName != last) {
                last = e.packageName
                result[e.packageName] = (result[e.packageName] ?: 0) + 1
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun visible(c: Context): Map<String, ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return c.packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.exported && it.activityInfo.enabled && it.activityInfo.applicationInfo.enabled }
            .associateBy { ComponentName(it.activityInfo.packageName, it.activityInfo.name).flattenToString() }
            .also { check(it.isNotEmpty()) { "Android returned no launchable apps. No layout was changed." } }
    }

    // Internal tools have private activities and no launcher entries of their own.
    private fun tools(c: Context) = BuiltIn.entries.associateBy { ComponentName(c, it.target).flattenToString() }

    fun keys(c: Context) = visible(c).keys + tools(c).keys
    fun scan(c: Context, frequent: Boolean = false, progress: (Int) -> Unit = {}): List<LaunchApp> {
        val pm = c.packageManager
        val found = visible(c)
        val counts = if (frequent) counts(c) else emptyMap()
        val tools = tools(c)
        val entries = found.entries.mapIndexed { index, (id, entry) ->
            progress(index * 100 / found.size)
            val pkg = entry.activityInfo.packageName
            val label = entry.loadLabel(pm)?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: pkg
            LaunchApp(id, label, Groups.guess(pkg, label, entry.activityInfo.applicationInfo), counts[pkg] ?: 0)
        }
        val internal = tools.map { (id, tool) ->
            when (tool) {
                BuiltIn.NOTES -> LaunchApp(id, c.getString(R.string.notes_widget), "Productivity")
                BuiltIn.ORGANIZER -> LaunchApp(id, c.getString(R.string.organizer_widget), "Utilities")
            }
        }
        return (entries + internal).distinctBy { it.id }.sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    @Suppress("DEPRECATION")
    fun launcher(c: Context): String {
        val pm = c.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return "Default launcher unavailable"
        val pkg = resolved.activityInfo.packageName
        if (pkg == "android") return "No default launcher selected"
        return try {
            val info = pm.getPackageInfo(pkg, 0)
            val name = if (pkg == "com.sec.android.app.launcher") "One UI Home" else resolved.loadLabel(pm)
            "$name ${info.versionName.orEmpty()}"
        } catch (_: PackageManager.NameNotFoundException) { pkg }
    }

    fun builtIn(component: ComponentName) = BuiltIn.entries.firstOrNull {
        component.className == it.target.name && App.forPackage(component.packageName) == App.HUNTERS
    }

    fun intent(id: String): Intent {
        val target = requireNotNull(ComponentName.unflattenFromString(id))
        return if (builtIn(target) == null) Intent.makeMainActivity(target)
        else Intent(Intent.ACTION_VIEW).setComponent(target)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
