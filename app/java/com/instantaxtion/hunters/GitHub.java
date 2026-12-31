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
    private static final String RAW = "application/vnd.github.raw+json";
    private final String token;

    GitHub(String token) { this.token = token; }

    static class Problem extends IOException {
        Problem(String message) { super(message); }
    }

    static class Remote {
        final String key, url, accept, sha256;
        Remote(String key, String url, String accept, String sha256) {
            this.key = key;
            this.url = url;
            this.accept = accept;
            this.sha256 = sha256;
        }
    }

    Remote latest(App a) throws Exception {
        String repo = API + a.repo;
        // A private-repository 404 is an access error, unlike an empty release list.
        JSONArray releases = new JSONArray(json(repo + "/releases?per_page=20"));
        return resolve(a, releases);
    }

    Remote resolve(App a, JSONArray releases) throws Exception {
        String repo = API + a.repo;
        String path = a.path;
        String name = path.split("[?]")[0];
        name = name.substring(name.lastIndexOf('/') + 1);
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
                        "application/octet-stream", digest.substring(7));
            }
            // Some releases link to committed APKs instead of attaching assets.
            path = linkedPath(a, latest.optString("body"), latest.getString("tag_name"));
        }
        if (a == App.VAULT) return null;
        JSONObject file = new JSONObject(json(repo + "/contents/" + path));
        String sha = file.getString("sha");
        if (!sha.matches("[0-9a-f]{40}")) throw new Problem("Unexpected GitHub file ID.");
        // Pin the download to the immutable blob, even if the branch moves.
        return new Remote(sha, repo + "/git/blobs/" + sha, RAW, null);
    }

    static String linkedPath(App app, String body, String tag) {
        String path = app.path.split("[?]")[0];
        String prefix = "https://github.com/InstantAxtion/" + app.repo + "/raw/";
        java.util.regex.Matcher link = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(prefix)
                + "([0-9a-f]{40}|refs/tags/[A-Za-z0-9._-]+)/" + java.util.regex.Pattern.quote(path)
                + "(?=[) >]|$)").matcher(body);
        if (link.find()) {
            String ref = link.group(1);
            if (ref.startsWith("refs/tags/")) {
                if (!ref.equals("refs/tags/" + tag)) return app.path;
                ref = tag;
            }
            return path + "?ref=" + ref;
        }
        return app.path;
    }

    void download(Remote remote, File file) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            get(remote.url, remote.accept, out, 100 * 1024 * 1024);
        }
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
    }

    private String json(String url) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        get(url, "application/vnd.github+json", out, 3 * 1024 * 1024);
        return out.toString("UTF-8");
    }

    void get(String url, String accept, OutputStream out, int limit) throws IOException {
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
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("Accept", accept);
                c.setRequestProperty("User-Agent", "Hunters-Android");
                if (redirect == 0) c.setRequestProperty("Authorization", "Bearer " + token);
                int status = c.getResponseCode();
                if (status >= 301 && status <= 308 && c.getHeaderField("Location") != null) {
                    target = new URL(target, c.getHeaderField("Location"));
                    continue;
                }
                if (status == 401) throw new Problem("Check your GitHub token.");
                if (status == 403 || status == 404) throw new Problem("Check repository access and published file.");
                if (status != 200) throw new Problem("GitHub returned " + status + ".");
                try (InputStream in = c.getInputStream()) { copy(in, out, limit); }
                return;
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
