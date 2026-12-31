package com.instantaxtion.hunters;

import java.util.ArrayDeque;
import org.json.JSONObject;

/** One user request, in memory only. Library owns this on its serial executor. */
final class InstallQueue {
    private final ArrayDeque<App> queue = new ArrayDeque<>();
    private int total;
    private boolean updatesOnly;
    boolean waitingPermission;
    int session = -1;

    boolean busy() { return !queue.isEmpty(); }
    boolean ready() { return busy() && !waitingPermission && session == -1; }
    boolean updatesOnly() { return updatesOnly; }
    App current() { return queue.peek(); }
    int total() { return total; }
    int position() { return total - queue.size() + 1; }

    void download(App app) {
        if (busy() || app == App.HUNTERS) return;
        updatesOnly = false;
        queue.add(app);
        total = 1;
    }

    void updates(JSONObject apps, App target) {
        if (busy()) return;
        updatesOnly = true;
        for (App app : App.values()) {
            if (target != null && target != app) continue;
            JSONObject item = apps.optJSONObject(app.id);
            if (item == null || item.isNull("installed") || item.optBoolean("timerOnly")
                    || !item.optBoolean("downloadable") || !item.optBoolean("update")) continue;
            queue.add(app);
        }
        // Replacing this process can end the queue, so update Hunters last.
        if (queue.remove(App.HUNTERS)) queue.addLast(App.HUNTERS);
        total = queue.size();
    }

    void skip() { queue.remove(); }

    void finish(App app, int id, boolean success) {
        if (id < 0 || session != id || app != current()) return;
        if (success) skip();
        else clear();
        session = -1;
    }

    void clear() {
        queue.clear();
        waitingPermission = false;
        session = -1;
    }
}
