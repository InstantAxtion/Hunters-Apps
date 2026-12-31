package com.instantaxtion.hunters;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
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
    static void install(Context context, App app, File file, boolean background) throws Exception {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(app.pkg);
        params.setSize(file.length());
        if (background && Build.VERSION.SDK_INT >= 31)
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);

        int sessionId = installer.createSession(params);
        try (PackageInstaller.Session session = installer.openSession(sessionId)) {
            try (FileInputStream in = new FileInputStream(file);
                 OutputStream out = session.openWrite("base.apk", 0, file.length())) {
                GitHub.copy(in, out, 100 * 1024 * 1024);
                session.fsync(out);
            }
            Intent callback = new Intent(context, InstallResult.class)
                    .putExtra("app", app.id).putExtra("background", background);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            session.commit(PendingIntent.getBroadcast(context, sessionId, callback, flags).getIntentSender());
        } catch (Exception e) {
            installer.abandonSession(sessionId);
            throw e;
        }
    }

    static void notify(Context context, App app, Intent approval, String text) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled()) return;
        nm.createNotificationChannel(new NotificationChannel("updates", "App updates", NotificationManager.IMPORTANCE_DEFAULT));
        Intent target = approval != null ? approval : new Intent(context, MainActivity.class).putExtra("updates", true);
        PendingIntent tap = PendingIntent.getActivity(context, app.ordinal(), target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new Notification.Builder(context, "updates")
                .setSmallIcon(R.drawable.notify).setContentTitle(app.label).setContentText(text)
                .setAutoCancel(true).setContentIntent(tap).build();
        nm.notify(app.ordinal(), notification);
    }

    @Override public void onReceive(Context context, Intent intent) {
        App app = App.find(intent.getStringExtra("app"));
        boolean background = intent.getBooleanExtra("background", true);
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent approval = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (approval == null) return;
            if (!background && MainActivity.visible) {
                try { context.startActivity(approval.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
                catch (RuntimeException ignored) { /* offer a notification instead */ }
            }
            notify(context, app, approval, "Tap to approve installation");
        } else {
            if (status == PackageInstaller.STATUS_SUCCESS)
                context.getSystemService(NotificationManager.class).cancel(app.ordinal());
            else if (!background)
                Toast.makeText(context, app.label + " was not installed.", Toast.LENGTH_LONG).show();
            else if (status != PackageInstaller.STATUS_FAILURE_ABORTED)
                notify(context, app, null, "Open Hunters All in One App to review this update");
            Library library = Library.get(context);
            library.io.execute(library::publish);
        }
    }
}
