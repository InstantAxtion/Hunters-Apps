package com.instantaxtion.hunters;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Cancel the old schedule and remove legacy credentials even before the next launch. */
public final class OnUpgrade extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;
        PendingResult pending = goAsync();
        // Library initializes on this queue before the completion callback runs.
        Library.get(context).io.execute(() -> {
            try {
                QuickAccessWidget.refreshAfterUpgrade(context);
            } catch (RuntimeException unavailable) {
                // The launcher also refreshes widgets when it binds them again.
            } finally {
                pending.finish();
            }
        });
    }
}
