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
            @Override String get(String url, String accept, OutputStream out, int limit, String validator) {
                throw new AssertionError("Unexpected request: " + url);
            }
        };
        for (App a : App.values()) {
            String file = switch(a) {
                case PLAYER -> "DriftPlayer.apk";
                case TIMER -> "Drift.apk";
                case BILLS -> "WIMPD.apk";
                case VAULT -> "Hunters-Account-Security-System-Android.apk";
                case HUNTERS -> "Hunters-Everything-App.apk";
            };
            JSONArray list = new JSONArray()
                    .put(release(file,2).put("draft",true))
                    .put(release(file,3).put("prerelease",true))
                    .put(release(file,4).put("published_at","2026-12-21T00:00:00Z"))
                    .put(release(file,5));
            list.getJSONObject(3).getJSONArray("assets").put(0, release(a == App.TIMER ? "DriftPlayer.apk" : "Drift.apk",6).getJSONArray("assets").get(0))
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
        String raw = "https://raw.githubusercontent.com/InstantAxtion/";
        assert GitHub.linkedUrl(App.PLAYER, base + "Drift.apk", "v2") == null;
        assert GitHub.linkedUrl(App.PLAYER, base + "DriftPlayer.apk", "v2").equals(raw + "Drift/" + sha + "/DriftPlayer.apk");
        assert GitHub.linkedUrl(App.BILLS, "https://github.com/InstantAxtion/WIMPD/raw/refs/tags/v1.1.0/downloads/WIMPD.apk", "v1.1.0")
                .equals(raw + "WIMPD/refs/tags/v1.1.0/downloads/WIMPD.apk");
        String managerLink = "https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.1.0/downloads/Hunters-Everything-App.apk";
        assert GitHub.linkedUrl(App.HUNTERS, managerLink, "v1.1.0").equals(raw + "Hunters-Apps/refs/tags/v1.1.0/downloads/Hunters-Everything-App.apk");
        assert GitHub.linkedUrl(App.HUNTERS, managerLink, "v1.0.9") == null;
        assert GitHub.linkedUrl(App.TIMER, base + "DriftPlayer.apk", "v2") == null;
        assert GitHub.linkedUrl(App.TIMER, base + "Drift.apk", "v2").equals(raw + "Drift/" + sha + "/Drift.apk");
        fallbackTests();
        timerAndSelfTests();
        republishedTagTest(managerLink);
        pinnedReleaseTest(managerLink);
        assert App.isUpdate(10, 11);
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
        Limited limited = new Limited();
        for (App a : App.values()) {
            if (a == App.HUNTERS && args[0].equals("before-release")) continue;
            File apk = new File("build/" + a.id + "-live.apk");
            String key = live.fetch(a, "", apk);
            if (key == null) {
                assert a == App.VAULT;
                System.out.println(a.label + ": no signed release yet");
                continue;
            }
            System.out.println(a.label + ": downloaded " + key + " (" + apk.length() + " bytes)");
            if (a == App.HUNTERS && args[0].equals("verify-release")) {
                assert Files.mismatch(apk.toPath(), Path.of("downloads/Hunters-Everything-App.apk")) == -1;
                assert key.matches("https://raw[.]githubusercontent[.]com/InstantAxtion/Hunters-Apps/"
                        + "[0-9a-f]{40}/downloads/Hunters-Everything-App[.]apk") || key.matches("[0-9a-f]{64}")
                        : "Could not confirm a commit-pinned link or release asset. Check the release and API availability.";
                File direct = new File("build/tests/from-manifest.apk");
                String digest = live.fetchHunters(0, "", direct);
                assert digest.matches("[0-9a-f]{64}") && Files.mismatch(direct.toPath(), apk.toPath()) == -1;
                System.out.println("Live independent self-update matches the public release.");
            }
            if (a != App.VAULT && args[0].equals("verify-release")) {
                File fallback = new File("build/" + a.id + "-public.apk");
                assert limited.fetch(a, "", fallback) != null;
                assert Files.mismatch(apk.toPath(), fallback.toPath()) == -1 : a.label;
                assert limited.attempts == 1;
                System.out.println("Public APK matches with API blocked: " + a.label);
            }
        }
    }

    // Exercise the real public file hosts while simulating an exhausted API quota.
    static class Limited extends GitHub {
        int attempts;
        @Override String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
            if (url.startsWith("https://api.github.com/")) {
                attempts++;
                throw new ApiUnavailable(429);
            }
            return super.get(url, accept, out, limit, validator);
        }
    }

    static void republishedTagTest(String link) throws Exception {
        File tmp = new File("build/tests/republished.apk");
        class Tagged extends GitHub {
            String etag = "first";
            @Override String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
                if (url.contains("/releases?")) {
                    JSONObject release = release("other", 1).put("tag_name", "v1.1.0").put("body", link);
                    out.write(new JSONArray().put(release).toString().getBytes("UTF-8"));
                    return "";
                }
                assert url.equals(GitHub.linkedUrl(App.HUNTERS, link, "v1.1.0"));
                if (etag.equals(validator)) return null;
                out.write(etag.getBytes("UTF-8"));
                return etag;
            }
        }
        Tagged api = new Tagged();
        String first = api.fetch(App.HUNTERS, "", tmp);
        assert api.fetch(App.HUNTERS, first, tmp) == null;
        api.etag = "second";
        String newer = api.fetch(App.HUNTERS, first, tmp);
        assert newer != null && !newer.equals(first);
        assert Files.readString(tmp.toPath()).equals("second");
        Files.deleteIfExists(tmp.toPath());
        System.out.println("Revalidation of updated APK at the same release URL passed.");
    }

    static void pinnedReleaseTest(String previousLink) throws Exception {
        // Reproduce a phone that already checked the previous tagged build.
        String commit = "1".repeat(40);
        String link = previousLink.replace("refs/tags/v1.1.0", commit);
        String previous = "etag:" + GitHub.linkedUrl(App.HUNTERS, previousLink, "v1.1.0") + "|previous";
        String expected = "https://raw.githubusercontent.com/InstantAxtion/Hunters-Apps/"
                + commit + "/" + App.HUNTERS.path;
        GitHub client = new GitHub() {
            @Override String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
                if (url.contains("/releases?")) {
                    JSONObject update = release("other", 1).put("tag_name", "v1.2.2")
                            .put("body", "[Download](" + link + ")");
                    out.write(new JSONArray().put(update).toString().getBytes("UTF-8"));
                } else {
                    assert url.equals(expected) && validator == null;
                    out.write(17);
                }
                return "";
            }
        };
        File tmp = new File("build/tests/pinned.apk");
        assert expected.equals(client.fetch(App.HUNTERS, previous, tmp));
        assert tmp.length() == 1;
        Files.delete(tmp.toPath());
        assert client.fetch(App.HUNTERS, expected, tmp) == null && !tmp.exists();
        System.out.println("A new release commit supersedes the previous download cache key.");
    }

    static void timerAndSelfTests() throws Exception {
        File tmp = new File("build/tests/edition.apk");
        byte[] data = new byte[]{11, 22, 33};
        String hash = GitHub.hex(java.security.MessageDigest.getInstance("SHA-256").digest(data));
        class Feed extends GitHub {
            int lists;
            String override = hash;
            @Override String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
                if (url.contains("/releases?")) {
                    lists++;
                    out.write("[]".getBytes("UTF-8"));
                } else if (url.contains("/downloads/latest.json?check=")) {
                    if (override == null) throw new IOException();
                    out.write(new JSONObject().put("versionCode", 16).put("tag", "v1.2.1")
                        .put("sha256", override).toString().getBytes("UTF-8"));
                } else out.write(data);
                return "";
            }
        }
        Feed feed = new Feed();
        feed.fetch(App.PLAYER, "", tmp);
        feed.fetch(App.TIMER, "", tmp);
        assert feed.lists == 1;
        assert feed.fetchHunters(14, "", tmp).equals(hash);
        assert feed.lists == 1; // A stale API list cannot hide a higher published code.
        feed.override = "0".repeat(64);
        try {
            feed.fetchHunters(15, "", tmp);
            throw new AssertionError("Wrong self-update digest accepted");
        } catch (GitHub.Problem expected) {
            assert expected.getMessage().equals("Release checksum mismatch.");
        }
        feed.override = null;
        feed.fetchHunters(15, "", tmp);
        assert feed.lists == 2;
        Files.deleteIfExists(tmp.toPath());
        System.out.println("Shared Drift release lookup and independent signed update discovery passed.");
    }

    static void fallbackTests() throws Exception {
        File tmp = new File("build/tests/test-download.apk");
        Map<App,String> paths = Map.of(
            App.PLAYER, "Drift/refs/heads/downloads/DriftPlayer.apk",
            App.TIMER, "Drift/refs/heads/downloads/Drift.apk",
            App.BILLS, "WIMPD/refs/heads/main/downloads/WIMPD.apk",
            App.HUNTERS, "Hunters-Apps/refs/heads/main/downloads/Hunters-Everything-App.apk");
        for (int status : new int[]{403, 429}) {
            class Blocked extends GitHub {
                int attempts;
                String expected;
                @Override String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
                    if (url.startsWith("https://api.github.com/")) {
                        attempts++;
                        throw new ApiUnavailable(status);
                    }
                    assert url.equals("https://raw.githubusercontent.com/InstantAxtion/" + expected) : url;
                    if (validator != null) {
                        assert validator.equals("test-tag");
                        return null; // HTTP 304
                    }
                    out.write(42);
                    return "test-tag";
                }
            }
            Blocked limited = new Blocked();
            for (App app : App.values()) {
                limited.expected = paths.get(app);
                if (app == App.VAULT) {
                    try {
                        limited.fetch(app, "", tmp);
                        throw new AssertionError("Vault must require a release");
                    } catch (GitHub.ApiUnavailable expected) {}
                    continue;
                }
                String key = limited.fetch(app, "", tmp);
                assert key.endsWith("/" + limited.expected + "|test-tag") && tmp.length() == 1;
                assert limited.fetch(app, key, tmp) == null;
            }
            assert limited.attempts == 1;
        }
        // An asset denial cannot turn off the checksum check on the public APK.
        GitHub assetLimited = new GitHub() {
            @Override String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
                if (url.contains("/releases?")) {
                    out.write(new JSONArray().put(release("Hunters-Everything-App.apk", 7)).toString().getBytes("UTF-8"));
                } else if (url.endsWith("/releases/assets/7")) {
                    throw new ApiUnavailable(403);
                } else {
                    assert validator == null;
                    out.write(42);
                }
                return "";
            }
        };
        try {
            assetLimited.fetch(App.HUNTERS, "etag:previous", tmp);
            throw new AssertionError("Incorrect checksum accepted");
        } catch (GitHub.Problem expected) {
            assert expected.getMessage().equals("Release checksum mismatch.");
        }
        Files.deleteIfExists(tmp.toPath());
        System.out.println("403, 429, conditional downloads, vault isolation and checksum tests passed.");
    }
}
