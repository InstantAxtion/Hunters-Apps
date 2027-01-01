package com.instantaxtion.hunters;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.json.JSONObject;

public class ReleaseFeedTest {
    public static void main(String[] args) throws Exception {
        assert ReleaseFeed.compare("2.22", "2.22.0") == 0;
        assert ReleaseFeed.compare("1.10", "1.9.9") > 0;
        assert ReleaseFeed.compare("1.6.2", "1.7.0") < 0;
        assert !ReleaseFeed.numeric("../1.0");
        assert !ReleaseFeed.numeric("1.7.0-rc");
        assert !ReleaseFeed.numeric("9999999999");
        assert ReleaseFeed.browserUrl(App.PLAYER, null).endsWith("/downloads/DriftPlayer.apk");
        assert ReleaseFeed.browserUrl(App.TIMER, "2.22").endsWith("/downloads/Drift.apk");
        assert !App.TIMER.allowsNewInstall() && !App.HUNTERS.allowsNewInstall();
        assert ReleaseFeed.browserUrl(App.HUNTERS, "1.7.0").equals(
                "https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.7.0/downloads/Hunters-Everything-App.apk");
        try {
            ReleaseFeed.browserUrl(App.HUNTERS, "../../other");
            throw new AssertionError();
        } catch (IllegalArgumentException expected) {}
        for (String bad : new String[]{"https://example.org/v1.2", null,
                "https://github.com/InstantAxtion/WIMPD/releases/tag/v1.7.0",
                "https://github.com/InstantAxtion/Hunters-Apps/releases/tag/v1?fake"}) {
            try {
                ReleaseFeed.fromLocation(App.HUNTERS, bad);
                throw new AssertionError();
            } catch (IOException expected) {}
        }
        JSONObject asset = new JSONObject().put("name", App.VAULT.path).put("state","uploaded");
        JSONObject release = new JSONObject().put("tag_name","v1.2.3").put("published_at","2027-01-01T00:00:00Z")
                .put("assets", new org.json.JSONArray().put(asset));
        assert ReleaseFeed.fromRelease(App.VAULT, release) == null;
        asset.put("digest","sha256:" + "a".repeat(64));
        assert ReleaseFeed.fromRelease(App.VAULT, release).equals("1.2.3");
        release.put("published_at","2026-12-20T04:59:06Z");
        assert ReleaseFeed.fromRelease(App.VAULT, release) == null;
        release.put("prerelease", true);
        assert ReleaseFeed.fromRelease(App.PLAYER, release) == null;
        if (args.length == 0) return;
        if (System.getenv("HTTPS_PROXY") != null) {
            URI proxy = URI.create(System.getenv("HTTPS_PROXY"));
            System.setProperty("https.proxyHost", proxy.getHost());
            System.setProperty("https.proxyPort", Integer.toString(proxy.getPort() > 0 ? proxy.getPort() : 80));
        }
        for (App a : App.values()) {
            String version = ReleaseFeed.latest(a);
            System.out.println(a.label + " version " + version);
            assert ReleaseFeed.numeric(version) || a == App.VAULT;
            if (a == App.HUNTERS && args[0].equals("verify-release"))
                assert ("v" + version).equals(new JSONObject(Files.readString(Path.of("downloads/latest.json"))).getString("tag"));
        }
    }
}
