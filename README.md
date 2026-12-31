# Hunters All in One App

[Download Hunters All in One App for Android](https://github.com/InstantAxtion/Hunters-Apps/raw/refs/heads/main/downloads/Hunters.apk) · [Releases](https://github.com/InstantAxtion/Hunters-Apps/releases)

Install the APK on Android 8 or later with an up-to-date Android System WebView. Open Hunters All in One App, choose an app and tap **Download**. Android may ask you to allow installations from Hunters All in One App. Return to the app and confirm the installation. Drift Player and WIMPD are bundled for offline installation.

| App | What it does | Stable release asset |
| --- | --- | --- |
| Drift Player | Watch videos, listen with the screen off and resume playback. Only the timer-free edition is supported. | `DriftPlayer.apk` |
| WIMPD | Track recurring bills and receive reminders before payments are due. | `WIMPD.apk` |
| Account Security | Store passwords in an encrypted vault and sync accounts. Pending a new signed release. | `Hunters-Account-Security-System-Android.apk` |
| Hunters All in One App | Browse the library, install apps and check for updates. | `Hunters.apk` |

The catalog uses an explicit list of packages. Games and unrelated repositories are excluded. New versions of listed apps are discovered automatically. Adding another app requires a catalog change.

## Automatic updates

Version 1.0.2 and later check public releases without a GitHub account. If you have an earlier version, download the latest APK above and install it over your current version once. It removes the old token from the device. You can revoke any token you previously created for the app in GitHub settings.

Open the app once after installation. Automatic updates are on by default for the manager itself and the other installed apps. Use **Settings → Automatic updates** to turn them off or back on. Allow notifications for Android approval prompts. Use **Updates → Check now** to check immediately on any connection, then tap **Update** to install a newer version.

By default Android schedules checks about every six hours on unmetered networks. Battery settings, force-stopping the app and network availability can delay jobs. Hunters All in One App caches verified new downloads, including the vault when available. Automatic installation is attempted only for apps already installed, including Hunters All in One App itself. Android 12 and later decide when an update can run without interaction, based on installer identity, permissions and target SDK. Otherwise approve the notification or open Updates. First installs require your action.

An update must have the expected package ID, a compatible signing certificate and a higher Android version code. Never uninstall an app just to work around a failed update. This could erase local data. Existing vault users should back up their data and follow the [vault migration instructions](https://github.com/InstantAxtion/Account-information-saver) before switching signing keys.

## Publish compatible updates

Use a stable GitHub release with the exact APK name above, a GitHub SHA-256 asset digest, and a higher Android version code. Drafts and prereleases are skipped. Hunters All in One App checks the newest published stable release among the 20 most recent releases for each repository. It also understands Drift’s commit links to `DriftPlayer.apk` and WIMPD’s tagged links to `downloads/WIMPD.apk`. Where there is no matching asset or supported release link, it checks the original download branches (Drift’s `downloads`, WIMPD’s `main` and Hunters All in One App `main`). Only publish stable APKs at those paths.

Drift Player and WIMPD have pinned signing certificates. Hunters All in One App checks its own installed signer. For the vault, use a fresh private signing key following that project's instructions. Only a new stable release asset after the key retirement is eligible. Its first install trusts the public GitHub release and its checksum. Check the new signer independently before installing. Subsequent updates must match the installed signer. Keep releases and APK download paths publicly readable. Never commit signing material.

## Build and test

Use Linux, JDK 21, Android SDK platform 35 and build tools 35.0.0, Bash, OpenSSL, zip and curl. Set `ANDROID_HOME` to the SDK directory. The build fetches two pinned public Git blobs, checks their SHA-256 and APK signatures and caches them locally.

Keep the original `hunters.p12` and `signing.pass` together in a protected directory outside the repository. Set `HUNTERS_SIGNING_DIR` to that directory. Back up both files securely. Losing the key prevents compatible updates. For isolated development, run `./build.sh --dev` to create a separate local test key and build for a test device. Do not distribute test builds.

```sh
./build.sh                    # signed output in build/Hunters.apk
tests/updates.sh              # stable release selection tests, requires Maven Central once
tests/updates.sh live         # resolve and verify live APKs via public HTTPS
python3 tests/ui.py           # Python Playwright and /usr/bin/chromium
python3 serve.py              # local browser catalog on port 8080 using downloads/Hunters.apk
```

For a Hunters All in One App release, increment versionCode and versionName in app/AndroidManifest.xml and the web fallback version in app/assets/app.js. Build with the original key, check the signer below, then copy build/Hunters.apk to downloads/Hunters.apk. Commit the reviewed source and APK to main and either attach the APK or link to the tagged file from the stable release notes using the exact URL format https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.0.2/downloads/Hunters.apk with the new tag. Run `tests/updates.sh verify-release` to compare the live self-update with the checked-in file. The browser preview tests the catalog and bundled downloads. Background installation runs on Android.

Hunters All in One App signing certificate SHA-256

`f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705`

DM Sans is included under the SIL Open Font License in app/assets/OFL.txt.
