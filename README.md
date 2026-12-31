# Hunters All in One App

[Download Hunters All in One App for Android](https://github.com/InstantAxtion/Hunters-Apps/raw/refs/heads/main/downloads/Hunters.apk) · [Private releases](https://github.com/InstantAxtion/Hunters-Apps/releases)

Sign in to GitHub with access to this private repository. Install the APK on Android 8 or later with an up-to-date Android System WebView. Open Hunters All in One App, choose an app and tap **Download**. Android may ask you to allow installations from Hunters All in One App. Return to the app and confirm the installation. Drift Player and WIMPD work from the included APKs without a token.

| App | What it does | Stable release asset |
| --- | --- | --- |
| Drift Player | Watch videos, listen with the screen off and resume playback. Only the timer-free edition is supported. | `DriftPlayer.apk` |
| WIMPD | Track recurring bills and receive reminders before payments are due. | `WIMPD.apk` |
| Account Security | Store passwords in an encrypted vault and sync accounts. Pending a new signed release. | `Hunters-Account-Security-System-Android.apk` |
| Hunters All in One App | Browse the library, install apps and check for updates. | `Hunters.apk` |

The catalog uses an explicit list of packages. Games and unrelated repositories are excluded. New versions of listed apps are discovered automatically. Adding another app requires a catalog change.

## Turn on private updates

1. Open **Updates → Connect GitHub**. Choose **Create token** or visit [GitHub’s fine-grained token page](https://github.com/settings/personal-access-tokens/new).
2. Select resource owner **InstantAxtion** and **Only select repositories**. Select **Drift**, **WIMPD**, **Account-information-saver** and **Hunters-Apps**. Give **Contents** read-only access, plus the automatic metadata permission. Use a suitable expiration date.
3. Paste the token into the Android prompt. Keep it out of chat and Git. The app encrypts the token with Android Keystore and uses it only for the GitHub API. Use Settings to replace an expired token or disconnect. Revoke unwanted tokens in GitHub.
4. Allow notifications for approval prompts. Use **Check now** for an immediate check on any connection. Tap **Update** to apply a downloaded version.

By default Android schedules checks about every six hours on unmetered networks. Battery settings, force-stopping the app and network availability can delay jobs. Hunters All in One App caches verified new downloads, including the vault when available. Automatic installation is attempted only for apps already installed, including Hunters All in One App itself. Android 12 and later decide when an update can run without interaction, based on installer identity, permissions and target SDK. Otherwise approve the notification or open Updates. First installs require your action.

An update must have the expected package ID, a compatible signing certificate and a higher Android version code. Never uninstall an app just to work around a failed update. This could erase local data. Existing vault users should back up their data and follow the [vault migration instructions](https://github.com/InstantAxtion/Account-information-saver) before switching signing keys.

## Publish compatible updates

Use a stable GitHub release with the exact APK name above, a GitHub SHA-256 asset digest, and a higher Android version code. Drafts and prereleases are skipped. Hunters All in One App checks the newest published stable release among the 20 most recent releases for each repository. It also understands Drift’s commit links to `DriftPlayer.apk` and WIMPD’s tagged links to `downloads/WIMPD.apk`. Where there is no matching asset or supported release link, it checks the original download branches (Drift’s `downloads`, WIMPD’s `main` and Hunters All in One App `main`). Only publish stable APKs at those paths.

Drift Player and WIMPD have pinned signing certificates. Hunters All in One App checks its own installed signer. For the vault, use a fresh private signing key following that project's instructions. Only a new stable release asset after the key retirement is eligible. Its first install trusts the private GitHub release and its checksum. Check the new signer independently before installing. Subsequent updates must match the installed signer. Keep all four repositories private.

## Build and test

Use Linux, JDK 21, Android SDK platform 35 and build tools 35.0.0, Bash, OpenSSL, zip and an authenticated GitHub CLI with Contents read access. Set `ANDROID_HOME` to the SDK directory. The build fetches two pinned private Git blobs, checks their SHA-256 and APK signatures and caches them locally.

Keep the original `hunters.p12` and `signing.pass` together in a protected directory outside the repository. Set `HUNTERS_SIGNING_DIR` to that directory. Back up both files securely. Losing the key prevents compatible updates. For isolated development, run `./build.sh --dev` to create a separate local test key and build for a test device. Do not distribute test builds.

```sh
./build.sh                    # signed output in build/Hunters.apk
tests/updates.sh              # stable release selection tests, requires Maven Central once
tests/updates.sh live         # resolve and verify live APKs via gh
python3 tests/ui.py           # Python Playwright and /usr/bin/chromium
python3 serve.py              # local browser catalog on port 8080 using downloads/Hunters.apk
```

For a Hunters All in One App release, increment versionCode and versionName in app/AndroidManifest.xml and the web fallback version in app/assets/app.js. Build with the original key, check the signer below, then copy build/Hunters.apk to downloads/Hunters.apk. Commit the reviewed source and APK to main and either attach the APK or link to the tagged file from the stable release notes using the exact URL format https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.0.1/downloads/Hunters.apk with the new tag. Run `tests/updates.sh verify-release` to compare the live self-update with the checked-in file. The browser preview tests the catalog and bundled downloads. Background installation and GitHub token storage run on Android.

Hunters All in One App signing certificate SHA-256

`f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705`

DM Sans is included under the SIL Open Font License in app/assets/OFL.txt.
