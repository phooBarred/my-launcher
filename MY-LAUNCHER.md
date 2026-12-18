# My Launcher

Based on Lawnchair v15.0.0-beta3.0 at commit 505dbc40e6154c05158b5d0271c45f6a885a411b.

## Migration

Create a fresh Lawnchair export before switching launchers. Keep that backup intact.

Install My-Launcher.apk as a separate app. In My Launcher, long press an empty
part of Home, open Home settings and choose Restore backup in the top right
overflow menu. Pick the intact .lawnchairbackup document. Layout and settings
replaces My Launcher's data. Wallpaper is off by default. A missing-app list
appears after restart. Android cannot redeem every widget binding, pinned shortcut
or profile from another installation. Verify Home, dock and drawer before changing
Android Settings > Apps > Default apps > Home app. Return to the previous Home app
there at any time. Neither launcher should be uninstalled to switch between them.

The import retains the Launcher3 shared-preferences filename, the Lawnchair
version-1 ZIP/protobuf format, preferences keys and version-3 Room schema. The
launcher database schema supported by this release is 32. The importer maps supported legacy launcher entries to the launcher activity of app.quietupdates on the owner
profile when installed. It does not install missing packages. Folder moves update
the selected component in a Room transaction without rewriting absent members.
The app uses com.mylauncher for product packages and com.android.launcher3 for
the Android base library and generated R and BuildConfig. The source directories
and upstream class names are kept for upstream merges. Imported themes use the
existing stored mode keys. Lawnfeed, Lawnicons, the icon pack action and the
separate SystemUI icon loader retain their original external package names.
No private backup or private signing material belongs in source control.

## Drawer order and Home copies in 0.4

Folder previews on Home and in the drawer show the first nine icons in a
3×3 grid. Large open folders keep four columns. Two-line labels have more
space to wrap. The upgrade leaves font size, columns and folder names alone.

In the default paged personal drawer, tap ⋮ at the end of the empty search
bar. Settings opens Home settings. Sort offers two choices.

- Alphabetical order shows folders A–Z first, followed by unfiled apps A–Z.
  Renaming a folder can change its position.
- Custom order lets you drag apps and folders among pages. Drop in an empty
  spot to leave a gap, on a label to swap places, or on another app icon to
  group two apps. Hold at a side edge to turn the page. Move a folder to the
  Home target at the top to start copying it to the workspace.

Switching to A–Z keeps the custom layout for later. In Custom order, choose
Clean up pages and confirm to close gaps without changing relative order.
The same Custom order switch is in Home settings > App drawer under Grid.
Apps inside drawer folders always sort by name. Home copies are independent.
Search results, automatic categories, work and private profiles are excluded
from custom placement. With vertical scrolling, manual folder order is still
available in App drawer folders by turning off Sort folders A–Z.

Copying a folder from the drawer to Home reserves unique IDs for the folder
and its members before any row is written. Inserts share one transaction.
Moving a copy already on Home keeps its existing IDs. The upgrade preserves
existing Home copies, including earlier copies that might be incomplete.
It never tries to guess which shortcuts to restore or remove.

To run the order and ID regressions from the project root with JDK 21, use

~~~sh
javac --release 17 -d build/checks src/com/android/launcher3/model/ItemIdSequence.java verification/ItemIdSequenceTest.java lawnchair/src/com/mylauncher/DrawerOrder.java verification/DrawerOrderTest.java
java -cp build/checks com.mylauncher.DrawerOrderTest
java -cp build/checks com.android.launcher3.model.ItemIdSequenceTest
~~~

After building the release, also compile and run the preview geometry check.

~~~sh
classes=build/intermediates/javac/lawnWithQuickstepGithubRelease/compileLawnWithQuickstepGithubReleaseJavaWithJavac/classes
javac -cp "$classes" -d build/checks verification/FolderPreviewTest.java
java -cp "$classes:build/checks" com.android.launcher3.folder.FolderPreviewTest
~~~

