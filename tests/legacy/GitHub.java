package com.instantaxtion.hunters;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.security.MessageDigest;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONObject;

class GitHub {
    private static final String API = "https://api.github.com/repos/InstantAxtion/";
    private static final String PUBLIC = "https://raw.githubusercontent.com/InstantAxtion/";
    private static final String BINARY = "application/octet-stream";
    // One client per manual check. Stop querying the API once it refuses a request.
    private volatile ApiUnavailable blocked;
    private String driftReleases;

    // When both editions are installed, resolve their exact files from the same release list.
    private synchronized String driftReleases(String url) throws IOException {
        if (blocked != null) throw blocked;
        if (driftReleases == null) {
            try { driftReleases = json(url); }
            catch (ApiUnavailable e) { blocked = e; throw e; }
        }
        return driftReleases;
    }

    static class Problem extends IOException {
        Problem(String message) { super(message); }
    }

    static class ApiUnavailable extends Problem {
        ApiUnavailable(int status) {
            super(status == 429 ? "GitHub limited release checks. Try again later."
                    : "GitHub denied access to release details. Try again later.");
        }
    }

    static class Remote {
        final String key, url, sha256;
        Remote(String key, String url, String sha256) {
            this.key = key;
            this.url = url;
            this.sha256 = sha256;
        }
    }

    // Write only to a temporary file. Library verifies package, signer and version before use.
    // A null result means no new APK was downloaded.
    String fetch(App a, String cachedKey, File tmp) throws Exception {
        Remote remote = null;
        if (blocked == null) {
            try {
                String url = API + a.repo + "/releases?per_page=20";
                String releases = a == App.PLAYER || a == App.TIMER ? driftReleases(url) : json(url);
                remote = resolve(a, new JSONArray(releases));
                return download(remote, cachedKey, tmp);
            } catch (ApiUnavailable e) {
                blocked = e;
            }
        }
        // The vault requires stable release metadata and a digest, even during an outage.
        if (a.branch == null) throw blocked;
        // If an asset request was denied, still require its published checksum.
        return download(publicFile(a, remote == null ? null : remote.sha256), cachedKey, tmp);
    }

    // An independent, small, cache-busted release pointer for phones seeing an old API response.
    // Only accept a numeric release tag at our own repository and verify the APK digest.
    String fetchHunters(long knownCode, String cachedKey, File tmp) throws Exception {
        String repo = PUBLIC + App.HUNTERS.repo;
        JSONObject info = null;
        try {
            info = new JSONObject(json(repo + "/refs/heads/main/downloads/latest.json?check="
                    + System.currentTimeMillis()));
        } catch (IOException | org.json.JSONException unavailable) {
            // Existing release discovery works independently of the public pointer.
        }
        if (info != null && info.optLong("versionCode", -1) > knownCode) {
            String tag = info.optString("tag");
            String digest = info.optString("sha256");
            if (tag.matches("v[0-9]+[.][0-9]+[.][0-9]+") && digest.matches("[a-f0-9]{64}")) {
                String url = repo + "/refs/tags/" + tag + "/" + App.HUNTERS.path;
                return download(new Remote(digest, url, digest), cachedKey, tmp);
            }
        }
        return fetch(App.HUNTERS, cachedKey, tmp);
    }

    private static Remote publicFile(App a, String sha256) {
        String url = PUBLIC + a.repo + "/refs/heads/" + a.branch + "/" + a.path;
        return new Remote(null, url, sha256);
    }

    Remote resolve(App a, JSONArray releases) throws Exception {
        String repo = API + a.repo;
        String name = a.path.substring(a.path.lastIndexOf('/') + 1);
        JSONObject latest = null;
        for (int i = 0; i < releases.length(); i++) {
            JSONObject release = releases.getJSONObject(i);
            if (release.getBoolean("draft") || release.getBoolean("prerelease")) continue;
            if (latest == null || release.getString("published_at").compareTo(latest.getString("published_at")) > 0)
                latest = release;
        }
        if (latest != null) {
            // Never offer vault releases from before retirement of its old signing key.
            if (a == App.VAULT && latest.getString("published_at").compareTo("2026-12-20T04:59:06Z") <= 0)
                return null;
            JSONArray assets = latest.getJSONArray("assets");
            for (int j = 0; j < assets.length(); j++) {
                JSONObject asset = assets.getJSONObject(j);
                if (!name.equals(asset.getString("name")) || !"uploaded".equals(asset.getString("state"))) continue;
                String digest = asset.optString("digest");
                if (!digest.matches("sha256:[a-f0-9]{64}")) throw new Problem("Missing GitHub asset checksum.");
                return new Remote(digest, repo + "/releases/assets/" + asset.getLong("id"),
                        digest.substring(7));
            }
            if (a == App.VAULT) return null;
            // Commit URLs are immutable. A tag can be republished, so revalidate it.
            String url = linkedUrl(a, latest.optString("body"), latest.getString("tag_name"));
            if (url != null) return new Remote(url.contains("/refs/tags/") ? null : url, url, null);
        }
        return a.branch == null ? null : publicFile(a, null);
    }

