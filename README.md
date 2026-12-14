# Day Dial

**A focus timer you can adjust while you work.**

[![Downloads](https://img.shields.io/github/v/release/MySTerY1747/day-dial?label=Download)](https://github.com/MySTerY1747/day-dial/releases/latest)
[![Build](https://github.com/MySTerY1747/day-dial/actions/workflows/build.yml/badge.svg)](https://github.com/MySTerY1747/day-dial/actions/workflows/build.yml)
![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

Start with a rough time in mind. Add or subtract five minutes whenever you need to, keep going into overtime, or finish and save when you’re done. Your journal stays on your device, with no account required.

![Day Dial demo. Pressing +5 at 12 minutes into overtime starts a fresh five-minute countdown.](docs/screenshots/day-dial-hero.gif)

## Downloads

Open the [latest GitHub release](https://github.com/MySTerY1747/day-dial/releases/latest), expand **Assets**, and choose the file for your platform. GitHub’s **Source code** archives are for building the app yourself.

| Platform | What to download |
| --- | --- |
| Windows x64 | Download the `.exe` installer, or the `.msi` if offered, and run it. |
| macOS 13+ on Apple silicon | Open the `.dmg` and drag Day Dial into Applications. |
| Linux x86-64 | On Fedora, install the `.rpm` with `sudo dnf install ./downloaded-file.rpm` (substitute the downloaded filename). On Debian or Ubuntu, use the `.deb`. For a single-file portable build, run `chmod +x Day-Dial-x86_64.AppImage` and open the AppImage. If FUSE is unavailable, run `./Day-Dial-x86_64.AppImage --appimage-extract-and-run` or use the portable `.tar.gz`. |
| Android 8.0+ | Download the `.apk` and open it on your device to install. |

Day Dial also supports **iOS 18.5+** as a source build and **modern browsers** as a web preview. See the commands below for those targets or if your platform’s installer is missing from the release.

## What you can do

- **Adjust focus and breaks as you go.** Start with a preset, then pause, extend, switch phases, or finish and save.
- **See where your time went.** Review focus and break totals by day, week, or month, edit past sessions, and track your daily focus goal.
- **Make it yours.** Choose an analog or digital clock, change the chimes, and use a built-in theme or import your own.
- **Keep your data local.** Export and restore your journal and settings as JSON.

![The Journal in the Nord theme, showing a daily summary and focus and break timeline](docs/screenshots/journal.png)

The Pride theme photographs carry [separate credits and licenses](composeApp/src/commonMain/composeResources/files/pride-photo-credits.txt).

## Build from source

Install **JDK 21**, set `JAVA_HOME` to its installation directory, and clone the repository. Use the Gradle wrapper from the repository root.

```sh
git clone https://github.com/MySTerY1747/day-dial.git
cd day-dial
./gradlew :composeApp:run
```

On Windows, run `.\gradlew.bat :composeApp:run` from PowerShell. To package the app, build on the target OS.

| Target | Command and output |
| --- | --- |
| Windows | Install WiX 3, then run `.\gradlew.bat :composeApp:packageMsi`. The installer is in `composeApp/build/compose/binaries/main/msi/`. |
| macOS | Install Xcode Command Line Tools, then run `./gradlew :composeApp:packageDmg`. The disk image is in `composeApp/build/compose/binaries/main/dmg/`. |
| Linux | Run `./gradlew :composeApp:createDistributable`. The portable app is in `composeApp/build/compose/binaries/main/app/`. For Fedora, install `rpm-build` and run `./gradlew :composeApp:packageRpm`. The installer is under `composeApp/build/compose/binaries/main/rpm/`. On Debian or Ubuntu, install `fakeroot` and run `./gradlew :composeApp:packageDeb` to produce a package in `composeApp/build/compose/binaries/main/deb/`. |
| Android | Install Android SDK Platform 37.0 and Build Tools 36.0.0, set `ANDROID_HOME`, then run `./gradlew :androidApp:assembleDebug`. The APK is in `androidApp/build/outputs/apk/debug/`. |
| iOS | On an Apple silicon Mac, open `iosApp/QuietInterval.xcodeproj` in Xcode, choose the **QuietInterval** scheme, and run it on a simulator. |
| Browser | Run `./gradlew :composeApp:wasmJsBrowserDistribution`. Serve `composeApp/build/dist/wasmJs/productionExecutable/` over localhost or HTTPS. |

On Linux x86-64, run `bash scripts/package-appimage.sh` after `:composeApp:createDistributable` to produce `Day-Dial-x86_64.AppImage` in the repository root.

Day Dial uses Kotlin Multiplatform and Compose Multiplatform. See the [full guide](docs/guide.md) for browser requirements, Android release signing, and the theme format.

Created and maintained by Stefanos Mytilinaios with development assistance from OpenAI Codex. The source code is available under the [MIT license](LICENSE).
