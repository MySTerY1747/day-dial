# Build a free, open-source focus timer

Build an original focus app inspired by [Session’s core workflow](https://www.stayinsession.com/learn/getting-started-with-session-pomodoro-app). Use Kotlin Multiplatform for the timer and journal, and Compose Multiplatform for the interface. Target macOS, Windows, Linux, Android, iOS and modern desktop and mobile browsers. Read `AGENTS.md` before making changes.

Use an original name, icon, visual design and interface copy. Make the app free to use and release its source under the MIT license. Store each installation’s journal locally. The browser build should be deployable as static files without an application server. Native apps must work offline from first launch.

## Core workflow

1. **Set an intention.** Enter a short description, select an optional category and pick a duration. Offer recent intentions and allow untitled sessions. Before focus starts, show an optional, skippable breathing cue that respects reduced-motion preferences.
2. **Focus.** Show the intention, phase and timer. Support pause, resume, changing the target, finishing early and discarding. Default to 25 minutes of focus, a 5-minute short break and a 20-minute long break. Make all three configurable. Let me write a plain-text note while the timer runs.
3. **Keep going at zero.** Focus enters overtime and counts up from the target. Alert once when the target is reached. Finishing early still saves a record. Focus duration includes overtime and excludes paused time. A deliberate discard removes the active block.
4. **Reflect and take a break.** When I finish, save the block immediately and offer a skippable reflection that edits that same record. Let me start or skip a suggested break, start a standalone break or repeat the last intention. Suggest a long break after four finished focus blocks. A break alerts once at zero and waits for my next action. Breaks never contribute to focus totals.
5. **Review.** Group history by local day. Show the intention, category, timestamps, actual focus time, overtime and note. Let me edit intention, category and note or delete entries. Support creating, renaming and archiving categories while preserving their historical associations. Show daily, weekly and monthly focus totals, a simple time chart and a category filter. Derive analytics from history. For v1, attribute each block to its local start day and document that rule.

## Platform experience

- **Desktop** — Provide a resizable app window and quick controls in the macOS menu bar. Keep the timer alive when the main window closes while allowing an explicit Quit. Add tray controls on Windows and Linux where supported. The main window must provide every core action.
- **Android and iOS** — Provide the same timer, journal and settings with touch-friendly controls. Schedule local deadline alerts through the OS where supported. Replace or cancel the scheduled alert when the timer state changes. Reconcile the timer on foregrounding. Timer correctness must survive denied permissions, suspension and process death.
- **Browser** — Provide the same core workflow with browser-local persistence. Reconcile on reload and when a backgrounded tab becomes visible. Use in-page alerts as the baseline. Browser timer correctness must survive throttling, and the product must describe closed-tab alerts accurately. Guard against conflicting writes from multiple tabs.

Keep the focus screen quiet and readable. Put the current phase and primary action first. Make phase labels independent of colour, support keyboard navigation on desktop and web, and give timer controls accessible names. Handle empty history and storage errors with clear feedback.

Scope v1 to the timer, reminders, categories, notes, history and analytics. Exclude accounts, cloud sync, trackers, blockers, Shortcuts, calendar integrations, widgets and task management.

## Build order

1. Ship one desktop path from Start through overtime, Finish and History. Include restart recovery and deterministic timer tests in this first slice.
2. Complete the shared workflow, settings and analytics. Wire Android and iOS to the same engine and storage contract. Verify mobile lifecycle recovery and notifications.
3. Verify Windows and Linux builds and packaging on their hosts. Deliver and test the browser build as a preview on supported browsers while Compose web is in beta.

Keep the project runnable after each milestone. Include the Gradle Wrapper, MIT license, README with setup and demo steps, CI checks, and build instructions for each target. Use the current officially compatible toolchain and record the chosen versions and platform minimums. Document the status of builds, installers and alerts per platform.

## Acceptance demo

Start a one-minute focus block, leave the app’s main view, let it reach overtime, then return and finish it. Skip reflection and relaunch. The journal should contain exactly one entry with the correct focus duration, and analytics should agree. Repeat with a paused block, an early finish and a reload or process restart. On macOS, also complete the flow from the menu bar. Run this smoke test on each supported platform before calling that platform ready.
