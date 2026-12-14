# Day Dial

A free focus timer and private journal for desktop, phones and the browser. Day Dial follows your system’s light or dark theme. The timer stays front and centre, with optional intention, categories and notes under **Session details**.

The app uses Kotlin Multiplatform and Compose Multiplatform. Each installation keeps its journal locally. The web build uses static files without an application backend.

## Try it

1. **Start focus** uses the remembered starting duration. The defaults are 25 minutes for focus, 5 for a short break, and 20 for a long break. Before starting, drag the minute hand on the analog clock, use the buttons beside the time, or choose **Set duration**.
2. Use **−5 / +5** during focus or a break, even while paused. At 12 minutes of overtime, **+5** gives you five fresh minutes from now. A manual adjustment past zero is silent.
3. Choose **Break**, **Long break**, or **Focus** to save the active block and start the named phase. **Finish & save** records the block and stops the timer. **Pause** freezes the clock until you choose **Resume**. **Discard** stops the timer and drops the current block. Both focus and breaks can run into overtime. Switching after the fourth focus block in a cycle starts a long break. Stopping the timer ends the cycle, and starting a phase on a new local day resets the count.
4. Open **Journal** for a daily timeline or agenda, weekday bars, and a monthly calendar. Select a day to open its activity. Day compares with the same weekday last week. Week shows your four-week average and **Best hours**, ranked by median uninterrupted stretch in the 28 days through that week. Use the category filter to compare types of work. An hour needs focus on at least two days to qualify.
5. In **Journal**, choose **Edit** to change recorded start and end times. Use **Add** next to the Journal views to log a past focus session. In the Home timeline, drag a completed interval to move it or drag an edge to resize it. With a mouse, the cursor shows which action will happen. Drag adjustments use one-minute increments and past times must be free of overlapping entries.
6. Under **Settings → Focus goal**, set hours and minutes and choose **Every day**, **Weekdays**, or **Custom** days. Home and today's Journal show progress and the current streak. The current goal is applied to your saved history. Days outside the schedule are skipped, and an unfinished goal for today can be met until local midnight.

Choose **Analog** or **Digital** under **Settings → Appearance**. Analog is the default and includes an exact readout beneath the hands. Enable **Show second hand** to add the second hand. Turn off **Today overview** for the timer-only layout. **Phase animations** controls the brief visual cue when a phase begins.

