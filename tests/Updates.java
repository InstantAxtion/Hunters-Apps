package com.instantaxtion.hunters;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;

public class Updates {
    static JSONObject release(String filename, int id) {
        JSONObject file = new JSONObject().put("id", id).put("state", "uploaded").put("name", filename)
                .put("digest","sha256:" + "a".repeat(64));
        return new JSONObject().put("draft",false).put("prerelease",false).put("published_at","2027-01-02T00:00:00Z")
                .put("tag_name","v1.2.3").put("assets",new JSONArray().put(file));
    }

    public static void main(String[] args) throws Exception {
        GitHub fixture = new GitHub() {
            @Override void get(String url, String accept, OutputStream out, int limit) {
                throw new AssertionError("Unexpected request: " + url);
            }
        };
        for (App a : App.values()) {
            String file = switch(a) {
                case PLAYER -> "DriftPlayer.apk";
                case BILLS -> "WIMPD.apk";
                case VAULT -> "Hunters-Account-Security-System-Android.apk";
                case HUNTERS -> "Hunters-All-in-One-App.apk";
            };
            JSONArray list = new JSONArray()
                    .put(release(file,2).put("draft",true))
                    .put(release(file,3).put("prerelease",true))
                    .put(release(file,4).put("published_at","2026-12-21T00:00:00Z"))
                    .put(release(file,5));
            list.getJSONObject(3).getJSONArray("assets").put(0, release("Drift.apk",6).getJSONArray("assets").get(0))
                    .put(release(file,5).getJSONArray("assets").get(0));
            GitHub.Remote picked = fixture.resolve(a, list);
            assert picked.url.equals("https://api.github.com/repos/InstantAxtion/" + a.repo + "/releases/assets/5");
            assert picked.sha256.length() == 64;
            System.out.println("Stable APK asset selection passed: " + a.label);
        }
        assert fixture.resolve(App.VAULT, new JSONArray()) == null;
        assert fixture.resolve(App.VAULT, new JSONArray().put(release(App.VAULT.path,1)
                .put("published_at","2026-12-17T00:00:00Z"))) == null;
        String sha = "e".repeat(40);
        String base = "https://github.com/InstantAxtion/Drift/raw/" + sha + "/";
        assert GitHub.linkedPath(App.PLAYER, base + "Drift.apk", "v2").equals(App.PLAYER.path);
        assert GitHub.linkedPath(App.PLAYER, base + "DriftPlayer.apk", "v2").equals("DriftPlayer.apk?ref=" + sha);
        assert GitHub.linkedPath(App.BILLS, "https://github.com/InstantAxtion/WIMPD/raw/refs/tags/v1.1.0/downloads/WIMPD.apk", "v1.1.0")
                .equals("downloads/WIMPD.apk?ref=v1.1.0");
        String managerLink = "https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.0.5/downloads/Hunters-All-in-One-App.apk";
        assert GitHub.linkedPath(App.HUNTERS, managerLink, "v1.0.5").equals("downloads/Hunters-All-in-One-App.apk?ref=v1.0.5");
        assert App.isUpdate(5, 6);
        assert !App.isUpdate(3, 3);
        assert !App.isUpdate(3, 2);
        assert !App.isUpdate(-1, 3);
        if (args.length == 0) return;
        // Desktop Java does not pick up the cloud HTTPS proxy automatically.
        String proxy = System.getenv("HTTPS_PROXY");
        if (proxy != null && !proxy.isBlank()) {
            java.net.URI uri = java.net.URI.create(proxy);
            System.setProperty("https.proxyHost", uri.getHost());
            System.setProperty("https.proxyPort", Integer.toString(uri.getPort() > 0 ? uri.getPort() : 80));
        }
        GitHub live = new GitHub();
        for (App a : App.values()) {
            if (a == App.HUNTERS && args[0].equals("before-release")) continue;
            GitHub.Remote remote = live.latest(a);
            if (remote == null) {
                assert a == App.VAULT;
                System.out.println(a.label + ": no signed release yet");
                continue;
            }
            File apk = new File("build/" + a.id + "-live.apk");
            live.download(remote, apk);
            System.out.println(a.label + ": downloaded " + remote.key + " (" + apk.length() + " bytes)");
            if (a == App.HUNTERS && args[0].equals("verify-release"))
                assert Files.mismatch(apk.toPath(), Path.of("downloads/Hunters-All-in-One-App.apk")) == -1;
        }
    }
}
