# Organize your apps in Hunters Everything App

**Undo covers the Hunters drawer and the contents of both Hunters widgets.** Samsung One UI Home keeps control of its native app drawer, home pages, folders, dock, existing shortcuts and widget placement. Those items stay where you put them.

Android lets Hunters find launchable apps, provide widgets and request pinned shortcuts. It gives ordinary apps no supported way to read, recreate and verify every One UI grid cell, folder, dock position and widget configuration. Accessibility gestures can move items without a reliable way to reverse the moves. Hunters saves the layout locally and lets Android handle each placement you approve. It never drags icons on your behalf or changes your default launcher.

## Install or update

- **Already have Hunters?** Tap **Check updates** or **Check now** and look for **Hunters Everything App**. Starting in 1.7.0, **Update app** lets you choose the GitHub download in your browser.
- **First installation?** [Download the signed Android APK](https://github.com/InstantAxtion/Hunters-Apps/raw/refs/tags/v1.7.0/downloads/Hunters-Everything-App.apk) and review Android’s prompt. No GitHub account is needed. If Play Protect blocks an app, stop and keep protection on.
- Keep your existing data. If Android rejects an update, check the version and signing certificate before proceeding. Uninstalling Hunters or clearing its storage erases local layouts and private copies of screenshots.

Hunters targets Android 15 and supports Android 8.0 and newer with an up-to-date Android System WebView. Widget placement and available space depend on your launcher. The organizer runs on demand, works offline and needs no root, computer, ADB or Samsung account.

## Permissions

**Accessibility** requires no setup. Leave Accessibility settings unchanged. Hunters has no accessibility service.

**Usage access** is optional. The default alphabetical sort needs no extra permission. For frequency sorting, tap **App Organizer → Customize → Most used → Open settings**. Select **Hunters Everything App** in Android's Usage access list, allow access and return to Hunters. You can revoke it in that same Android settings screen. Hunters counts switches into apps over the last seven days of available events. Counts stay in memory. If your device restricts these events, use **Alphabetical**.

The system file picker grants access only to a picture you choose for a reference. The organizer keeps your app list, rules, backups and history on your phone. It does not send these to GitHub. The existing catalog uses the internet for app downloads and manual update checks.

## Try it safely

1. Tap **Built-in apps** at the bottom, then open **App Organizer**. The initial Hunters drawer and widget layout show launchable apps in alphabetical order.
2. For an extra checkpoint, tap **Manage backups → Save named layout** and enter a name such as “Before work folders”. Return to the organizer.
3. In **Customize**, choose **Hunters drawer**, **Home widget** or **Both**. These choices determine what will change. The two tabs in the organizer show the results.
4. Tap **Organize all apps** to refresh the list and open a preview, or **Preview organization** to use the current scan. Neither button commits changes.
5. Review folders, members, individual icons and **View moves**. A number such as #5 is a saved slot on the selected layout. Empty pages are skipped when displaying a grid, without changing locked slot numbers. A number in parentheses gives the order within a folder.
6. Use **Edit categories & exclusions** to correct suggestions. Tap **Apply organization → Apply** only when the preview looks right. **Cancel** stops a pending change before the final database commit. Once saved, use **Undo last organization**.
7. Tap a folder, then tap an app to launch it. You can verify Undo yourself by closing and reopening Hunters, choosing **App Organizer → Undo last organization → Undo**, and comparing the order with your starting layout.

### Put an approved layout on your actual home screen

In **Built-in apps**, tap **Add app icon** under App Organizer for a launcher-sized shortcut. If you used the quick-access widget in an earlier release, you can keep it or remove it from the home screen. To place the organized folders, use the layout preview inside App Organizer.

In Preview, tap **Apply & add to home screen → Apply**. This first saves your changes with Undo available. For a layout you already like, open **App Organizer → Add to home screen**. The screen shows up to 16 positions per page. If your drawer and home layouts differ, select which one you want to use. Review every page, including anything you normally hide from the launcher.

| What you want | What to do |
| --- | --- |
| The complete layout | Tap **Add 4 × 4 grid → Continue**. Confirm placement in an empty area on your home screen. Browse additional pages with the arrows. Tap a folder to open it in Hunters or an app to launch it directly. Icons scale with the space in each cell. |
| A single shortcut | Tap the item in the preview grid, select **Continue**, then confirm in Android. Repeat only for items you want. A folder shortcut opens the named Hunters folder and an individual app shortcut opens that app. |
| A smaller widget | In App Organizer, tap **Home widget → Add home widget** for **Hunters folders**, a 4 × 2 widget with four positions per page. |

If Android does not support direct widget placement, long-press an empty home area, open **Widgets**, find **Hunters Everything App** and drag **Hunters layout** or **Hunters folders** to a free space. Some launchers do not support pinned shortcuts. Android determines the exact position, icon badge and appearance. A folder shortcut opens a Hunters folder. It cannot create a native Samsung folder or move existing One UI icons.

If you already placed a grid, Hunters shows which layout it follows. To switch all large grids, select the other layout and tap **Use this layout on the grid**. You can switch back the same way. Compact widgets always follow the home layout. **Refresh apps** redraws both widget sizes.

**Undo and removal.** Undo restores the saved Hunters layouts, including the contents of linked grids. Canceling the placement prompt leaves any layout you already applied in Hunters. Long-press an added shortcut or widget on your home screen and choose **Remove** to take it off the screen. Undo cannot remove or reposition launcher items. A shortcut to a folder removed by Undo or a rename offers to open the organizer instead. Android can report shortcuts pinned by Hunters, but cannot tell Hunters whether you already have a normal One UI icon for the same app.

### Customize grouping

Hunters recognizes the catalog by package name. Both Drift editions go with entertainment apps, WIMPD with finance apps, Notes with productivity apps and Hunters and App Organizer with utilities. Notes and App Organizer appear as internal shortcuts in the organizer. No separate installation is needed. Tap **Group Hunters apps** in Preview to put them together with other installed Hunters apps. Manual assignments take priority. To regroup previously organized apps, turn off **Preserve folders** and **New apps only** under **Customize**.

Preview lists the number of 4 × 4 grid pages. Only one widget is needed, no matter how many pages are inside it. Folders have category colors and names. Long category names use shorter labels in the widget. Apps without a recognized category line up individually in the next available slots. Locks can leave gaps.

- **Edit apps** lets you search, assign a category, create a custom folder name or keep an individual icon. A new folder needs at least two matching apps. Unknown apps stay separate.
- **Exclude and lock in place** protects the current position. For an app inside a folder, the entire folder stays put. An excluded app remains visible in Hunters.
- **Folders** lets you rename categories or lock a folder and its contents. **Preserve folders** keeps existing Hunters folders in place and allows matching additions. Turn it off to regroup or rename existing folders. Unlock anything you want to move.
- **New apps only** keeps previously processed items in place and includes additions in your next preview. Open the organizer after installing new apps. No background task runs.
- Guesses use app names, package names and Android categories. Review them before applying. By default the organizer arranges folders by color, then individual icons alphabetically. Apps inside each folder are alphabetical. **Most used** sorts folders and individual apps separately by foreground visits, using the total for each folder.

## Restore a layout

| Control | What it restores |
| --- | --- |
| **Undo last organization** | One step back to the previous Hunters layout. The button appears after an organization or a restore and disappears after Undo. |
| **Manage backups → Restore original layout** | The first Hunters layout saved before the first committed change. Later changes keep this copy. |
| **Manage backups → Saved layouts** | Tap a named copy and confirm **Restore**. A restore saves the layout you are leaving for one-step Undo. |

Every saved layout contains both Hunters boards, position gaps, folder names, member order and the record of processed apps. The same slots map to four positions per compact widget page and 16 positions per grid page. The drawer grid adapts to screen width. Organization preferences, grid source, pinned shortcuts, app data, launcher settings and widget placement are separate. Backups and history live in private local storage and persist across app restarts and normal device reboots. There is no cloud sync or transfer to a new phone.

Before applying a change, Hunters writes the previous layout, checks its checksum, decodes it and compares every saved position. The new layout, Undo copy and verification record commit together in SQLite. Hunters checks the selected apps, launcher and display again before committing. It reads the saved layout back afterward. **Verified** in **Manage backups → Layout history** refers to those saved Hunters positions. Android controls rendering on the physical home screen.

- If an operation is interrupted before commit, SQLite keeps the previous layout. Reopen the organizer and review **Layout history**. If the change had already committed, **Undo last organization** is available for an organization or a restore.
- If a required launcher entry is missing or a backup fails verification, Hunters stops the restore. Make the same app entry available again or select another intact layout. Apps installed after the backup appear at the end. A changed launcher activity within an updated app may count as a missing entry.
- The scan is limited to launchable entries Android exposes in the current profile. Work profiles, Secure Folder, disabled apps, private spaces and restricted entries may be absent. Apps hidden solely in launcher settings can appear in Hunters. Check the widget preview before placing it where others may see it.

### Keep pictures of One UI

For visual reference, take screenshots of your One UI pages, open folders, dock or widgets. Use **Manage backups → Add a screenshot**, choose one and name the page. Tap a name under **One UI references** to view the private copy or remove it. These pictures support manual comparison only. They cannot recreate One UI or restore widget settings. Your original screenshots remain under your own Gallery and sync settings.

## Testing

**Version 1.7.0 passed 40 of 40 automated Android tests.** These include 24 organizer tests, six Notes tests, eight quick-access tests and two browser download tests. Android lint reported zero errors and 14 warnings. The browser tests check old APK cache removal, blocked Timer and vault downloads, and explicit web links on simulated Android 13 and 15. They cannot check Google Play Protect’s verdict. Android 8 ignores the request to hide legacy widgets in the system picker. The Notes tests verified private storage in the no-backup directory, reopening, rotation, searching, autosave and confirmed deletion. The widget tests checked both launch targets, launcher shortcut requests, icon sizing at six widget dimensions, refresh after an upgrade, duplicate detection and handling of unsupported launchers without requesting a widget.

A test with 216 sample entries produced 13 color-coded folders and 47 individual icons. The four 4 × 4 grid pages had no gaps or duplicate apps. Undo restored the starting layout after reopening the database. Another test checked the installed package IDs and both private tools.

The release tests use Robolectric with Android 13 and Android 15, native SQLite and Android views. The button test creates sample launchable apps and a widget host, previews a layout, applies it, closes and reopens the activity and uses the Undo button. It compares the serialized layout on both surfaces and the displayed widget labels. Both the compact widget and the 4 × 4 grid return to the saved order. Tests also cover a direct grid request, switching the layout source, grid paging, placement cancellation, manual widget instructions, app and folder shortcut targets, duplicate protection and launchers that cannot pin shortcuts. A deliberately stale widget is refreshed on reopening. The Cancel button was tested before the write started. A second organization exercises **Restore original layout**. Separate tests close and reopen the database, inject cancellations at five checkpoints, interrupt an in-progress write and check corrupted copies, stale previews, missing apps, new installs, locked positions and named restores. Two tests check that canceling a screenshot import leaves no partial picture and that a completed import preserves sample pixel data in private storage.

[Built-in apps](builtins.png) · [Placement](organizer-placement.png) · [Grid](organizer-grid.png) · [Preview](organizer-preview.png) · [Organized drawer](organizer.png) · [Undo result](organizer-undo.png) · [Widget](organizer-widget.png)

The organizer screenshots use sample apps with generic test icons. On a phone Hunters uses installed app icons. These are simulated tests. Physical Samsung placement, manufacturer-specific permission screens and a physical reboot have not been verified. See [build and test instructions](../README.md#build-and-test) for the complete Android Studio project.
