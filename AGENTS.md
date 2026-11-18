# AGENTS.md

## Scope and architecture

- Read `BUILD-PROMPT.md` for the product requirements. Implement one complete user-facing slice at a time.
- Follow the official Kotlin Multiplatform project layout. Share the timer model, journal rules, analytics and Compose screens in common Kotlin. Keep entry points and system services in platform source sets. Use small interfaces for the clock, storage and notifications where needed. Reuse the project’s existing conventions.
- Start with a single shared application state. Keep transitions testable outside Compose. Run one authoritative timer per installation or browser profile. Serialize state mutations from UI, lifecycle and alert events.
- Use durable timestamps and accumulated active time. Tick only to refresh the display. Treat expiry as a transition that can be resolved on demand after sleep, reload or resume. Clamp negative elapsed time and document wall-clock adjustment behaviour.
- Give each focus block a stable ID at start. Make finishing idempotent. Persist the finished record and active-state transition together in an atomic update or transaction. Save active-state changes and note drafts. Keep the in-memory model consistent if a write fails.
- Use the simplest durable store that supports atomic writes on each target. Add a schema version from day one, preserve existing records on upgrades, and surface storage failures. Local data can be lost if app data is cleared. Keep user notes and intentions out of logs and fixtures.
- Alert delivery is platform-dependent. Use cancellable alerts tied to the active block, with one notification owner for a deadline. Treat permission denial and delayed alerts as normal cases. Derive the timer display and history from saved state independently of alerts.

## Git and build hygiene

- Run `git status --short --branch` before editing. Initialise Git only for a new project outside an existing worktree. Inspect existing changes and preserve them. Never rewrite shared history, force-push, or discard someone else’s work.
- Make focused diffs and, when committing, use small descriptive commits that leave the project buildable. Stage your own changes explicitly and review the staged diff. Keep remote creation, pushes, tags and publishing for an explicit release request.
- Commit the Gradle Wrapper and pin compatible Kotlin, Compose, Gradle, Android plugin and JDK versions. Centralise dependency versions. Check the official compatibility docs before changing them. Ignore local SDK settings, build outputs, credentials, signing material and real journal data.
- Document exact commands that work against the checked-in project. Use host-specific CI jobs for desktop packaging and Apple builds. Use macOS with Xcode for iOS simulator verification. Keep CI independent of store credentials.

## Testing

- Start with deterministic common tests using an injected clock and in-memory storage. Advance the clock directly. Avoid sleeps, real notification delivery and wall-clock dependence in unit tests.
- Cover pause/resume, duration changes, early finish, discard, focus overtime, break completion, long-break counting and deadline recovery. Verify finishing twice or retrying after a save failure yields one history record. Include note persistence and category archive behaviour.
- Test reporting with known records. Cover date boundaries and time-zone conversion, and verify that edits and deletions update totals. Test persistence round trips, recovery and migration when changing the schema.
- Verify platform adapters where they differ. Smoke-test window close, sleep or suspension, restart, denied notification permissions and browser reload. Test simultaneous browser tabs. Use simulators or devices for OS notification behaviour and record which checks ran.
- Run the smallest relevant test command while iterating, then the relevant shared suite and target build before handing off. Report the commands and any platform checks still pending. A compile check and a runtime smoke test are separate results.

## Changes and handoff

- Keep dependencies few and verify they support the targets that use them. Avoid adding service layers, accounts or a backend for the core app.
- Update the README when setup, build steps, limitations or platform support change. Include a short architecture note explaining the timer and recovery model.
- Review the final diff for accidental changes, generated files and secrets. Summarise observable behaviour, verification and known limitations.