The UI regression uses English UI Automator XML from a synthetic 960 × 2142
Pixel display at 360 dpi. Run `python verification/check_home_copy.py <capture-directory>`.
Capture Home and drawer on 0.3 (caimanHome03, caimanDrawer03), then upgrade and
capture caimanHome04. Use the 18-app Test pages folder from the panel fixture.
Capture the drawer before each drop (drawerfirstLeft04, drawerupperRight04).
Copy to the first column above the bottom row (firstLeft04), move that copy
aside (freeLeft04), then copy to the upper right (upperRight04) and move the
second copy to the first position (movedLeft04). Restart (restartMove04).
Capture both pages of each folder using directFolder04, movedFolder04 and
original04 with P1 and P2 suffixes, and the drawer as drawerAfter04. Keep
all test captures outside Git.

For `python verification/check_custom_drawer.py <capture-directory>`, rename
the original Test pages to Archive, then choose Custom order (custom9).
Swap Archive with Gemini (folder9), then Gemini with the Communication app
via its label (swap9). Restart (afterSwap9) and switch to alphabetical order
(backAlpha9) and back (backCustom9). Swap Archive with Test 53 on the second
page (afterCross9), then move it to the last cell of the third page
(page3cross9). Capture page two (gapCross9), confirm Clean up pages and
capture pages two and three (clean9 and cleanEnd9). Return to alphabetical
order (alphaAfterClean9). Use the same XML naming as above.

## Creating a folder in the app drawer

Starting with 0.3, long press one app in the default personal drawer, then
move it over a second app. A ring and the text “Create folder with …”
identify the target. Release there to make a folder, then tap its title to
rename it. New folders start with “New folder”, “New folder 2” and so on.
Drop on a folder to add to it, or drag toward the top to take an app to Home.
The automatic category layout, search results and work or private profiles
are excluded from manual folder creation.

App labels inside drawer folders follow the same locale-aware alphabetical
order as the app drawer. This is a display rule. It preserves saved member
ranks, custom folder order and manually arranged Home folders. If the
drawer also shows filed apps as individual icons, drag from inside a folder
to move an app that already belongs to it. This avoids duplicate membership.

The badge on the folder counts active notifications across its apps.
The badges inside the folder identify which app has a notification. The
Android notification listener must have access for this feature.

The emulator test in verification/check_drawer_pair.py checks English UI
Automator captures. The fixture starts with an unsorted Other utilities
folder and unfiled Amazon Alexa and Badge Test icons (pairInitial). Drag
Amazon Alexa onto Badge Test (pairOpen), then close the folder (pairClosed).
Reopen and capture one active notification (withBadge), dismiss it
(withoutBadge), then post it again (badgeLive). Close and reopen (afterLive).
Restart and capture Other utilities (orderOtherutilities). Drop Camera/Pics/Video
onto the new folder and reopen it (orderNewfolder). Capture the drawer before
dragging Google (beforeInvalid), after dropping in the gap below Gemini
(afterGap), and after cancelling over Gemini (afterCancel). Swipe to page two
(page2Before) and drag Test 55 onto Test 59 (page2Grouped). Use an .xml
extension for each capture and run
`python verification/check_drawer_pair.py <capture-directory>`.

## Using the drawer

Open Home settings > App drawer. Swipe between pages is on by default. The
dots show the current page. The drawer keeps the imported column count and
limits the number of rows to what fits. For the Galaxy layout choose five
columns and enable Use multiple lines. To keep wider labels choose four.
A minimum row height makes room for icons and text even with a low saved value.
Long names can still end in an ellipsis at larger text sizes.

Long press an app and drop it over a highlighted drawer folder. From inside a
folder, drag the app onto another folder or to Take out of folder in the top
right. Drag toward Home at the top left to put an app on the workspace.
To copy a whole folder, long press the drawer folder itself, drag it to an
empty spot on Home and release. Pause at the edge to change Home pages.
The copy contains the folder’s installed apps at drop time. Changes to that
copy and to the original drawer folder are independent.

## Large folders in 0.2

Large folders is on by default for portrait phones. The title is above a
four-column panel. Apps start at the upper left and the panel stays the
same size on sparse pages. Swipe on the panel to change pages. Rows adapt
to the available height and the size of the icons and text. Landscape,
tablets and very short windows use the compact folder layout. To use the
original row and column preferences in portrait, turn off Large folders in
Home settings > Folders. Those saved values are unchanged.

