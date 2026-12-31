package com.instantaxtion.hunters;

// Only these exact Android packages and files may be installed or updated.
enum App {
    PLAYER("player", "Drift Player", "app.drift.player.solo", "Drift",
            "DriftPlayer.apk", "downloads", "3314f57fedbe676fda7af4d73f1bba43b5b2e77c",
            "2b8cc65b901347c43f8d2c35f84c78ffa3d7ecc44f9812f3999986624605d44e"),
    BILLS("bills", "WIMPD", "com.instantaxtion.wimpd", "WIMPD",
            "downloads/WIMPD.apk", "main", "41fee65fbb677e3e78a847327d17e536c1a1b700",
            "e87bc88d37921f080e412915d2fffa4c03850e54905c2f0a447f77eac66e2b9d"),
    VAULT("vault", "Account Security", "com.accountvault.app", "Account-information-saver",
            "Hunters-Account-Security-System-Android.apk", null, null, null),
    HUNTERS("hunters", "Hunters All in One App", "com.instantaxtion.hunters", "Hunters-Apps",
            "downloads/Hunters-All-in-One-App.apk", "main", null, null);

    final String id, label, pkg, repo, path, branch, bundledBlob, certificate;

    App(String id, String label, String pkg, String repo, String path, String branch, String blob, String certificate) {
        this.id = id;
        this.label = label;
        this.pkg = pkg;
        this.repo = repo;
        this.path = path;
        this.branch = branch;
        this.bundledBlob = blob;
        this.certificate = certificate;
    }

    static boolean isUpdate(long installedCode, long availableCode) {
        return installedCode >= 0 && availableCode > installedCode;
    }

    static App find(String id) {
        for (App a : values()) if (a.id.equals(id)) return a;
        throw new IllegalArgumentException();
    }
}
