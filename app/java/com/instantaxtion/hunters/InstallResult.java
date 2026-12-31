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
    static void install(Context context, App app, File file) throws Exception {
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
                    .putExtra("app", app.id);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            session.commit(PendingIntent.getBroadcast(context, sessionId, callback, flags).getIntentSender());
        } catch (Exception e) {
            installer.abandonSession(sessionId);
            throw e;
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        App app = App.find(intent.getStringExtra("app"));
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent approval = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (approval == null) return;
            if (MainActivity.visible) {
                try { context.startActivity(approval.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
                catch (RuntimeException ignored) { /* allow a manual retry */ }
            }
            int id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
            if (id >= 0) context.getPackageManager().getPackageInstaller().abandonSession(id);
            Toast.makeText(context, "Return to the app and retry installation.", Toast.LENGTH_LONG).show();
        } else {
            if (status != PackageInstaller.STATUS_SUCCESS)
                Toast.makeText(context, app.label + " was not installed.", Toast.LENGTH_LONG).show();
            Library library = Library.get(context);
            library.io.execute(library::publish);
        }
    }
}