    static String linkedUrl(App app, String body, String tag) {
        String path = app.path;
        String prefix = "https://github.com/InstantAxtion/" + app.repo + "/raw/";
        java.util.regex.Matcher link = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(prefix)
                + "([0-9a-f]{40}|refs/tags/[A-Za-z0-9._-]+)/" + java.util.regex.Pattern.quote(path)
                + "(?=[) >]|$)").matcher(body);
        if (link.find()) {
            String ref = link.group(1);
            if (ref.startsWith("refs/tags/") && !ref.equals("refs/tags/" + tag)) return null;
            return PUBLIC + app.repo + "/" + ref + "/" + path;
        }
        return null;
    }

    private String download(Remote remote, String cachedKey, File file) throws Exception {
        if (remote == null || (remote.key != null && remote.key.equals(cachedKey))) return null;
        // Only send an ETag back to the exact URL that supplied it.
        String prefix = "etag:" + remote.url + "|";
        String validator = remote.key == null && cachedKey.startsWith(prefix) && remote.sha256 == null
                ? cachedKey.substring(prefix.length()) : null;
        String etag;
        try (FileOutputStream out = new FileOutputStream(file)) {
            etag = get(remote.url, BINARY, out, 100 * 1024 * 1024, validator);
        }
        if (etag == null) return null;
        if (remote.sha256 != null) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (FileInputStream input = new FileInputStream(file)) {
                byte[] buffer = new byte[65536];
                int n;
                while ((n = input.read(buffer)) != -1) digest.update(buffer, 0, n);
            }
            if (!remote.sha256.equals(hex(digest.digest())))
                throw new Problem("Release checksum mismatch.");
        }
        if (remote.key != null) return remote.key;
        return etag.isEmpty() ? "" : prefix + etag;
    }

    private String json(String url) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        get(url, "application/vnd.github+json", out, 3 * 1024 * 1024, null);
        return out.toString("UTF-8");
    }

    // Return null for an unchanged response and an empty string when no ETag is available.
    String get(String url, String accept, OutputStream out, int limit, String validator) throws IOException {
        URL target = new URL(url);
        for (int redirect = 0; redirect <= 3; redirect++) {
            String host = target.getHost();
            if (!"https".equals(target.getProtocol()) || target.getUserInfo() != null ||
                    (target.getPort() != -1 && target.getPort() != 443) ||
                    !(host.equals("api.github.com") || host.endsWith(".githubusercontent.com")))
                throw new Problem("Unexpected download destination.");
            HttpsURLConnection c = (HttpsURLConnection) target.openConnection();
            try {
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setRequestProperty("Cache-Control", "no-cache");
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("Accept", accept);
                c.setRequestProperty("User-Agent", "Hunters-Android");
                if (validator != null) c.setRequestProperty("If-None-Match", validator);
                int status = c.getResponseCode();
                if (status == 304 && validator != null) return null;
                if (status >= 301 && status <= 308 && status != 304 && c.getHeaderField("Location") != null) {
                    target = new URL(target, c.getHeaderField("Location"));
                    continue;
                }
                if ((status == 403 || status == 429) && host.equals("api.github.com"))
                    throw new ApiUnavailable(status);
                if (status == 429) throw new Problem("Download temporarily limited. Try again later.");
                if (status == 403) throw new Problem("GitHub denied the public download.");
                if (status == 401 || status == 404) throw new Problem("Public download unavailable. Try again later.");
                if (status != 200) throw new Problem("GitHub returned " + status + ".");
                try (InputStream in = c.getInputStream()) { copy(in, out, limit); }
                String etag = c.getHeaderField("ETag");
                return etag == null ? "" : etag;
            } finally { c.disconnect(); }
        }
        throw new Problem("Too many redirects.");
    }

    static void copy(InputStream in, OutputStream out, int remaining) throws IOException {
        byte[] buffer = new byte[65536];
        int n;
        while ((n = in.read(buffer)) != -1) {
            remaining -= n;
            if (remaining < 0) throw new Problem("File too large.");
            out.write(buffer, 0, n);
        }
    }

    static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) s.append(String.format("%02x", b & 255));
        return s.toString();
    }
}