Tap the title to rename, the circle to choose a color, or + to select apps.
The picker lists visible apps from the owner profile. In the drawer, the
picker leaves out apps already filed in another folder. Drag an app to
move it between folders. On Home, adding an app creates a shortcut in
that independent copy. A locked Home layout disables the add action.

The portrait layout check in verification/check_folder_layout.py reads four
local UI Automator hierarchy captures. The English Pixel 9 Pro test layout
uses Music with YT Music and YouTube (newMusic.xml), Other utilities with
Camera, Chrome, Calendar, Clock, Drive, Maps, Contacts, Photos, Files and
Settings (newPanel.xml) and a folder with sample labels Test 11 through
Test 28 (newMany.xml and newMore.xml for the first and second pages).
Run `python verification/check_folder_layout.py <capture-directory>` at
normal system font size. The script checks the actions, the first cell,
the four-by-four grid and the second page. Keep captures outside Git.

## Check a backup locally

With Python 3.11 or later and SQLite deserialization support, run
`python verification/check_layout.py "<path to a trusted .lawnchairbackup>"`.
The check opens the ZIP read-only, checks the database schemas, checksums,
integrity, foreign keys and folder membership format, and prints counts only.
It cannot confirm that the listed apps are installed on a particular phone.

## Verification

The release uses Android API 26 or later. The build produces an unsigned universal APK. For the local updater checks, run these commands from the project root.

~~~sh
javac --release 17 -d build/checks lawnchair/src/com/mylauncher/ReleaseChecks.java verification/ReleaseChecksTest.java
java -cp build/checks ReleaseChecksTest
~~~

## Signing a separate build

The included PowerShell script is for a Windows release environment. Pass explicit private key and output directories. It expects a PKCS12 keystore named release.p12, alias my-launcher, a current-user DPAPI password file named release.dpapi, and a strictly increasing release code. The script checks the certificate fingerprint for this project. For a separate distribution, generate a new key and use your own certificate fingerprint and application ID. Keep all credentials and key material outside the repository.

## Update feed

My Launcher 0.3 and later check the following address when the user taps Check for updates
in Settings > Updates. No polling job runs in the background.

<https://github.com/phooBarred/my-launcher/releases/latest/download/update.json>

Builds up through 0.2 require one manual upgrade to enable the feed.
Use the same application ID and signing key for all updates. The script can
generate update.json when passed the exact versioned HTTPS URL via -ApkUrl.
Use -UpdateFeed to change the discovery URL. Leave the feed empty for an
independent distribution with no release host. The script never uploads.

Publish the matching APK and metadata together as a draft release. Check
the uploaded sizes and SHA-256 digests first, then publish as latest. If
an upload fails, retry the draft instead of replacing a previous release.
A typical release uses two assets and about 32 MB. This is within the
[GitHub release limits](https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases)
of 1,000 assets per release, each under 2 GiB, with no total release size
or bandwidth cap. Keep the previous release available for recovery.
The JSON fields are

* package — com.mylauncher
* versionCode — positive integer, strictly higher than the installed code
* versionName — exact APK version string
* minSdk — minimum Android API integer
* notes — plain text release notes
* url — HTTPS URL of the single APK
* sha256 — 64 hexadecimal digits of the signed APK

The metadata limit is 64 KiB and the APK limit is 256 MiB. HTTPS is required
after redirects. The archive package, version, SDK, digest and current signing
certificate are checked before installation. The Android installer enforces
APK signing and asks for confirmation. If Android requests permission for this
source, grant it only if permitted, then return and tap Install again. An
administrator restriction cannot be overridden by the launcher.

References include [Android app signing](https://developer.android.com/studio/publish/app-signing),
[Android package installation permissions](https://developer.android.com/reference/android/content/pm/PackageManager#canRequestPackageInstalls()),
[OWASP Top 10](https://owasp.org/Top10/) and the
[OWASP mobile application guidance](https://cheatsheetseries.owasp.org/cheatsheets/Mobile_Application_Security_Cheat_Sheet.html).
