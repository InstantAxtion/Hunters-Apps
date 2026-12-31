package com.instantaxtion.hunters;

import org.json.JSONObject;

public final class InstallQueueTest {
    private static JSONObject eligible() {
        return new JSONObject().put("installed", "1.0").put("downloadable", true).put("update", true);
    }

    public static void main(String[] args) {
        InstallQueue q = new InstallQueue();
        JSONObject apps = new JSONObject();
        for (App app : App.values()) if (app != App.TIMER) apps.put(app.id, eligible());
        assert App.PLAYER.allowsNewInstall() && !App.TIMER.allowsNewInstall();
        assert !App.TIMER.pkg.equals(App.PLAYER.pkg) && App.TIMER.certificate.equals(App.PLAYER.certificate);
        q.download(App.TIMER);
        q.updates(apps, App.TIMER);
        assert !q.busy();

        q.updates(apps, null);
        assert q.ready() && q.updatesOnly() && q.current() == App.PLAYER;
        assert q.total() == 4 && q.position() == 1;
        q.waitingPermission = true;
        assert !q.ready();
        q.waitingPermission = false;
        q.session = 4;
        q.download(App.BILLS);
        q.updates(apps, App.HUNTERS);
        q.finish(App.BILLS, 4, true);
        q.finish(App.PLAYER, 3, false);
        assert q.current() == App.PLAYER && !q.ready() && q.total() == 4;
        q.finish(App.PLAYER, 4, true);
        assert q.ready() && q.current() == App.BILLS && q.position() == 2;
        q.skip(); // Already updated by another installer.
        assert q.position() == 3 && q.current() == App.VAULT;
        q.session = 5;
        q.finish(App.VAULT, 5, true);
        assert q.position() == 4 && q.current() == App.HUNTERS;
        q.session = 6;
        q.finish(App.HUNTERS, 6, true);
        assert !q.busy();

        q.updates(apps, null);
        q.session = 7;
        q.finish(App.PLAYER, 7, false); // Android cancellation stops the entire batch.
        assert !q.busy() && q.session == -1;
        q.updates(apps, App.BILLS);
        assert q.total() == 1 && q.current() == App.BILLS;
        q.clear();

        apps.getJSONObject("bills").put("installed", JSONObject.NULL);
        apps.getJSONObject("player").put("update", false);
        apps.getJSONObject("vault").put("downloadable", false);
        apps.getJSONObject("hunters").put("update", false);
        q.updates(apps, null);
        assert !q.busy();
        q.updates(apps, App.PLAYER);
        assert !q.busy();
        apps.put("timer", eligible());
        q.updates(apps, null);
        assert q.current() == App.TIMER && q.total() == 1 && q.updatesOnly();
        q.clear();
        apps.put("player", eligible());
        q.updates(apps, null);
        assert q.current() == App.PLAYER && q.total() == 2;
        q.skip();
        assert q.current() == App.TIMER;
        q.clear();
        q.download(App.HUNTERS);
        assert !q.busy();
        q.download(App.BILLS);
        assert q.ready() && q.total() == 1 && !q.updatesOnly() && q.current() == App.BILLS;
        System.out.println("Update selection, queue order, duplicate callbacks and cancellation passed.");
    }
}
