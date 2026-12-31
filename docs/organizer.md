# Organize your apps in Hunters Everything App

**Undo covers the Hunters drawer and the contents of the Hunters home widget.** Samsung One UI Home keeps control of its native app drawer, home pages, folders, dock, existing shortcuts and widget placement. Those items stay where you put them.

Android lets Hunters find launchable apps and provide a widget. It gives ordinary apps no supported way to read, recreate and verify every One UI grid cell, folder, dock position and widget configuration. Accessibility gestures can move items without a reliable way to reverse the moves. Hunters therefore makes all layout changes inside its own storage. It never drags icons on your behalf or changes your default launcher.

## Install or update

- **Already have Hunters?** Tap **Check now** on the catalog, then **Update app** next to **Hunters Everything App**. Approve Android's update prompt. The organizer is included in version 1.3.0.
- **First installation?** [Download the signed Android APK](https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.3.0/downloads/Hunters-Everything-App.apk) and open it from Downloads. If Android asks, allow your browser or file manager to install apps from this source. Return to the installer and tap **Install**. You can turn off that permission afterward. A GitHub account is unnecessary.
- Keep your existing data. If Android rejects an update, check the version and signing certificate before proceeding. Uninstalling Hunters or clearing its storage erases local layouts and private copies of screenshots.

Hunters targets Android 15 and supports Android 8.0 and newer with an up-to-date Android System WebView. Widget placement and available space depend on your launcher. The organizer runs on demand, works offline and needs no root, computer, ADB or Samsung account.

## Permissions

**Accessibility** requires no setup. Leave Accessibility settings unchanged. Hunters has no accessibility service.

**Usage access** is optional. The default alphabetical sort needs no extra permission. For frequency sorting, tap **Organize → Settings → Most used → Open settings**. Select **Hunters Everything App** in Android's Usage access list, allow access and return to Hunters. You can revoke it in that same Android settings screen. Hunters counts switches into apps over the last seven days of available events. Counts stay in memory. If your device restricts these events, use **Alphabetical**.

The system file picker grants access only to a picture you choose for a reference. The organizer keeps your app list, rules, backups and history on your phone. It does not send these to GitHub. The existing catalog uses the internet for app downloads and manual update checks.

## Try it safely

1. Tap **Organize** at the top of the catalog. The initial Hunters drawer and widget layout show launchable apps in alphabetical order.
2. For an extra checkpoint, tap **Manage backups → Save named layout** and enter a name such as “Before work folders”. Return to the organizer.
3. In **Settings**, choose **Hunters drawer**, **Home widget** or **Both**. These choices determine what will change. The two tabs in the organizer show the results.
4. Tap **Organize all apps** to refresh the list and open a preview, or **Preview organization** to use the current scan. Neither button commits changes.
5. Review folders, members, individual icons and **View moves**. A number such as #5 is a drawer position. The widget lists the page and slot. A number in parentheses gives the order within a folder.
6. Use **Edit categories & exclusions** to correct suggestions. Tap **Apply organization → Apply** only when the preview looks right. **Cancel** stops a pending change before the final database commit. Once saved, use **Undo last organization**.
7. Tap a folder, then tap an app to launch it. You can verify Undo yourself by closing and reopening Hunters, choosing **Organize → Undo last organization → Undo**, and comparing the order with your starting layout.

### Add the optional home widget

Tap **Organize → Home widget → Add home widget** and choose an empty space when Android prompts you. If the launcher requires manual placement, long-press an empty home area, open **Widgets** and look for **Hunters folders** under Hunters Everything App. The widget requests a 4 × 2 area. Use the arrows to browse four positions per page. Tap the heading to return to the organizer.

Undo restores the widget's saved contents. One UI controls where the widget sits, its size, the visible page and when it redraws. To remove it, long-press the widget and choose **Remove**. If a page looks stale, reopen the organizer and tap **Refresh apps**.

### Customize grouping

