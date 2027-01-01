package com.instantaxtion.hunters;

import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import java.io.File;
import java.security.MessageDigest;
import java.util.EnumMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Serialize catalog changes. The WebView only receives a read-only snapshot. */
final class Library {
    private static Library instance;
    static synchronized Library get(Context context) {
        if (instance == null) instance = new Library(context.getApplicationContext());
        return instance;
    }

    final ExecutorService io = Executors.newSingleThreadExecutor();
    private final PackageManager pm;
    private final SharedPreferences prefs;
    private final EnumMap<App,String> issues = new EnumMap<>(App.class);
    volatile String snapshot = "{\"apps\":{}}";
    volatile MainActivity foreground;
    private int pendingChecks;
    private static final int LEGACY_JOB = 982;

    private Library(Context context) {
        pm = context.getPackageManager();
        prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE);
        io.execute(() -> {
            context.getSystemService(JobScheduler.class).cancel(LEGACY_JOB);
            prefs.edit().remove("auto").remove("askedNotifications").apply();
            removeLegacyCredentials();
            // Retire only the old private APK cache. Notes and organizer data are separate.
            SharedPreferences.Editor migration = prefs.edit();
            for (App a : App.values()) {
                new File(context.getFilesDir(), a.id + ".apk").delete();
                new File(context.getFilesDir(), a.id + "-new.apk").delete();
                migration.remove("bundle." + a.id).remove(a.id).remove("code." + a.id);
            }
            migration.apply();
            resume();
        });
    }

    private void removeLegacyCredentials() {
        if (!prefs.contains("token") && !prefs.contains("iv")) return;
        // Remove the encrypted value before touching Keystore, even if the old key is unavailable.
        prefs.edit().remove("token").remove("iv").commit();
        try {
            java.security.KeyStore keys = java.security.KeyStore.getInstance("AndroidKeyStore");
            keys.load(null);
            keys.deleteEntry("hunters-github");
        } catch (Exception ignored) { /* No stored value remains to decrypt. */ }
    }

    @SuppressWarnings("deprecation")
    private PackageInfo findPackage(String pkg) {
        try { return pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES); }
        catch (PackageManager.NameNotFoundException missing) { return null; }
    }

    @SuppressWarnings("deprecation")
    private static String signer(PackageInfo info) {
        if (info.signatures == null || info.signatures.length != 1) return null;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(info.signatures[0].toByteArray());
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format("%02x", b & 255));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private PackageInfo installed(App a) {
        PackageInfo info = findPackage(a.pkg);
        if (a == App.TIMER && (info == null || !a.certificate.equals(signer(info)))) return null;
        return info;
    }

    private String version(App app) {
        String value = prefs.getString("release." + app.id, null);
        return ReleaseFeed.numeric(value) ? value : null;
    }

    private boolean canUpdate(App app, PackageInfo current, String available) {
        return current != null && available != null && ReleaseFeed.numeric(current.versionName)
                && (app.certificate == null || app.certificate.equals(signer(current)))
                && ReleaseFeed.compare(available, current.versionName) > 0;
    }

    void resume() {
        try {
            JSONObject apps = new JSONObject();
            for (App a : App.values()) {
                PackageInfo current = installed(a);
                if (a == App.TIMER && current == null) {
                    issues.remove(a);
                    if (version(a) != null) prefs.edit().remove("release." + a.id).apply();
                    continue;
                }
                String latest = version(a);
                JSONObject item = new JSONObject();
                if (current != null) {
                    item.put("installed", current.versionName);
                    if (a.certificate != null && !a.certificate.equals(signer(current)))
                        item.put("issue", "Installed app has a different signing key.");
                    else if (!ReleaseFeed.numeric(current.versionName))
                        item.put("issue", "Couldn’t compare installed version.");
                    if (canUpdate(a, current, latest)) item.put("update", true);
                    else latest = current.versionName;
                }
                item.put("downloadable", a != App.VAULT || version(a) != null);
                if (latest != null) item.put("version", latest);
                if (issues.containsKey(a)) item.put("issue", issues.get(a));
                apps.put(a.id, item);
            }
            JSONObject state = new JSONObject().put("apps", apps)
                    .put("checking", pendingChecks > 0).put("checked", prefs.getLong("release.checked",0));
            String next = state.toString();
            if (next.equals(snapshot)) return;
            snapshot = next;
            MainActivity activity = foreground;
            if (activity != null) activity.js("window.refresh && refresh()");
        } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
    }

    void select(App a, MainActivity activity) {
        io.execute(() -> {
            if (foreground != activity) return;
            if (installed(a) != null) activity.open(a.label, a.pkg);
            else resume();
        });
    }

    void download(App a, MainActivity activity) {
        io.execute(() -> {
            if (foreground != activity || pendingChecks != 0) return;
            PackageInfo current = installed(a);
            String latest = version(a);
            // Recheck the package after the confirmation dialog, especially for Timer.
            if (current == null ? a.allowsNewInstall() && (a != App.VAULT || latest != null)
                    : canUpdate(a, current, latest)) {
                activity.browse(ReleaseFeed.browserUrl(a, latest));
            } else {
                resume();
                activity.message("App status changed. Check updates again.");
            }
        });
    }

    void checkForUpdates() {
        if (pendingChecks != 0) return;
        ExecutorService checks = Executors.newFixedThreadPool(4);
        try {
            boolean timer = installed(App.TIMER) != null;
            for (App a : App.values()) {
                if (a == App.TIMER && !timer) continue;
                if (a == App.PLAYER && timer && installed(a) == null) continue;
                pendingChecks++;
                checks.execute(() -> {
                    try {
                        String latest = ReleaseFeed.latest(a);
                        io.execute(() -> complete(a, latest, false));
                    } catch (Exception unavailable) {
                        io.execute(() -> complete(a, null, true));
                    }
                });
            }
            resume();
        } finally { checks.shutdown(); }
    }

    private void complete(App app, String latest, boolean failed) {
        issues.remove(app);
        if (failed) issues.put(app, "Check failed. Try again when online.");
        else prefs.edit().putString("release." + app.id, latest).apply();
        if (--pendingChecks == 0) {
            prefs.edit().putLong("release.checked", System.currentTimeMillis()).apply();
            resume();
        }
    }
}
