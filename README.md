# Quiet Interval

A free focus timer and private journal for desktop, phones and the browser. Quiet Interval follows your system’s light or dark theme. The timer stays front and centre, with optional intention, categories and notes under **Session details**.

The app uses Kotlin Multiplatform and Compose Multiplatform. Each installation keeps its journal locally. The web build uses static files without an application backend.

## Try it

1. **Start focus** immediately uses the remembered starting duration. Change that duration before starting with the buttons beside the time or with **Set duration**.
2. Use **−5 / +5** during focus or a break, even while paused. At 12 minutes of overtime, **+5** gives you five fresh minutes from now. A manual adjustment past zero is silent.
3. **Finish focus** records the block and starts a break. **Finish break** starts another focus block. Both phases can run into overtime while you decide when to finish. **Cancel** stops the cycle.
4. Open **Journal** to see the saved time. A new focus block uses the remembered starting duration, independent of the extension or reduction you made to the previous block.

## Keyboard shortcuts

The macOS menu bar shows the live time and provides start, pause or resume, finish, cancel, and both time adjustments. The shortcuts work from other apps while Quiet Interval is running. Turn them off under **Settings → Keyboard shortcuts**. Windows and Linux have the same key combinations while the app has focus.

| Ctrl + Shift + | Action |
| --- | --- |
| T | Open the timer |
| S | Start focus |
| B | Start a short break |
| L | Start a long break |
| P | Pause or resume |
| F | Finish and continue into the next phase |
| X | Cancel the cycle |
| − | Subtract five minutes |
| = | Add five minutes |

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
- Each phase has a stable ID. Finishing focus persists the completed entry and starts the break in the same write. Notes saved during a break update the existing record. Analytics count only focus, on the local calendar date captured when the block starts. Week starts are Mondays. Journals saved with version 1.0 retain existing entries, active timers and starting durations.
- Desktop uses an atomic local file and a process lock. The default location is under Application Support on macOS, Local AppData on Windows and the XDG data directory on Linux. Mobile uses app-private files. The browser uses local storage and grants one tab exclusive access to the journal. Clearing app data or site storage clears the journal.
- Local alerts depend on OS permission and delivery. Android uses an inexact system alarm in the background, with a foreground check when the app is in use. iOS uses scheduled local notifications. Desktop alerts require the app to be running. Browser alerts use the open page and can be delayed in a backgrounded tab. A closed browser tab delivers no reminder. Compose may fetch a public fallback font when the browser lacks a glyph.

## Tests and CI

```sh
./gradlew :composeApp:desktopTest
```

Shared tests cover phase handoffs, live adjustments, pause and recovery, alert delivery, notes, storage failure, duplicate finish, older journals and reporting. The desktop UI test drives a one-minute block into overtime, adjusts it, finishes focus and break, and reopens the on-disk journal. GitHub Actions is configured to build and package on the three desktop hosts and to build Android, iOS simulator and browser targets.

## Verification for 1.1

- Twelve automated tests passed via `./gradlew :composeApp:desktopTest`. The release build also produced the Mac disk image, Android APK, browser bundle and both arm64 iOS frameworks.
- On macOS, the disk image launched and recovered an older journal. A native harness registered all nine shortcuts and verified their event dispatch through the JNI bridge. Physical key presses with a different foreground app and menu-bar clicks still need a manual smoke check.
- On Android and Chromium, the app exercised live adjustments in both phases, manual overtime, finish-to-next-phase transitions, cancellation, and journal persistence. Light and dark layouts were checked at phone and desktop widths.
- The iOS launcher linked for device and simulator. Runtime checks on iOS, Windows and Linux require their respective hosts.

## License

The app source and its original assets are available under the [MIT license](LICENSE). Third-party libraries and runtimes retain their own terms. The core workflow was inspired by [Session](https://www.stayinsession.com/learn/getting-started-with-session-pomodoro-app).
