# Hunters Everything App

[Download Hunters Everything App for Android](https://github.com/InstantAxtion/Hunters-Apps/raw/refs/heads/main/downloads/Hunters-Everything-App.apk) · [Releases](https://github.com/InstantAxtion/Hunters-Apps/releases)

![Hunters Everything App, Drift Player and WIMPD icon set](docs/launcher.png)

[Apps](docs/apps-page.png) · [Built-in apps](docs/builtins.png) · [Notes](docs/notes.png)

Install the APK on Android 8 or later with an up-to-date Android System WebView. Open Hunters Everything App, choose an app and tap **Download**. Android may ask you to allow installations from Hunters Everything App. Return to the app and confirm the installation. Drift Player and WIMPD are bundled for offline installation.

## Built-in apps

Tap **Built-in apps** in the bottom bar to open Notes or App Organizer. Both are part of Hunters, work offline and update with Hunters. Tap **Apps** to return to your downloads and check for updates.

Each built-in app has an **Add home screen widget** button. Approve Android’s placement prompt for a resizable widget that opens that app directly. New widgets request a 2 × 2 space. If your launcher needs manual placement, long-press an empty area, select **Widgets → Hunters Everything App** and choose **Notes** or **App Organizer**. The widget displays the app icon with its name when space allows. Note text stays off the home screen.

**Already have a small widget?** Long-press it and drag the resize handles outward. Leave space around it for the larger size. If the launcher still uses the old fixed size, remove only the widget and add it again from **Built-in apps**. Your notes and saved layouts stay in Hunters.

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
| Hunters Everything App | Browse the library, install apps and check for updates. | `Hunters-Everything-App.apk` |

New installs always get the timer-free **Drift Player**. Hunters only checks for [Drift Player Timer updates](docs/timer-updates.png) when the signed timer edition is installed. If both are installed, [each has its own update](docs/both.png). If only the timer edition is installed, its entry replaces Drift Player. Removing it removes its update from Hunters. The timer APK is never bundled.

Account Security is hidden until a manual check downloads and verifies a signed `Hunters-Account-Security-System-Android.apk` from a stable release. The catalog uses an explicit list of packages. Games and unrelated repositories are excluded. Adding another app requires a catalog change.

Swipe left or right on the featured banner to switch apps, or tap its arrows. The banner and catalog cards show each app’s supported platforms. Search by platform name to filter the catalog. Hunters installs Android APKs only. Platform labels are maintained in `app/assets/app.js` as other editions become available.

## Manual updates

Open **Apps** and tap **Check updates** just above the bottom tabs. The button stays visible as you scroll. The header shows your installed Hunters version. Hunters checks public releases for itself and the supported apps, up to three repositories at a time. Checks are manual and require no GitHub account. On earlier releases, tap **Check now** on the home screen or the old Updates tab.

- [When updates are available](docs/updates.png), the banner names the apps. Each affected row moves to the top and shows the installed and new versions. Tap **Update app** on that row to install just that update.
- With multiple updates, tap **Update all apps** to install them one at a time. Confirm each Android prompt. Cancel to stop the queue. Hunters updates itself last and skips uninstalled apps.
- If nothing changes, the app list stays in place. **Up to date** shows when you last checked. **Check incomplete** means a check failed. Look for details on the affected app.

Installed apps follow the updates, with other downloads last. Name and size sorting apply within each group.

Hunters compares the installed Android version code with verified APKs on the device. The bundled releases are Drift Player 2.17 and WIMPD 1.3.4. An older installation can show an update immediately, even offline. A manual check revalidates tagged downloads, verifies changed APKs and shows the results together. Hunters cancels its old scheduled job on upgrade.

Hunters also checks a small public file, `downloads/latest.json`, for a higher release code in case GitHub returns an older list. A newer build must match the declared SHA-256, package and installed signing key. If a new release has just been published, GitHub may briefly serve an older copy. Check again in a few minutes.

If GitHub denies or limits API requests, version 1.0.8 and newer stop using the API for that check and try the public stable APK paths for Hunters, Drift Player and WIMPD. Android package and signing checks still apply. Account Security always requires verified release metadata. If an earlier version cannot check for updates, use the Android download link above to install the new version over it.

An update must have the expected package ID, a compatible signing certificate and a higher Android version code. Never uninstall an app just to work around a failed update. This could erase local data. Existing vault users should back up their data and follow the [vault migration instructions](https://github.com/InstantAxtion/Account-information-saver) before switching signing keys.

## Publish compatible updates

Use a stable GitHub release with the exact APK name above, a GitHub SHA-256 asset digest, and a higher Android version code. Drafts and prereleases are skipped. Hunters Everything App checks the newest published stable release among the 20 most recent releases for each repository. It also understands the Drift repository’s commit links to `DriftPlayer.apk` and `Drift.apk` and WIMPD’s tagged links to `downloads/WIMPD.apk`. Where there is no matching asset or supported release link, it checks the original download branches (Drift Player’s `downloads`, WIMPD’s `main` and Hunters Everything App `main`). Only publish stable APKs at those paths.

Both Drift editions and WIMPD have pinned signing certificates. Hunters Everything App checks its own installed signer. For the vault, use a fresh private signing key following that project's instructions. Only a new stable release asset after the key retirement is eligible. Its first install trusts the public GitHub release and its checksum. Check the new signer independently before installing. Subsequent updates must match the installed signer. Keep releases and APK download paths publicly readable. Never commit signing material.

## Launcher artwork

Hunters uses a violet stack with code brackets, Drift Player a blue wave and play button, and WIMPD a coral calendar. All three share vector artwork in `app/assets/icons.js`. Android themed icons use the masks in `tools/monochrome.js`. Run `python3 tools/render_launcher.py` with Playwright and Chromium to refresh the checked-in Android launcher layers before building. The script also exports the other two apps’ layers and headers under `build/artwork`. Their home screen icons change when each app ships its own signed update.

## Build and test

Open the repository root in Android Studio with JDK 21, Android SDK platform 35 and build tools 35.0.0. Sync the included Gradle wrapper and select the app module. The native organizer, Notes and quick-access widgets are in `app/kotlin`, the installer and update engine are in `app/java`, and the catalog is in `app/assets`. Use a separate test device or emulator for debug builds because their certificate differs from the published APK. Keep the published app and its local backups installed.

The first build needs network access for dependencies and two pinned public APKs. Gradle checks their SHA-256 and caches them in `build/cache`. The release script also verifies their signatures. For command-line builds use Linux, Bash, OpenSSL and curl. Set `ANDROID_HOME` to the SDK directory.

Keep the original `hunters.p12` and `signing.pass` together in a protected directory outside the repository. Set `HUNTERS_SIGNING_DIR` to that directory. Back up both files securely. Losing the key prevents compatible updates. For isolated development, run `./build.sh --dev` to create a separate local test key and build for a test device. Do not distribute test builds.

```sh
./gradlew :app:assembleDebug  # development APK for a test device
./gradlew :app:testDebugUnitTest  # Android 13 and 15 tests. Captures under app/build/notes-previews and app/build/organizer-previews
./build.sh                    # signed output in build/Hunters-Everything-App.apk
tests/updates.sh              # release selection and install queue tests, requires Maven Central once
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
