package com.instantaxtion.hunters;

// Only these exact Android packages and files may be installed or updated.
public enum App {
    PLAYER("player", "Drift Player", "app.drift.player.solo", "Drift",
            "DriftPlayer.apk", "downloads", "7685dfd75e9e582b14fae37f57f5f3e78b9573d9",
            "2b8cc65b901347c43f8d2c35f84c78ffa3d7ecc44f9812f3999986624605d44e"),
    // Never bundled or offered for first installs. The two editions share a signer, not a package.
    TIMER("timer", "Drift Player Timer", "app.drift.player", "Drift",
            "Drift.apk", "downloads", null, PLAYER.certificate),
    BILLS("bills", "WIMPD", "com.instantaxtion.wimpd", "WIMPD",
            "downloads/WIMPD.apk", "main", "6a44f337631614b3c1f6e34eebd71ed8a79ac5c8",
            "e87bc88d37921f080e412915d2fffa4c03850e54905c2f0a447f77eac66e2b9d"),
    HUNTERS("hunters", "Hunters Everything App", "com.instantaxtion.hunters", "Hunters-Apps",
            "downloads/Hunters-Everything-App.apk", "main", null, null),
    VAULT("vault", "Account Security", "com.accountvault.app", "Account-information-saver",
            "Hunters-Account-Security-System-Android.apk", null, null, null);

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

    // For organizer grouping only. Updates still require the installed APK signer.
    public static App forPackage(String packageName) {
        for (App a : values()) if (a.pkg.equals(packageName)) return a;
        return null;
    }

    boolean allowsNewInstall() {
        return this != TIMER && this != HUNTERS;
    }

    static boolean isUpdate(long installedCode, long availableCode) {
        return installedCode >= 0 && availableCode > installedCode;
    }

    static App find(String id) {
        for (App a : values()) if (a.id.equals(id)) return a;
        throw new IllegalArgumentException();
    }
}