Under **Settings → Appearance → Theme**, choose System, Nord, GTK-Adwaita, macOS Liquid Glass, Frutiger Aero, or Pride. System uses Day Dial's default palettes and follows the OS. Nord is dark, and the other bundled palettes are light. Liquid Glass, Frutiger Aero, and Pride use cross-platform Compose effects. Design references include the [Nord palette](https://www.nordtheme.com/docs/colors-and-palettes/), [GNOME's Adwaita guidelines](https://developer.gnome.org/hig/guidelines/ui-styling.html), and [Apple's materials guidelines](https://developer.apple.com/design/human-interface-guidelines/materials).

**Import theme** reads a UTF-8 JSON file up to 8 KiB. A successful import selects the theme. Day Dial keeps up to 24 imports and rejects duplicate names, including bundled theme names, regardless of case. **Remove** deletes an import and selects System if it was active. Backups include your imports and selection.

Start with the [Tidepool example](../examples/day-dial-theme-tidepool.json). Set `version` to `1`, a trimmed `name` of 1–40 characters, and `base` to `"light"` or `"dark"`. Include one or more overrides in `colors`. Each value is an opaque `#RRGGBB` color. Omitted tokens inherit the base palette. Theme definitions accept these tokens:

- `primary`, `onPrimary`, `primaryContainer`, `onPrimaryContainer` for focus and selected controls.
- `secondary`, `secondaryContainer` for overtime, and `tertiary`, `tertiaryContainer` for breaks.
- `background`, `surface`, `onSurface`, `surfaceVariant`, `onSurfaceVariant`, `surfaceContainer`, `surfaceContainerHigh`, `outline`, `outlineVariant`, and `error` for surfaces, text, borders, and errors.

Add an optional `components` object to style the actual controls. All its fields are optional.

| Fields | Values |
| --- | --- |
| `panelRadius`, `controlRadius`, `chipRadius` | Whole dp values of 0–36, 0–28, and 0–24 respectively. Omit `chipRadius` for capsules. |
| `panelBorder` | 0–3 dp. |
| `panelFinish`, `buttonFinish`, `dialFinish` | `standard`, `matte`, `raised`, `glass`, or `glossy`. Primary actions and timer adjustment buttons use `buttonFinish`. |
| `dialMarks`, `showDialNumerals` | `ticks`, `indices`, or `dots`, and a separate boolean for the four dial numerals. |
| `progressHeight`, `progressSegments` | Height of 3–14 dp and 1–12 segments. |

Use `components.interfaceStyle` for per-component overrides. The Tidepool example configures both Home side panels and the primary button.

| Section | Options |
| --- | --- |
| `typography` | Global `font` and role overrides for `heading`, `panelTitle`, `body`, `caption`, `button`, `chip`, and `timerReadout`. |
| `navigation` | `railWidth` (148–248 dp), `gap` (2–14 dp), `itemHeight` (43–76 dp), `iconSize` (14–28 dp), `layout` (`leading`, `centered`, `tiles`), `selection` (`fill`, `bar`, `outline`), `label`, `selectedLabel`, and `control`. On narrow screens the rail becomes a top navigation row. |
| `overview` | `header` (`inline` or `stacked`), `totals` (`columns`, `rows`, or `tiles`), `gap` (4–18 dp), `title`, `totalLabel`, `duration`, `timelineLabel`, `trackWidth` (5–32 dp), `roundTrack`, `guides` (`grid`, `ticks`, or `none`), `markerSize` (4–12 dp), `tileFinish`, `action`, and `actionLabel`. |
| `primary`, `secondary`, `chip`, `timerAdjust` | Independent settings for the shared controls. |

A type override can set `font` (`system`, `sans`, `serif`, or `mono`), `size` in sp, `weight` (100–900 in steps of 100), and `tracking` (−1 to 2 sp). Supported sizes are 10–40 sp, with navigation limited to 18 sp and digital timer text accepting 24–112 sp. Components may fit text to their available space. Font families use the platform's local defaults.

A control override can set `radius` (0–32 dp), `label`, and optional `normal`, `selected`, `hovered`, `focused`, `pressed`, and `disabled` paints. Each paint accepts `fill`, `ink`, and `outline` in `#RRGGBB`. Enabled states layer in that order from normal to pressed. The disabled state uses its own paint. Pair fills and text colors for contrast.

Older themes still use their original component defaults. Experimental component fields are optional extensions to version 1. Older builds can read journals and backups with these fields, using the older appearance for those themes.

Pair accent and container colors for readable phase labels. Test your overrides in the timer and journal before sharing the file.

Under **Settings → Focus presets**, save a name and starting durations for focus and both breaks. Pick **Presets** on the idle timer to load those durations. Changing the timer afterwards keeps the saved preset available for next time.

Under **Settings → Chimes**, choose a sound and volume separately for focus and breaks. Use **Preview** to hear each choice, then select **Save chimes**. Set either volume to zero to mute that phase, or turn off **Alert sound** to mute both.

Home defaults to a vertical timeline showing the last four hours. It grows on wide windows. Under **Settings → Timelines**, you can switch Home to horizontal and set separate time ranges for Home and Journal. The Journal's horizontal day timeline shows a full day by default. For a shorter range, use **Earlier** and **Later** to move through that day.

Under **Settings → Backup**, **Export backup** saves a single JSON file with your completed focus and break sessions, notes, categories, presets and preferences. Keep the file somewhere private. Choose **Restore backup** on any Day Dial installation and select the file. Day Dial validates it and shows the session count before you confirm. Restoring replaces the local journal and settings and stops any active timer. Finish and save an active session before exporting if you want it included. Backups can be up to 64 MiB.

## Keyboard shortcuts

The macOS menu bar dial starts full and drains counterclockwise to 12 o’clock. The timer text shows seconds during a running countdown. Paused timers, overtime, and today's idle focus total use hours and minutes. Turn off **Timer text** under **Settings → Menu bar** for a dial-only display during active phases. The menu provides start, pause or resume, switch, finish, discard, and both time adjustments. Shortcuts work from other apps while Day Dial is running on macOS. Turn them off under **Settings → Keyboard shortcuts**. Windows and Linux have the same key combinations while the app has focus.

| Ctrl + Shift + | Action |
| --- | --- |
| T | Open the timer |
| S | Start focus |
| B | Start a short break |
| L | Start a long break |
| P | Pause or resume |
| N | Save and switch to the next phase |
| F | Finish and save the current phase |
| X | Discard the current phase |
| − | Subtract five minutes |
| = | Add five minutes |

## Build from source

Install a JDK 21 distribution and set `JAVA_HOME` to that JDK. Use a current JDK 21 security release for desktop packaging, since the app bundles its runtime. The Gradle wrapper pins Gradle 9.9.2 and verifies its distribution checksum. See [the version catalogue](../gradle/libs.versions.toml) for Kotlin 2.4.21, Compose 1.12.2, Android Gradle Plugin 9.1.1 and the dependency versions. The first build downloads the toolchain dependencies.

| Target | Command or setup |
| --- | --- |
| Desktop from source | `./gradlew :composeApp:run` |
| macOS disk image | Install Xcode Command Line Tools, then run `./gradlew :composeApp:packageDmg`. Output is under `composeApp/build/compose/binaries/main/dmg`. |
| Windows installer | Run `gradlew.bat :composeApp:packageMsi` on Windows with the WiX 3 toolset available to JDK 21. Use `gradlew.bat :composeApp:run` to run from source. |
| Linux package | Run `./gradlew :composeApp:packageDeb` on Debian or Ubuntu with `fakeroot` installed. On Fedora, install `rpm-build` and run `./gradlew :composeApp:packageRpm`. |
| Linux AppImage (x86-64) | Run `./gradlew :composeApp:createDistributable`, then `bash scripts/package-appimage.sh` from the repository root. The output is `Day-Dial-x86_64.AppImage` in the repository root. |
| Android | Install Android SDK Platform 37.0 and Build Tools 36.0.0. Point `ANDROID_HOME` at the SDK. Run `./gradlew :androidApp:assembleDebug` for a debug preview. For public distribution, build with `./gradlew :androidApp:assembleRelease` and sign the release APK with your release key. |
| iOS | On an Apple silicon Mac, install Xcode 26.4 and a compatible iOS simulator runtime. Open `iosApp/QuietInterval.xcodeproj`, select the QuietInterval scheme and run. The Xcode target builds the Kotlin framework through Gradle. Running on a physical device requires signing with your own development team. |
| Browser preview | Run `./gradlew :composeApp:wasmJsBrowserDistribution`. Serve `composeApp/build/dist/wasmJs/productionExecutable` over HTTPS or localhost. Use a browser with WebAssembly GC, WebGL 2 and Web Locks support. |

The packaged macOS app targets Apple silicon and macOS 13 or newer. Android targets API 26 or newer at runtime, with target SDK 36. The iOS app targets iOS 18.5 or newer. Windows and Linux use the host’s 64-bit JVM target. See the [Compose platform compatibility table](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html) for the supported environment ranges.

For a downloaded AppImage, run `chmod +x Day-Dial-x86_64.AppImage`, then `./Day-Dial-x86_64.AppImage`. If FUSE is unavailable, use `./Day-Dial-x86_64.AppImage --appimage-extract-and-run`. GitHub Actions includes the AppImage in the **Day-Dial-Linux** artifact.

Android upgrades require the same signing key. Export a Day Dial backup before switching from a debug preview to a release signed with a different key.

To try the downloaded browser ZIP, extract it, run the following from the extracted directory, then visit [localhost on port 8080](http://127.0.0.1:8080).

```sh
python3 -m http.server 8080 --bind 127.0.0.1
```

## Timer, storage and alerts

- The shared timer derives elapsed time from saved wall-clock timestamps and completed active time. Sleep and process restarts count towards a running block. Paused time never counts. Large manual clock adjustments can change elapsed time. Backwards changes clamp the current running segment at zero.
- Each phase has a stable ID. Both finishing and switching save the phase and update the active timer in the same write. The journal counts finished phases and shows the current phase as in progress. Discarding drops the unfinished phase. New records capture actual running segments so pauses appear as gaps and each local day receives its own elapsed time. Week starts are Mondays.
- Day Dial keeps the existing Quiet Interval storage locations and app IDs. Older focus entries preserve their saved totals and local start day. Their timelines use the outer session window because older versions did not record individual pause times. Break history begins with Day Dial 1.2.0.
- Desktop uses an atomic local file and a process lock. The default location is under Application Support on macOS, Local AppData on Windows and the XDG data directory on Linux. Mobile uses app-private files. The browser uses local storage and grants one tab exclusive access to the journal. Clearing app data or site storage clears the journal.
- Local alerts depend on OS permission and delivery. Android uses an inexact system alarm in the background, with a foreground check when the app is in use. It reschedules a future deadline when Android delivers the boot-completed event. Android and iOS play deadline chimes through their notification systems. Desktop alerts require the app to be running. On macOS, the app plays chimes independently of Notification Center banners. Browser alerts use the open page and can be delayed in a backgrounded tab. A closed browser tab delivers no reminder. Compose may fetch a public fallback font when the browser lacks a glyph.

## Code map

- `composeApp/src/commonMain` contains the shared Compose screens and domain code. `App.kt` owns navigation state and the screen layout. `AppNavigation.kt` draws the rail and top navigation, and `UiComponents.kt` contains shared controls and prompts.
- `FocusController` owns journal mutations on the platform UI thread. Each successful write commits the active timer and history together before publishing the new snapshot. The clock flow drives the display separately, so a display tick usually requires no write.
- `Reports.kt` and `FocusGoal.kt` compute calendar totals from snapshots. Recorded segments are authoritative for new entries. The start day and stored total remain authoritative for entries without segments.
- `JsonFiles` is the shared file-picker contract for backups and theme imports. Each platform caps input reads and the shared parsers validate each format. Platform source sets also supply journal storage, deadline alerts, and the app entry points. Shared test scenarios live in `composeApp/src/commonTest` and run with the desktop suite.

## Tests and CI

```sh
./gradlew :composeApp:desktopTest
```

Shared tests cover phase handoffs, live adjustments, pause and recovery, chime delivery, notes, storage failure, overlap validation, older journals and reporting across midnight and daylight-saving changes. Desktop UI tests cover presets, filtering Best hours, the menu bar text setting, separate chime previews and volumes, and the timer and Journal workflows. GitHub Actions is configured to build and package on the three desktop hosts and to build Android, iOS simulator and browser targets.

For 1.7.0, all 51 desktop tests passed. The macOS disk image passed signature verification and launched with an existing journal. Native macOS probes checked the rendered menu bar dial and confirmed both deadline sounds played once. Chromium checks covered preset persistence, category filtering and chime playback at 320 px. Android verified a 320 dp upgrade and system chime playback in the background, including a volume change and a silent deadline. Both iOS builds linked successfully. Runtime checks for iOS, Windows and Linux are pending.

## License

The app source and its original assets are available under the [MIT license](../LICENSE). Third-party libraries and runtimes retain their own terms. The core workflow was inspired by [Session](https://www.stayinsession.com/learn/getting-started-with-session-pomodoro-app).

The photos in the Pride theme have separate Creative Commons licenses. See the bundled [photo credits](../composeApp/src/commonMain/composeResources/files/pride-photo-credits.txt).
