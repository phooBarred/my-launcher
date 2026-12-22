# My Launcher 0.4.1

My Launcher is an independent Android launcher based on [Lawnchair 15 Beta 3](https://github.com/LawnchairLauncher/lawnchair/tree/505dbc40e6154c05158b5d0271c45f6a885a411b).
It installs alongside Lawnchair as `com.mylauncher`. The app drawer has horizontal pages, adjustable columns and multiline labels. Drag apps between folders or drag a whole folder to Home to make an independent copy.

**[Download My Launcher 0.4.1 for Android](https://github.com/phooBarred/my-launcher/releases/download/v0.4.1/My-Launcher.apk)** · [Release notes and checksum](https://github.com/phooBarred/my-launcher/releases/tag/v0.4.1)

**Home settings → About** shows the installed version and build, links to this project and its releases, and keeps open-source credits under **Acknowledgements**.

Folder previews show up to nine icons in a 3×3 grid. Two-line labels have more room for whole words.

Tap **⋮** in the drawer search bar to open **Settings** or **Sort**. By default folders appear first A–Z, then apps A–Z. Choose **Custom order** to move apps and folders across pages. Drop on a label to swap positions. **Clean up pages** closes gaps. Switching modes remembers your layout. Apps inside drawer folders always stay alphabetical.

Version 0.4 fixes a crash when copying a whole folder to Home. The launcher now reserves unique IDs for the copy and saves it together with all its shortcuts in one transaction.

Drag one app onto another in the personal app drawer to create a folder. Tap the new title to rename it. Folders and the apps inside update their notification badges as notifications arrive or are dismissed.

Large portrait folders use a four-column panel that stays open at the same size even on a sparse page. Tap the title to rename, the circle for color or **+** to add apps. For the compact layout, turn off **Home settings → Folders → Large folders**.

## Installation

Install the signed APK and open My Launcher. To migrate from Lawnchair, create a fresh backup there first. In My Launcher, use **Home settings → ⋮ → Restore backup → Layout and settings**. This replaces the layout in My Launcher. Keep your original launcher and backup until you have verified your folders, dock and widgets. To switch back, choose your previous Home app in Android settings.

For an existing My Launcher installation, install the new release over it. Keep the existing app installed.

## Build from source

Use JDK 21, Android SDK platform 36.1, Android build tools 36.1.0 and Git. Clone with submodules and build the unsigned APK.

~~~sh
git clone --recurse-submodules https://github.com/phooBarred/my-launcher.git
cd my-launcher
./gradlew :assembleLawnWithQuickstepGithubRelease -PreleaseVersion=0.4.1 -PreleaseCode=11
~~~

See [My Launcher notes](MY-LAUNCHER.md) for the backup format, local tests, signing and updates. Use **Home settings → Updates** to upgrade from 0.3 or later. If you are running 0.1 or 0.2, install 0.4.1 manually.

## Attribution

This is a separate fork. The original [Lawnchair README](README-UPSTREAM.md), [license](LICENSE.txt), source headers and pinned [SystemUI library](https://github.com/LawnchairLauncher/platform_frameworks_libs_systemui/tree/6a11ef767998885838a599331b5485f768b3d725) are retained. Existing upstream automation files are provided for reference. Releases for this fork are built and signed separately.
