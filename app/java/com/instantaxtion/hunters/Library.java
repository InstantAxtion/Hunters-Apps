package com.instantaxtion.hunters;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.EnumMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Serialize file, key and installer work. The WebView only receives a read-only snapshot. */
final class Library {
    private static Library instance;
    static synchronized Library get(Context context) {
        if (instance == null) instance = new Library(context.getApplicationContext());
        return instance;
    }

    final ExecutorService io = Executors.newSingleThreadExecutor();
    final Context context;
    private final PackageManager pm;
    private final SharedPreferences prefs;
    private final EnumMap<App,String> issues = new EnumMap<>(App.class);
    volatile String snapshot = "{\"apps\":{}}";
    volatile Runnable listener;
    private boolean checking;
    private static final int JOB = 982;

    private Library(Context context) {
        this.context = context;
        pm = context.getPackageManager();
        prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE);
        io.execute(() -> {
            removeLegacyCredentials();
            for (App a : App.values()) {
                if (a.bundledBlob == null) continue;
                File tmp = temp(a);
                try {
                    if (a.bundledBlob.equals(prefs.getString("bundle." + a.id, "")) && cached(a).exists())
                        continue;
                    try (InputStream in = context.getAssets().open("downloads/" + (a == App.PLAYER ? "DriftPlayer.apk" : "WIMPD.apk"));
                         FileOutputStream out = new FileOutputStream(tmp)) {
                        GitHub.copy(in, out, 100 * 1024 * 1024);
                    }
                    accept(a, tmp, a.bundledBlob);
                    prefs.edit().putString("bundle." + a.id, a.bundledBlob).apply();
                } catch (Exception e) { issues.put(a, "Could not verify bundled APK."); }
                finally { tmp.delete(); }
            }
            automatic(auto());
        });
    }

    private File temp(App a) { return new File(context.getFilesDir(), a.id + "-new.apk"); }
    private File cached(App a) { return new File(context.getFilesDir(), a.id + ".apk"); }
    private boolean auto() { return prefs.getBoolean("auto", true); }
    boolean askForNotifications() {
        if (Build.VERSION.SDK_INT < 33 || !auto() || prefs.getBoolean("askedNotifications", false)) return false;
        prefs.edit().putBoolean("askedNotifications", true).apply();
        return true;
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
    private PackageInfo installed(App a) {
        try { return pm.getPackageInfo(a.pkg, PackageManager.GET_SIGNATURES); }
        catch (PackageManager.NameNotFoundException missing) { return null; }
    }

    @SuppressWarnings("deprecation")
    private PackageInfo inspect(App a, File apk) throws Exception {
        PackageInfo info = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        if (info == null || !a.pkg.equals(info.packageName) || info.signatures == null || info.signatures.length != 1)
            throw new GitHub.Problem("Invalid or unsigned APK.");
        String signer = GitHub.hex(MessageDigest.getInstance("SHA-256").digest(info.signatures[0].toByteArray()));
        if (a.certificate != null && !a.certificate.equals(signer))
            throw new GitHub.Problem("Unrecognized signing key.");
        PackageInfo current = installed(a);
        if (current != null && !java.util.Arrays.equals(info.signatures, current.signatures))
            throw new GitHub.Problem("Installed app has a different signing key.");
        if (info.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT)
            throw new GitHub.Problem("Requires a newer Android version.");
        return info;
    }

    @SuppressWarnings("deprecation")
    private static long code(PackageInfo info) {
        if (info == null) return -1;
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private PackageInfo available(App a) throws Exception {
        return cached(a).exists() ? inspect(a, cached(a)) : null;
    }

    private void accept(App a, File tmp, String key) throws Exception {
        PackageInfo incoming = inspect(a, tmp);
        PackageInfo previous = available(a);
        if (previous == null || code(incoming) > code(previous)) {
            if (!tmp.renameTo(cached(a))) throw new GitHub.Problem("Could not save download.");
        }
        prefs.edit().putString(a.id, key).apply();
    }

    void publish() {
        try {
            JSONObject apps = new JSONObject();
            for (App a : App.values()) {
                JSONObject item = new JSONObject();
                PackageInfo current = installed(a);
                if (current != null) item.put("installed", current.versionName);
                try {
                    PackageInfo next = available(a);
                    if (next != null && code(next) > code(current)) {
                        item.put("version", next.versionName).put("size", cached(a).length());
                        item.put("update", App.isUpdate(code(current), code(next)));
                    } else if (current != null) {
                        item.put("version", current.versionName).put("size", new File(current.applicationInfo.sourceDir).length());
                    } else {
                        item.put("version", JSONObject.NULL);
                    }
                } catch (Exception e) {
                    item.put("version", JSONObject.NULL);
                    item.put("issue", "Could not verify the APK or installed signing key.");
                }
                if (issues.containsKey(a)) item.put("issue", issues.get(a));
                apps.put(a.id, item);
            }
            snapshot = new JSONObject().put("apps", apps).put("auto", auto())
                    .put("checking", checking).put("checked", prefs.getLong("checked",0)).toString();
            Runnable r = listener;
            if (r != null) r.run();
        } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
    }

    void select(App a, MainActivity activity) {
        io.execute(() -> {
            try {
                PackageInfo current = installed(a);
                PackageInfo next = available(a);
                if (current != null && code(current) >= code(next)) {
                    activity.open(a);
                } else if (next == null) {
                    activity.message("No verified download yet. Check Updates.");
                } else if (!pm.canRequestPackageInstalls()) {
                    activity.requestInstall(a);
                } else {
                    activity.message("Preparing " + a.label + "…");
                    InstallResult.install(context, a, cached(a), false);
                }
            } catch (Exception e) { activity.message("Couldn’t install. Check storage, signature and permissions."); }
        });
    }

    void automatic(boolean enabled) {
        prefs.edit().putBoolean("auto", enabled).apply();
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        // Replacing an existing job on each launch would postpone its next check.
        if (!enabled) scheduler.cancel(JOB);
        else if (scheduler.getPendingJob(JOB) == null) {
            JobInfo job = new JobInfo.Builder(JOB, new ComponentName(context, UpdateJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setPeriodic(6 * 60 * 60 * 1000L).setPersisted(true).build();
            if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS)
                prefs.edit().putBoolean("auto", false).apply();
        }
        publish();
    }

    void sync(UpdateJob job) {
        if (job != null && (!auto() || job.stopped)) return;
        checking = true;
        publish();
        try {
            GitHub github = new GitHub();
            for (App a : App.values()) {
                if (job != null && job.stopped) return;
                issues.remove(a);
                File tmp = temp(a);
                try {
                    GitHub.Remote remote = github.latest(a);
                    if (remote == null) continue;
                    if (!remote.key.equals(prefs.getString(a.id, "")) || !cached(a).isFile()) {
                        github.download(remote, tmp);
                        accept(a, tmp, remote.key);
                    }
                    if (job == null || job.stopped) continue;
                    PackageInfo current = installed(a);
                    if (!App.isUpdate(code(current), code(available(a)))) continue;
                    if (pm.canRequestPackageInstalls() && Build.VERSION.SDK_INT >= 31)
                        InstallResult.install(context, a, cached(a), true);
                    else InstallResult.notify(context, a, null, "Update available");
                } catch (GitHub.Problem e) { issues.put(a, e.getMessage()); }
                catch (Exception e) { issues.put(a, "Check failed. Try again when online."); }
                finally { tmp.delete(); }
            }
            prefs.edit().putLong("checked", System.currentTimeMillis()).apply();
        } finally {
            checking = false;
            publish();
        }
    }
}
