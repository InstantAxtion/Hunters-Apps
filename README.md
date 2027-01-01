# Hunters Everything App

[Download Hunters Everything App for Android](https://github.com/InstantAxtion/Hunters-Apps/raw/refs/heads/main/downloads/Hunters-Everything-App.apk) · [Releases](https://github.com/InstantAxtion/Hunters-Apps/releases)

![Hunters Everything App, Drift Player and WIMPD icon set](docs/launcher.png)

[Apps](docs/apps-page.png) · [Built-in apps](docs/builtins.png) · [Notes](docs/notes.png)

Download the signed APK on Android 8 or later with an up-to-date Android System WebView. No GitHub account is needed. Open the file from Downloads and review Android’s prompt. **If Play Protect blocks an app, stop and leave protection on.** Keep your existing installation and data.

Starting with 1.7.0, Hunters has no package installation permission, installer queue or bundled APKs. You choose each GitHub download and your browser handles the file. Android handles installation. Hunters does not inspect the downloaded file. Verify the source and review any Android warnings before proceeding.

## Built-in apps

Tap **Built-in apps** in the bottom bar to open Notes or App Organizer. Both are part of Hunters, work offline and update with Hunters. Tap **Apps** to return to your downloads and check for updates.

Tap **Add app icon** under Notes or App Organizer and confirm placement. Your launcher controls the icon size, label and any shortcut badge. The shortcut opens the built-in app directly and keeps note text off the home screen.

Existing quick-access widgets remain functional. To replace one, long-press the widget and choose **Remove**, then tap **Add app icon** in Hunters. Removing the widget keeps your notes and saved layouts.

### Notes

**Notes aren’t backed up. Don’t keep anything important here.** They live only in this installation of Hunters. Losing the phone, clearing app data or uninstalling Hunters can mean losing every note. App Organizer’s layout backups do not include notes.

Open **Built-in apps → Notes → + New note**. Titles are optional. Text saves locally as you type. Tap **Done** to finish. Search titles or text from the list and tap an entry to edit it. Deleting a note requires confirmation and cannot be undone. [See the editor](docs/notes-editor.png).

### Organize apps on your phone

In **Built-in apps**, open **App Organizer**. Preview the folders and tap **Apply & add to home screen**. Place a 4 × 4 grid with up to 16 apps and folders per page, or tap a single item to request its own shortcut. Android asks you to confirm placement. For an existing layout, tap **Add to home screen**.

Hunters sorts folders by color and lines up individual icons after them. Unrecognized apps stay loose. Turn on **Group Hunters apps** in Preview to keep Hunters, Notes, App Organizer and supported installed apps in one folder. Leave it off to file each by purpose. The 4 × 4 grid uses a single widget, with arrows for additional pages.

**Undo last organization** restores the preceding Hunters layout and the contents of the linked widgets. Remove added widgets and pinned shortcuts manually by long-pressing them on the home screen. **Manage backups** keeps the first layout and your named copies.

Samsung One UI has no supported interface that lets Hunters verify restoration of its native pages, folders, dock and widgets. Hunters leaves them untouched. No Accessibility service, root access or launcher change is needed.

[Built-in apps](docs/builtins.png) · [Home screen grid](docs/organizer-grid.png) · [Installation, backups, limitations and test results](docs/organizer.md) · [Preview](docs/organizer-preview.png) · [Undo and app drawer](docs/organizer.png)

## App catalog

| App | What it does | Stable release asset |
| --- | --- | --- |
| Drift Player | An external video player for Stremio with picture-in-picture and saved playback progress. Only the timer-free edition is available to download. | `DriftPlayer.apk` |
| Drift Player Timer | Stremio video playback with a repeating timer and check-ins. Updates only for an existing signed installation. | `Drift.apk` |
| WIMPD | Track recurring bills and receive reminders before payments are due. | `WIMPD.apk` |
| Hunters Everything App | Browse apps and check for updates. | `Hunters-Everything-App.apk` |

New installs always get the timer-free **Drift Player**. Hunters only checks for [Drift Player Timer updates](docs/timer-updates.png) when the signed timer edition is installed. If both are installed, [each has its own update](docs/both.png). If only the timer edition is installed, its entry replaces Drift Player. Removing it removes its update from Hunters. The timer APK is never bundled.

Account Security is hidden until a manual check finds a new uploaded `Hunters-Account-Security-System-Android.apk` from a stable release. The catalog uses an explicit list of packages. Games and unrelated repositories are excluded. Adding another app requires a catalog change.

Swipe left or right on the featured banner to switch apps, or tap its arrows. The banner and catalog cards show each app’s supported platforms. Search by platform name to filter the catalog. Downloads are for Android. Platform labels are maintained in `app/assets/app.js` as other editions become available.

## Manual updates

Tap **Check updates** above the bottom tabs on **Apps**. Hunters reads public release metadata for itself and the supported apps. Checks are manual. The latest checked versions are saved locally. On earlier releases the button may say **Check now**.

- Updates move to the top with both versions shown. Tap **Update app** or **Review updates**, then choose the app to open the GitHub download. **Cancel** dismisses the dialog without opening a link.
- For a first download, tap **Download** and confirm your choice. Hunters never queues or installs other apps. Notes and App Organizer still work offline.
- Return to Hunters to see the versions Android reports. **Check incomplete** means a check failed. See the affected row for details. Successful checks leave the app list in place if nothing changed.

Hunters compares dotted Android version names with stable release tags. For example, 2.22 and 2.22.0 are equivalent. For Hunters it also reads the public file `downloads/latest.json` to check for a newer version if the GitHub release redirect is stale. On upgrade, Hunters removes the previous private APK cache and cancels its old scheduled job. Older clients still use Android version codes and verify downloads against the published signature and checksum where available.

Never uninstall an app to work around a failed update. This could erase local data. Existing vault users should back up their data and follow the [vault migration instructions](https://github.com/InstantAxtion/Account-information-saver) before switching signing keys.

## Publish compatible updates

Increase the Android version code and numeric version name together. Publish a stable GitHub release tagged with `v` and that version. Keep the download paths publicly readable and synchronized with the latest stable release. Hunters uses its tagged APK, Drift uses the `downloads` branch and WIMPD uses `main`. The browser destinations come from a fixed list of repositories and paths in the app.

Hunters checks the installed signing certificates of Drift and WIMPD before offering updates. Android verifies signing compatibility during installation. Account Security requires a stable release after the signing key retirement with the expected asset name and GitHub SHA-256 digest. Use a fresh signing key and verify it independently before installation. Never commit signing material.

## Launcher artwork

Hunters uses a violet stack with code brackets, Drift Player a blue wave and play button, and WIMPD a coral calendar. All three share vector artwork in `app/assets/icons.js`. Android themed icons use the masks in `tools/monochrome.js`. Run `python3 tools/render_launcher.py` with Playwright and Chromium to refresh the checked-in Android launcher layers before building. The script also exports the other two apps’ layers and headers under `build/artwork`. Their home screen icons change when each app ships its own signed update.

## Build and test

Open the repository root in Android Studio with JDK 21, Android SDK platform 35 and build tools 35.0.0. Sync the included Gradle wrapper and select the app module. The native organizer, Notes and quick-access widgets are in `app/kotlin`, the release checks are in `app/java`, and the catalog is in `app/assets`. Use a separate test device or emulator for debug builds because their certificate differs from the published APK. Keep the published app and its local backups installed.

The first build needs network access for dependencies. For command-line builds use Linux, Bash, Python 3, OpenSSL and curl. Set `ANDROID_HOME` to the SDK directory.

Before signing, the release script checks the compiled package name, allows only Internet and usage stats permissions, and rejects nested archives and Android packages. It verifies the original signing certificate after signing. The publisher repeats these checks and verifies both download paths against the release checksum. A passing result does not indicate Google Play Protect approval. If a block occurs, keep protection enabled and use the [Play Protect appeal form](https://support.google.com/googleplay/android-developer/contact/protectappeals) for the affected APK.

Keep the original `hunters.p12` and `signing.pass` together in a protected directory outside the repository. Set `HUNTERS_SIGNING_DIR` to that directory. Back up both files securely. Losing the key prevents compatible updates. For isolated development, run `./build.sh --dev` to create a separate local test key and build for a test device. Do not distribute test builds.

```sh
./gradlew :app:assembleDebug  # development APK for a test device
./gradlew :app:testDebugUnitTest  # Android 13 and 15 tests. Captures under app/build/notes-previews and app/build/organizer-previews
python3 tests/test_verify_apk.py  # offline release guard tests against the checked-in downloads
./build.sh                    # signed output in build/Hunters-Everything-App.apk
tests/updates.sh              # metadata and legacy client tests, requires Maven Central once
tests/updates.sh live         # resolve and verify live APKs via public HTTPS
tests/updates.sh verify-release  # compare public fallback files and the published APK
python3 tests/ui.py           # Python Playwright and /usr/bin/chromium
python3 serve.py              # local browser catalog on port 8080 using downloads/Hunters-Everything-App.apk
```

## Release Hunters Everything App

1. Increase `versionCode` and `versionName` in `app/AndroidManifest.xml` and the fallback version in `app/assets/app.js`. Build with the original key and run the tests above.
2. Copy `build/Hunters-Everything-App.apk` to both `downloads/Hunters-Everything-App.apk` and the legacy `downloads/Hunters-All-in-One-App.apk` path. Copy `build/latest.json` to `downloads/latest.json`. Commit the reviewed files and push to main.
3. Write the release highlights without a download link in `build/notes.md`. Run `python3 tools/publish.py build/notes.md` with the GitHub CLI authenticated to preview the release and verify the public APK. Add `--publish` to publish and test the live update paths.
4. Use **Check updates** (formerly **Check now**) on the previous Android version to confirm the upgrade. To retry the public checks independently, run `tests/updates.sh verify-release`.

The release tool puts a link to the exact Git commit first. Older Hunters versions use this URL as the download cache key. Each build gets a different URL. Keep the release tag pointing to that same commit so newer clients can verify the tagged APK against `latest.json`. GitHub may briefly cache a previous release list or branch file.

Hunters Everything App signing certificate SHA-256

`f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705`

DM Sans is included under the SIL Open Font License in app/assets/OFL.txt.
