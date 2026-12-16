# My Launcher 0.2

My Launcher is an independent Android launcher based on [Lawnchair 15 Beta 3](https://github.com/LawnchairLauncher/lawnchair/tree/505dbc40e6154c05158b5d0271c45f6a885a411b).
It installs alongside Lawnchair as `com.mylauncher`. The app drawer has horizontal pages, adjustable columns and multiline labels. Drag apps between folders or drag a whole folder to Home to make an independent copy.

**[Download My Launcher 0.2 for Android](https://github.com/phooBarred/my-launcher/releases/download/v0.2/My-Launcher.apk)** · [Release notes and checksum](https://github.com/phooBarred/my-launcher/releases/tag/v0.2)

Large portrait folders use a four-column panel that stays open at the same size even on a sparse page. Tap the title to rename, the circle for color or **+** to add apps. For the compact layout, turn off **Home settings → Folders → Large folders**.

## Installation

Install the signed APK and open My Launcher. To migrate from Lawnchair, create a fresh backup there first. In My Launcher, use **Home settings → ⋮ → Restore backup → Layout and settings**. This replaces the layout in My Launcher. Keep your original launcher and backup until you have verified your folders, dock and widgets. To switch back, choose your previous Home app in Android settings.

For an existing My Launcher installation, install the new release over it. Keep the existing app installed.

## Build from source

Use JDK 21, Android SDK platform 36.1, Android build tools 36.1.0 and Git. Clone with submodules and build the unsigned APK.

~~~sh
git clone --recurse-submodules https://github.com/phooBarred/my-launcher.git
cd my-launcher
./gradlew :assembleLawnWithQuickstepGithubRelease -PreleaseVersion=0.2 -PreleaseCode=5
~~~

See [My Launcher notes](MY-LAUNCHER.md) for the backup format, local tests, signing and updates. The built-in updater in this release has no configured feed. Download signed updates from this project's GitHub Releases.

## Attribution

This is a separate fork. The original [Lawnchair README](README-UPSTREAM.md), [license](LICENSE.txt), source headers and pinned [SystemUI library](https://github.com/LawnchairLauncher/platform_frameworks_libs_systemui/tree/6a11ef767998885838a599331b5485f768b3d725) are retained. Existing upstream automation files are provided for reference. Releases for this fork are built and signed separately.
