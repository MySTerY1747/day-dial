# Build a free, open-source focus timer

Build an original focus app inspired by [Session’s core workflow](https://www.stayinsession.com/learn/getting-started-with-session-pomodoro-app). Use Kotlin Multiplatform for the timer and journal, and Compose Multiplatform for the interface. Target macOS, Windows, Linux, Android, iOS and modern desktop and mobile browsers. Read `AGENTS.md` before making changes.

Use the name Day Dial and keep the visual design and copy original. Make the app free to use and release its source under the MIT license. Store each installation’s journal locally. The browser build should be deployable as static files without an application server. Native apps must work offline from first launch.

## Core workflow

1. **Start directly.** Use the last chosen starting duration and focus details. Keep intention, category and notes in a secondary section. Default to 25 minutes for focus, 5 for short breaks and 20 for long breaks. Let the user save named combinations of the three durations and load them from the idle timer.
2. **Adjust live.** Place five-minute minus and plus controls on either side of the clock for focus and breaks, including while paused or in overtime. While counting down, the controls move the target by five minutes. In overtime, plus gives five fresh minutes from the moment it is pressed. Minus can reach a zero target and keeps the timer usable. Crossing zero by editing the target is silent.
3. **Keep going at zero.** Both focus and breaks count up until an explicit action. Notify once at a natural deadline. Let the user choose and preview a chime at a separate volume for focus and breaks. Recorded focus and break time includes overtime and excludes pauses.
4. **Pause, switch, finish or discard.** Switch phases to save the current block and start the next, using the remembered duration and a long break after every fourth focus block completed in the current cycle. Stopping the timer ends the cycle. A phase that starts on a new local day starts with a fresh count. **Finish & save** saves the current block and stops the timer. **Discard** drops the current block and stops the timer. Both actions work from a paused timer. Notes remain optional and can be edited during a block or later in the journal.
5. **Choose the timer view.** Offer analog and digital clock faces, with analog as the default and the second hand off by default. Before starting, support dragging the analog minute hand to set the starting duration. Briefly highlight the clock on starting a phase and provide a switch for reduced animation. Offer a timer-only home screen or an overview of today's totals and recent activity.
6. **Review and edit.** Offer a horizontal timeline or vertical agenda for a day, weekday bars for a week, and a calendar for a month. Support date navigation, comparisons with the same weekday last week, and average focus time across four full weeks. In the weekly Journal, rank recent start hours by typical uninterrupted focus and support category filtering. Keep a single Home track that defaults to vertical, with a horizontal option, independent time ranges, and editable completed intervals. Show distinct move and resize cursors. Keep the labeled **Add** action near the Journal views and allow time edits from Journal. Validate overlaps and preserve pauses when moving recorded entries. Use recorded running segments to count intervals spanning midnight toward each local day.
7. **Build a streak.** Set a daily focus goal in hours and minutes for every day, weekdays, or selected days. Show current progress and a streak on Home and today's Journal. Days outside the schedule are skipped.
8. **Back up your data.** Export saved sessions, notes, categories, presets and preferences together as a portable JSON file. Validate a backup before showing its session count and asking for confirmation to replace local data.

## Platform experience

- **Desktop** — Provide a resizable app window and a macOS menu bar dial that starts full and drains counterclockwise to 12 o’clock. Offer optional timer text with seconds during a running countdown and whole minutes in other states. When idle, show today's focus total. Provide quick controls in the menu, including time adjustments. Keep the timer alive when the main window closes while allowing an explicit Quit. Add tray controls on Windows and Linux where supported. Provide macOS global keyboard shortcuts for opening the timer, starting any phase, pausing, resuming, switching, finishing, discarding and both time adjustments. Use the same combinations in the Windows and Linux app window.
- **Android and iOS** — Provide the same timer, journal and settings with touch-friendly controls. Schedule local deadline alerts through the OS where supported. Replace or cancel the scheduled alert when the timer state changes. Reconcile the timer on foregrounding. Timer correctness must survive denied permissions, suspension and process death.
- **Browser** — Provide the same core workflow with browser-local persistence. Reconcile on reload and when a backgrounded tab becomes visible. Use in-page alerts as the baseline. Browser timer correctness must survive throttling, and the product must describe closed-tab alerts accurately. Guard against conflicting writes from multiple tabs.

Follow the system light or dark theme. Put the current phase and primary action first. Make phase labels independent of colour, support keyboard navigation on desktop and web, and give timer controls accessible names. Handle empty history and storage errors with clear feedback.

Scope v1 to the timer, reminders, categories, notes, history and analytics. Exclude accounts, cloud sync, trackers, blockers, Shortcuts, calendar integrations, widgets and task management.

## Build order

1. Ship one desktop path from Start through overtime, Finish and History. Include restart recovery and deterministic timer tests in this first slice.
2. Complete the shared workflow, settings and analytics. Wire Android and iOS to the same engine and storage contract. Verify mobile lifecycle recovery and notifications.
3. Verify Windows and Linux builds and packaging on their hosts. Deliver and test the browser build as a preview on supported browsers while Compose web is in beta.

Keep the project runnable after each milestone. Include the Gradle Wrapper, MIT license, README with setup and demo steps, CI checks, and build instructions for each target. Use the current officially compatible toolchain and record the chosen versions and platform minimums. Document the status of builds, installers and alerts per platform.

## Acceptance demo

Start a one-minute block, shorten it into overtime without a chime, and press +5 to get a fresh countdown. Switch to a break and back to focus. Pause, then choose **Finish & save** and verify the timer stops. Start another block and discard it. After reopening, there should be two focus entries and one break entry with independent totals. Switch the clock face and the Today overview in Settings and verify both preferences persist. Verify a natural deadline still alerts once. On macOS, also exercise the menu bar and global shortcuts with another app in focus.
