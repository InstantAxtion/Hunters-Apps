package com.instantaxtion.hunters;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Read only public release metadata. Never follow a URL supplied by the feed. */
final class ReleaseFeed {
    private static final String OWNER = "https://github.com/InstantAxtion/";

    static boolean numeric(String version) {
        return version != null && version.matches("[0-9]{1,9}([.][0-9]{1,9}){0,3}");
    }

    // Drift publishes v2.22.0 for Android versionName 2.22.
    static int compare(String left, String right) {
        String[] a = left.split("[.]"), b = right.split("[.]");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    static String browserUrl(App app, String version) {
        String base = OWNER + app.repo;
        if (app == App.VAULT || app == App.HUNTERS) {
            if (!numeric(version)) throw new IllegalArgumentException();
            return base + (app == App.VAULT ? "/releases/download/v" : "/raw/refs/tags/v")
                    + version + "/" + app.path;
        }
        return base + "/raw/refs/heads/" + app.branch + "/" + app.path;
    }

    static String fromLocation(App app, String location) throws IOException {
        String prefix = OWNER + app.repo + "/releases/tag/v";
        if (location == null || !location.startsWith(prefix) || !numeric(location.substring(prefix.length())))
            throw new IOException("Unexpected release tag");
        return location.substring(prefix.length());
    }

    private static HttpURLConnection connect(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(6000);
        connection.setRequestProperty("Cache-Control", "no-cache");
        connection.setRequestProperty("User-Agent", "Hunters-Everything-App");
        return connection;
    }

    private static JSONObject read(String url, boolean optional) throws Exception {
        HttpURLConnection connection = connect(url);
        try {
            int status = connection.getResponseCode();
            if (optional && status == 404) return null;
            if (status != 200) throw new IOException("Release metadata unavailable");
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    if (bytes.size() + count > 256 * 1024) throw new IOException("Metadata too large");
                    bytes.write(buffer, 0, count);
                }
                return new JSONObject(bytes.toString("UTF-8"));
            }
        } finally { connection.disconnect(); }
    }

    static String fromRelease(App app, JSONObject release) throws Exception {
        if (release == null || release.optBoolean("draft") || release.optBoolean("prerelease")) return null;
        String version = fromLocation(app, OWNER + app.repo + "/releases/tag/" + release.getString("tag_name"));
        if (app != App.VAULT) return version;
        if (release.getString("published_at").compareTo("2026-12-20T04:59:06Z") <= 0) return null;
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if (app.path.equals(asset.optString("name")) && "uploaded".equals(asset.optString("state"))
                    && asset.optString("digest").matches("sha256:[a-f0-9]{64}")) return version;
        }
        return null;
    }

    static String latest(App app) throws Exception {
        String api = "https://api.github.com/repos/InstantAxtion/" + app.repo + "/releases/latest";
        if (app == App.VAULT) return fromRelease(app, read(api, true));
        String pointer = null;
        if (app == App.HUNTERS) {
            try {
                JSONObject json = read("https://raw.githubusercontent.com/InstantAxtion/Hunters-Apps/"
                        + "refs/heads/main/downloads/latest.json?check=" + System.currentTimeMillis(), false);
                String tag = json.getString("tag");
                if (tag.startsWith("v") && numeric(tag.substring(1)) && json.getLong("versionCode") > 0
                        && json.getString("sha256").matches("[a-f0-9]{64}")) pointer = tag.substring(1);
            } catch (Exception unavailable) { /* Check the public release independently. */ }
        }
        String version;
        HttpURLConnection connection = connect(OWNER + app.repo + "/releases/latest");
        try {
            connection.setRequestMethod("HEAD");
            int status = connection.getResponseCode();
            if (status < 300 || status >= 400) throw new IOException("No release redirect");
            version = fromLocation(app, connection.getHeaderField("Location"));
        } catch (IOException unavailable) {
            if (pointer != null) return pointer;
            version = fromRelease(app, read(api, false));
            if (version == null) throw new IOException("No stable release");
        } finally { connection.disconnect(); }
        return pointer != null && compare(pointer, version) > 0 ? pointer : version;
    }
}
