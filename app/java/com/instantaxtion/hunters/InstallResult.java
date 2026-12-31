package com.instantaxtion.hunters;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;

public final class InstallResult extends BroadcastReceiver {
    static int install(Context context, App app, File file) throws Exception {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(app.pkg);
        params.setSize(file.length());
        if (Build.VERSION.SDK_INT >= 31)
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);

        int sessionId = installer.createSession(params);
        try (PackageInstaller.Session session = installer.openSession(sessionId)) {
            try (FileInputStream in = new FileInputStream(file);
                 OutputStream out = session.openWrite("base.apk", 0, file.length())) {
                GitHub.copy(in, out, 100 * 1024 * 1024);
                session.fsync(out);
            }
            Intent callback = new Intent(context, InstallResult.class)
                    .putExtra("app", app.id).putExtra("session", sessionId);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            session.commit(PendingIntent.getBroadcast(context, sessionId, callback, flags).getIntentSender());
            return sessionId;
        } catch (Exception e) {
            installer.abandonSession(sessionId);
            throw e;
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        App app = App.find(intent.getStringExtra("app"));
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        int session = intent.getIntExtra("session", intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1));
        Library library = Library.get(context);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent approval = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            MainActivity activity = library.foreground;
            if (approval != null && activity != null && (app != App.TIMER || library.hasTimer())) {
                try { activity.startActivity(approval); return; }
                catch (RuntimeException ignored) { /* Stop the queue so the user can retry. */ }
            }
            if (session >= 0) {
                try { context.getPackageManager().getPackageInstaller().abandonSession(session); }
                catch (RuntimeException ignored) { /* The session may already be closed. */ }
            }
        }
        boolean success = status == PackageInstaller.STATUS_SUCCESS;
        if (!success) Toast.makeText(context, app.label + " was not installed.", Toast.LENGTH_LONG).show();
        PendingResult pending = goAsync();
        library.io.execute(() -> {
            try { library.installFinished(app, session, success); }
            finally { pending.finish(); }
        });
    }
}