- **Edit apps** lets you search, assign a category, create a custom folder name or keep an individual icon. A new folder needs at least two matching apps. Unknown apps stay separate.
- **Exclude and lock in place** protects the current position. For an app inside a folder, the entire folder stays put. An excluded app remains visible in Hunters.
- **Folder settings** lets you rename categories or lock a folder and its contents. **Preserve folders** keeps existing Hunters folders in place and allows matching additions. Turn it off to regroup or rename existing folders. Unlock anything you want to move.
- **New apps only** keeps previously processed items in place and includes additions in your next preview. Open the organizer after installing new apps. No background task runs.
- Guesses use app names, package names and Android categories. Review them before applying. Alphabetical order puts folders first. **Most used** orders by foreground visits and uses the total for each folder.

## Restore a layout

| Control | What it restores |
| --- | --- |
| **Undo last organization** | One step back to the previous Hunters layout. The button appears after an organization or a restore and disappears after Undo. |
| **Manage backups → Restore original layout** | The first Hunters layout saved before the first committed change. Later changes keep this copy. |
| **Manage backups → Saved layouts** | Tap a named copy and confirm **Restore**. A restore saves the layout you are leaving for one-step Undo. |

Every saved layout contains both Hunters boards, position gaps, folder names, member order and the record of processed apps. The same slots map to four positions per widget page. The drawer grid adapts to screen width. Organization preferences, app data, launcher settings and widget placement are separate. Backups and history live in private local storage and persist across app restarts and normal device reboots. There is no cloud sync or transfer to a new phone.

Before applying a change, Hunters writes the previous layout, checks its checksum, decodes it and compares every saved position. The new layout, Undo copy and verification record commit together in SQLite. Hunters checks the selected apps, launcher and display again before committing. It reads the saved layout back afterward. **Verified** in **Manage backups → Layout history** refers to those saved Hunters positions. Android controls rendering on the physical home screen.

- If an operation is interrupted before commit, SQLite keeps the previous layout. Reopen the organizer and review **Layout history**. If the change had already committed, **Undo last organization** is available for an organization or a restore.
- If a required launcher entry is missing or a backup fails verification, Hunters stops the restore. Make the same app entry available again or select another intact layout. Apps installed after the backup appear at the end. A changed launcher activity within an updated app may count as a missing entry.
- The scan is limited to launchable entries Android exposes in the current profile. Work profiles, Secure Folder, disabled apps, private spaces and restricted entries may be absent. Apps hidden solely in launcher settings can appear in Hunters. Check the widget preview before placing it where others may see it.

### Keep pictures of One UI

For visual reference, take screenshots of your One UI pages, open folders, dock or widgets. Use **Manage backups → Add a screenshot**, choose one and name the page. Tap a name under **One UI references** to view the private copy or remove it. These pictures support manual comparison only. They cannot recreate One UI or restore widget settings. Your original screenshots remain under your own Gallery and sync settings.

## Testing

**Version 1.3.0 passed 18 of 18 automated organizer tests.** Android lint reported zero errors and eight warnings. The APK passed signature and alignment checks and uses the same signing certificate as version 1.2.2.

The release tests use Robolectric with Android 13 and Android 15, native SQLite and Android views. The button test creates sample launchable apps and a widget host, previews a layout, applies it, closes and reopens the activity and uses the Undo button. It compares the serialized layout on both surfaces and the displayed widget labels. A deliberate stale widget is refreshed on reopening. The Cancel button was tested before the write started. A second organization exercises **Restore original layout**. Separate tests close and reopen the database, inject cancellations at five checkpoints, interrupt an in-progress write and check corrupted copies, stale previews, missing apps, new installs, locked positions and named restores. Two tests check that canceling a screenshot import leaves no partial picture and that a completed import preserves sample pixel data in private storage.

[Preview](organizer-preview.png) · [Organized drawer](organizer.png) · [Undo result](organizer-undo.png) · [Widget](organizer-widget.png)

The screenshots use sample apps with generic test icons. On a phone Hunters uses installed app icons. These are simulated tests. Physical Samsung placement, manufacturer-specific permission screens and a physical reboot have not been verified. See [build and test instructions](../README.md#build-and-test) for the complete Android Studio project.
