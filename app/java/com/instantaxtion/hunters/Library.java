package com.instantaxtion.hunters;

import android.app.job.JobScheduler;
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
    volatile MainActivity foreground;
    private final InstallQueue installs = new InstallQueue();
    // Only the serial executor touches the cache, installer and UI snapshot.
    private final EnumMap<App,PackageInfo> checkedFiles = new EnumMap<>(App.class);
    private int pendingChecks;
    private static final int LEGACY_JOB = 982;

    private Library(Context context) {
        this.context = context;
        pm = context.getPackageManager();
        prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE);
        io.execute(() -> {
            context.getSystemService(JobScheduler.class).cancel(LEGACY_JOB);
            prefs.edit().remove("auto").remove("askedNotifications").apply();
            removeLegacyCredentials();
            for (App a : App.values()) {
                if (a.bundledBlob == null) continue;
                File tmp = temp(a);
                try {
                    if (a.bundledBlob.equals(prefs.getString("bundle." + a.id, "")) && !cachedKey(a).isEmpty())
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
            publish();
        });
    }

    private File temp(App a) { return new File(context.getFilesDir(), a.id + "-new.apk"); }
    private File cached(App a) { return new File(context.getFilesDir(), a.id + ".apk"); }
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
            return GitHub.hex(MessageDigest.getInstance("SHA-256").digest(info.signatures[0].toByteArray()));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private PackageInfo installed(App a) {
        PackageInfo info = findPackage(a.pkg);
        if (a == App.TIMER && (info == null || !a.certificate.equals(signer(info)))) return null;
        return info;
    }

    boolean hasTimer() { return installed(App.TIMER) != null; }

    private void forgetTimer() {
        issues.remove(App.TIMER);
        checkedFiles.remove(App.TIMER);
        cached(App.TIMER).delete();
        if (prefs.contains(App.TIMER.id))
            prefs.edit().remove(App.TIMER.id).remove("code." + App.TIMER.id).apply();
    }

    @SuppressWarnings("deprecation")
    private PackageInfo inspect(App a, File apk) throws Exception {
        PackageInfo info = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        String signer = info == null ? null : signer(info);
        if (signer == null || !a.pkg.equals(info.packageName))
            throw new GitHub.Problem("Invalid or unsigned APK.");
        if (a.certificate != null && !a.certificate.equals(signer))
            throw new GitHub.Problem("Unrecognized signing key.");
        PackageInfo current = findPackage(a.pkg);
        if (a == App.TIMER && current == null)
            throw new GitHub.Problem("Drift Player Timer is no longer installed.");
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

    private PackageInfo forDisplay(App a) throws Exception {
        if (pendingChecks == 0 && !checkedFiles.containsKey(a)) return available(a);
        if (!checkedFiles.containsKey(a)) checkedFiles.put(a, available(a));
        return checkedFiles.get(a);
    }

    // A saved release URL alone does not prove the corresponding APK is still on disk.
    private PackageInfo verifiedCache(App a) {
        try { return forDisplay(a); }
        catch (Exception invalidCache) { return null; }
    }

    private String cachedKey(App a) {
        PackageInfo previous = verifiedCache(a);
        if (previous == null || code(previous) != prefs.getLong("code." + a.id, -1)) return "";
        return prefs.getString(a.id, "");
    }

    private void accept(App a, File tmp, String key) throws Exception {
        PackageInfo incoming = inspect(a, tmp);
        PackageInfo previous = verifiedCache(a);
        if (code(incoming) < code(previous)) return;
        if (!tmp.renameTo(cached(a))) throw new GitHub.Problem("Could not save download.");
        if (pendingChecks > 0) checkedFiles.put(a, incoming);
        prefs.edit().putString(a.id, key).putLong("code." + a.id, code(incoming)).apply();
    }

    void publish() {
        try {
            JSONObject apps = new JSONObject();
            for (App a : App.values()) {
                JSONObject item = new JSONObject();
                PackageInfo current = installed(a);
                if (a == App.TIMER && current == null) {
                    forgetTimer();
                    continue;
                }
                if (current != null) item.put("installed", current.versionName);
                try {
                    PackageInfo next = forDisplay(a);
                    item.put("downloadable", next != null);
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
            JSONObject state = new JSONObject().put("apps", apps)
                    .put("checking", pendingChecks > 0).put("checked", prefs.getLong("checked",0));
            if (installs.busy()) {
                state.put("installing", installs.current().id)
                        .put("position", installs.position()).put("total", installs.total());
            }
            String next = state.toString();
            if (next.equals(snapshot)) return;
            snapshot = next;
            MainActivity activity = foreground;
            if (activity != null) activity.js("window.refresh && refresh()");
        } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
    }

    void select(App a, MainActivity activity) {
        io.execute(() -> {
            if (installs.busy() || pendingChecks != 0 || foreground != activity) return;
            PackageInfo current = installed(a);
            if (current != null) {
                activity.open(a.label, current.packageName);
            } else if (a.allowsNewInstall()) {
                installs.download(a);
                resume();
            }
        });
    }

    // A null target means all updates that were visible when the user tapped.
    void update(App target) {
        if (foreground == null || pendingChecks != 0 || installs.busy()) return;
        try {
            installs.updates(new JSONObject(snapshot).getJSONObject("apps"), target);
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
        resume();
    }

    void installPermission(boolean granted) {
        if (!installs.waitingPermission) return;
        installs.waitingPermission = false;
        if (!granted) installs.clear();
        resume();
    }

    void installFinished(App a, int session, boolean success) {
        installs.finish(a, session, success);
        resume();
    }

    private void stopInstalls(String reason) {
        installs.clear();
        MainActivity activity = foreground;
        if (activity != null) activity.message(reason);
    }

    // Always run on io. Either Android's result or onResume can arrive first.
    void resume() {
        while (installs.ready()) {
            MainActivity activity = foreground;
            if (activity == null) break;
            App a = installs.current();
            try {
                PackageInfo current = installed(a);
                // An app can be removed while a prior update or permission prompt is open.
                if (installs.updatesOnly() && current == null) {
                    installs.skip();
                    continue;
                }
                PackageInfo next = available(a);
                if (installs.updatesOnly()) {
                    if (next != null && code(current) >= code(next)) {
                        installs.skip();
                        continue;
                    }
                } else if (current != null) {
                    installs.clear();
                    break;
                }
                if (next == null) {
                    stopInstalls("No verified download for " + a.label + ". Tap Check now.");
                } else if (!pm.canRequestPackageInstalls()) {
                    installs.waitingPermission = true;
                    activity.requestInstall();
                } else {
                    installs.session = InstallResult.install(context, a, cached(a));
                }
            } catch (Exception e) {
                stopInstalls("Couldn’t install " + a.label + ". Check storage, signature and permissions.");
            }
        }
        publish();
    }

    void checkForUpdates() {
        if (pendingChecks != 0 || installs.busy()) return;
        GitHub github = new GitHub();
        ExecutorService downloads = Executors.newFixedThreadPool(3);
        try {
            boolean timer = hasTimer();
            for (App a : App.values()) {
                if (a == App.TIMER && !timer) continue;
                if (a == App.PLAYER && timer && installed(a) == null) continue;
                pendingChecks++;
                String previous = cachedKey(a);
                long knownCode = a == App.HUNTERS ? Math.max(code(installed(a)), code(verifiedCache(a))) : -1;
                downloads.execute(() -> fetch(github, a, previous, knownCode));
            }
            publish();
        } finally {
            // Let submitted downloads finish without keeping any background workers alive.
            downloads.shutdown();
        }
    }

    private void fetch(GitHub github, App app, String previous, long knownCode) {
        try {
            String key = app == App.HUNTERS
                    ? github.fetchHunters(knownCode, previous, temp(app))
                    : github.fetch(app, previous, temp(app));
            io.execute(() -> complete(app, key, null));
        } catch (Exception e) {
            io.execute(() -> complete(app, null, e));
        }
    }

    private void complete(App app, String key, Exception failure) {
        issues.remove(app);
        try {
            if (app == App.TIMER && !hasTimer()) return;
            if (failure != null) throw failure;
            if (key != null) accept(app, temp(app), key);
        } catch (GitHub.Problem e) { issues.put(app, e.getMessage()); }
        catch (Exception e) { issues.put(app, "Check failed. Try again when online."); }
        finally {
            temp(app).delete();
            if (--pendingChecks == 0) {
                prefs.edit().putLong("checked", System.currentTimeMillis()).apply();
                // Present a single consistent result, even when downloads finish out of order.
                publish();
                checkedFiles.clear();
            }
        }
    }
}
