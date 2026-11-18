# Quiet Interval

A free focus timer and private journal for desktop, phones and the browser. Set an intention, take a breath and focus. When the timer hits zero, it counts overtime until you finish. Save a reflection, take a break and see where your time went.

The app uses Kotlin Multiplatform and Compose Multiplatform. Each installation keeps its own journal locally. A web deployment serves static files and has no application backend.

## Try it

1. On the Timer screen, enter an intention or leave it blank. Click or tap the duration and set it to **1 minute**.
2. Start focus and skip the optional breathing cue using **Start now**. You can close the main window on macOS while the menu-bar timer keeps running.
3. After zero, the dial displays **Overtime**. Finish the block, then save or skip the reflection.
4. Open **Journal**. The entry and the focus total should agree, including any overtime. Quit and reopen the app to check the saved entry.
5. Try pausing and relaunching. The timer should still be paused with its previous accumulated time.

On macOS, the menu has quick actions for starting an untitled block, pausing or resuming, finishing and taking a break. Quick start from the menu skips the breathing cue. Use the main window to set an intention or change the target. On Linux and Windows, the system tray is available when the desktop environment supports it.

## Build from source

Install a JDK 21 distribution and set `JAVA_HOME` to that JDK. The Gradle wrapper pins Gradle 9.5.1 and verifies its distribution checksum. See [the version catalogue](gradle/libs.versions.toml) for Kotlin 2.4.21, Compose 1.12.2, Android Gradle Plugin 9.1.1 and the dependency versions. The first build downloads the toolchain dependencies.

| Target | Command or setup |
| --- | --- |
| Desktop from source | `./gradlew :composeApp:run` |
| macOS disk image | Install Xcode Command Line Tools, then run `./gradlew :composeApp:packageDmg`. Output is under `composeApp/build/compose/binaries/main/dmg`. |
| Windows installer | Run `gradlew.bat :composeApp:packageMsi` on Windows with the WiX 3 toolset available to JDK 21. Use `gradlew.bat :composeApp:run` to run from source. |
| Linux package | Run `./gradlew :composeApp:packageDeb` on Debian or Ubuntu with `fakeroot` installed. |
| Android | Install Android SDK Platform 37.0 and Build Tools 36.0.0. Point `ANDROID_HOME` at the SDK. Run `./gradlew :androidApp:assembleDebug` and install the APK from `androidApp/build/outputs/apk/debug`. The distributed APK uses debug signing. |
| iOS | On an Apple silicon Mac, install Xcode 26.4 and a compatible iOS simulator runtime. Open `iosApp/QuietInterval.xcodeproj`, select the QuietInterval scheme and run. The Xcode target builds the Kotlin framework through Gradle. Running on a physical device requires signing with your own development team. |
| Browser preview | Run `./gradlew :composeApp:wasmJsBrowserDistribution`. Serve `composeApp/build/dist/wasmJs/productionExecutable` over HTTPS or localhost. Use a browser with WebAssembly GC, WebGL 2 and Web Locks support. |

The packaged macOS app targets Apple silicon and macOS 13 or newer. Android targets API 26 or newer at runtime, with target SDK 36. The iOS app targets iOS 18.5 or newer. Windows and Linux use the host’s 64-bit JVM target. See the [Compose platform compatibility table](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html) for the supported environment ranges.

To try the downloaded browser ZIP, extract it, run the following from the extracted directory, then visit [localhost on port 8080](http://127.0.0.1:8080).

```sh
python3 -m http.server 8080 --bind 127.0.0.1
```

## Timer, storage and alerts

- The shared timer derives elapsed time from saved wall-clock timestamps and completed active time. Sleep and process restarts count towards a running block. Paused time never counts. Large manual clock adjustments can change elapsed time. Backwards changes clamp the current running segment at zero.
- Each focus block has a stable ID. Finishing persists the journal entry and clears that active block in one write. Reflection updates the existing entry. Progress and analytics use the same journal data. A block counts towards the local calendar date captured when it starts. Week starts are Mondays.
- Desktop uses an atomic local file and a process lock. The default location is under Application Support on macOS, Local AppData on Windows and the XDG data directory on Linux. Mobile uses app-private files. The browser uses local storage and grants one tab exclusive access to the journal. Clearing app data or site storage clears the journal.
- Local alerts depend on OS permission and delivery. Android uses an inexact system alarm in the background, with a foreground check when the app is in use. iOS uses scheduled local notifications. Desktop alerts require the app to be running. Browser alerts use the open page and can be delayed in a backgrounded tab. A closed browser tab delivers no reminder. Compose may fetch a public fallback font when the browser lacks a glyph.

## Tests and CI

```sh
./gradlew :composeApp:desktopTest
```

Shared tests exercise pause and recovery, early finish, overtime, deadline replacement, notes, storage failure, duplicate finish and reporting. The desktop UI test drives a one-minute block with a controllable clock and reopens the on-disk journal. GitHub Actions is configured to build and package on the three desktop hosts and to build Android, iOS simulator and browser targets.

## Verification on the development host

- **macOS (Apple silicon)** — Built the disk image, verified the ad-hoc signature, launched the mounted app and checked recovery of an expired block. The desktop Compose test exercises finishing a block and reading the same entry after reopening the on-disk journal. macOS menu-bar clicks and notification delivery still need a manual smoke check.
- **Android** — Installed the debug APK on an Android 37 emulator. Checked pause and process recovery, background overtime with alerts denied, one deadline notification with alerts allowed, and journal preservation across an APK update.
- **Browser (Chromium)** — Checked desktop and mobile-width layouts, pause across reload, a real one-minute deadline with the app page closed, overtime on return, a single saved entry and the second-tab lock.
- **iOS** — Built the Kotlin frameworks and linked the Swift launcher for arm64 device and simulator. The development host has no iOS simulator runtime. Installation and runtime verification are pending.
- **Windows and Linux** — The shared desktop target and CI packaging jobs cover these platforms. Host-specific installers and runtime behaviour still need verification.

## License

The app source and its original assets are available under the [MIT license](LICENSE). Third-party libraries and runtimes retain their own terms. The core workflow was inspired by [Session](https://www.stayinsession.com/learn/getting-started-with-session-pomodoro-app).
