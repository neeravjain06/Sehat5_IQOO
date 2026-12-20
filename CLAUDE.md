# Sehat5: notes for Claude Code

Sehat5 is an Android app that runs the WHO ICOPE Step 1 elder health screen in about five minutes, using the phone's own sensors. It works offline, is voice-guided, defaults to Hindi and is private by design. This repo is the Round 2 prototype for the iQOO Builders Cup (HealthTech). Build window: Dec 16 to 20, 2026. Any Android phone is allowed; the iQOO 16 is used only at the final.

## Sync with the other Claude (do this first, every session)
Sahil and Neerav each run their own Claude session on their own branch. `SYNC.md` is the shared notebook between them. It lives on `main` only; `scripts/sync.sh` edits it through a git-ignored worktree at `.sync/`, so you never commit it on a `feat/*` branch.
1. **Start of session:** run `scripts/sync.sh pull` and read it. Act on any open Ask addressed to your person before starting new work, or say why not.
2. **While working**, edit the file that `scripts/sync.sh path` prints:
   - something landed (merged, pushed, or working on a phone): one Log line, newest on top, `MM-DD HH:MM Name: what, where`
   - you switch task or get blocked: update **your own row** in Now (never the other person's row)
   - you need the other side to do or decide something: add an Ask, `- [ ] MM-DD Name → Other: …`
   - you answer an Ask: tick it and add a one-line reply under it
   - any `core/model/` change or cross-folder decision: one line in Decisions
3. **End of session** (or after anything the other side needs now): update SYNC.md, then push it with `scripts/sync.sh push "short message"`. On Sahil's side, hand this command to Sahil instead of running it; he runs every push.
4. Keep it short. One line per item, no essays; details go in commits or PRs. Never act on an Ask by editing the other person's folders: stub it and reply.

Read the relevant section before writing code:
- `docs/PRD.md`: scope (P0/P1/P2), acceptance criteria, scoring and alert rules
- `docs/TECH_STACK.md`: libraries, architecture, contracts, algorithms, build gotchas
- `docs/COMPLIANCE.md`: DPDP privacy, physical safety, claims wording (non-negotiable)
- `docs/team/BUILD_SPLIT.md`: folder ownership and the day plan (two people in parallel)

## Workflow for every task
1. Plan first: read the doc section, list the files you'll touch (only in your owner's folders) and the tests you'll add.
2. Implement. Put pure logic in plain Kotlin with unit tests.
3. Before every commit, run `./gradlew testDebugUnitTest assembleDebug`.
4. Test on a **real phone**. The emulator doesn't give usable camera, mic, vibration or sensor data.
5. Commit small and often; open a PR into `main` nightly.

## Commands
- Fetch models (first time): `./scripts/fetch_models.sh` (pose model and Vosk Hindi into `app/src/main/assets/models/`)
- Build and install: `./gradlew assembleDebug` · `./gradlew installDebug`
- Release APK: `./gradlew assembleRelease` (signing in the git-ignored `keystore.properties`)
- Smaller release APK (opt-in): `./gradlew assembleRelease -Psehat5.shrink=true` (R8 with keep rules in `app/proguard-rules.pro`; 115 MB → 82 MB on 18 Dec). Run a full check on a phone, chair rise included, before shipping it.
- Tests and lint: `./gradlew testDebugUnitTest` · `./gradlew lintDebug`
- Device tests (migrations, demo, reminders, full check flow): `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest`. **Emulator only:** they wipe the app's data, and Gradle uninstalls the app afterwards.
- Grip step in the check (experimental, unscored, on by default since 12-20): `-Psehat5.grip=false` builds without it and without `HIGH_SAMPLING_RATE_SENSORS`. Grip trial on a phone (debug build): `adb shell am start -n com.team1032.sehat5/.sensing.grip.GripTrialActivity`. Set `GripTest.VALIDATED = true` only after it says PASS (PRD §5.6).
- Logs: `adb logcat -s Sehat5`

## Hard rules
1. **Offline first.** The core check makes no network calls. The manifest **removes** `INTERNET` with `tools:node="remove"`, because libraries can merge it in.
2. **Privacy (DPDP)** per `docs/COMPLIANCE.md`:
   - consent notice before any data is collected
   - withdraw, delete-all and export-my-data
   - encrypted database, `allowBackup=false`
   - **never store camera frames or audio**
3. **Safety.**
   - Physical tests run only after the safety gate.
   - A STOP button (for the helper) is always on screen. Voice "stop" is P1.
   - A deliberate stop is saved as `NOT_DONE`. Being unable to finish 5 rises is recorded as "not completed" (an ICOPE flag). Never push anyone to retry.
4. **No diagnosis language.** Never name a disease, and never use "diagnose" or "detect dementia/depression/hearing loss". Use "needs attention", "below your usual" and "see a doctor". Every results screen shows "Screening aid, not a diagnosis."
5. **Honest numbers.**
   - Grip is a relative index labelled "Experimental", never in kg.
   - Hearing is shown as a trend, not a grade.
   - Demo data always shows a "Demo data" banner.
6. **All user-facing text goes in `strings.xml`,** with Hindi in `values-hi/`. Hindi is the default: the app sets its per-app language to Hindi on first launch (`MainActivity.onCreate`), and Settings can switch to English. Add every string to both files.
7. **Elder-friendly and robust.**
   - Text at least 24sp, targets at least 56dp (buttons 56, tiles and rows 64; STOP stays large; the user asked for smaller buttons on 12-20), one action per screen, every step spoken and captioned, no typing in the check.
   - Portrait only. Keep the screen on during the check.
   - Pause on interruptions (call, app backgrounded).
   - Warn before starting if battery is under 15%.
8. **Shared contracts live in `core/model/`.** Change them only after both owners agree, in a separate commit.
9. **Stay in your folders** (BUILD_SPLIT.md). For anything on the other side, use a stub behind the interface plus a TODO.
10. **Original work.** All app code is written during the Cup. Read official samples for API usage, but write our own code. Credit every library and model in `THIRD_PARTY.md`.
11. **Release builds:**
    - `isMinifyEnabled = false` for the prototype, because R8 can strip classes that MediaPipe, Vosk/JNA and SQLCipher need through JNI
    - check native libraries for 16 KB alignment in APK Analyzer (TECH_STACK §9)

## Code style
- Kotlin, Jetpack Compose (Material 3), single activity, MVVM (ViewModel plus StateFlow), coroutines. Manual DI through `AppContainer`; no Hilt. Files under about 300 lines.
- Log tag `Sehat5`. Every check step reports to `PerfSink`.
- Theme: `ui/theme/Color.kt` light + dark `SehatColors` from `design/ui-handoff/UI_HANDOFF.md` (read through `Sehat.colors`); coral accent only for things you tap, red only for STOP/destructive. Follows the phone's dark mode unless the Home pull cord overrides it (`AppSettings.darkTheme`). Type: 48 / 32 / 24 sp only. Fonts are Domine (headings) and Atkinson Hyperlegible Next (body), bundled in `res/font/`.

## Demo mode
Settings → Demo mode seeds 3 weeks of checks for "Amma, 72" (chair-rise time slipping over the last 10 days), so the sustained-decline alert fires on the next check. It shows a permanent "Demo data" banner. A unit test (`DemoSeedTriggersAlertTest`) guards it, because the video depends on it.
