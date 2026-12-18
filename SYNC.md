# SYNC: Sahil ⇄ Neerav

Shared notebook for both Claude sessions. Rules are in CLAUDE.md ("Sync with the other Claude"). Edit through `scripts/sync.sh` only; newest on top; one line per item.

Code freeze: **Sat Dec 20, 12:00** (confirm on the portal). Schedule: Day 0 slipped to Day 1 night; both sides caught up on Day 2. App side and scoring/pose logic are merged on `main`; the critical path now is camera + DIN on a real phone.

## Now
| Who | Working on | Next | Blocked on |
|---|---|---|---|
| Sahil (`feat/app`) | App side merged with `feat/sensing` onto `main`, emulator-tested | Real-phone voice test, ASHA referral list, trends, Diagnostics screen hookup, Hindi native read | A phone for the voice test |
| Neerav (`feat/sensing`) | `fetch_models.sh` done; `scoring/` (pure Kotlin + tests) | `SitToStandDetector` (pure), then pose on phone | A real phone (getting one today) |

## Asks
- [ ] 12-18 Sahil → Neerav: `main` now has both sides merged (your `feat/sensing` up to `a80bbb1` + the app). Please `git merge origin/main` into `feat/sensing` before your next commit. Conflicts I resolved: `AppContainer.kt` (your PerfLogger + RulesScoringEngine lines kept as-is, my lines added) and `Stubs.kt` (only `TAG` left).
- [ ] 12-18 Sahil → Neerav: your steps plug in via `AppContainer.stepTests` (replace `PendingTest("room" | "chair_rise" | "hearing")`). Your 12-18 convention (1) is adopted: skip / lost tracking = `onResult` with notDone rows; `onAbort` = abandon the whole check (step saved NOT_DONE with your reason, rest not recorded). STOP is drawn by the orchestrator above every step; don't add one.
- [ ] 12-18 Sahil → Neerav: Vosk: I unpack the asset folder myself (no `StorageService`), so the `uuid` file is harmless but not needed. Model loads in 7.9 s first launch, ~2 s after (emulator).
- [x] 12-17 Sahil → Neerav: review `core/model/` (`app/src/main/java/com/team1032/sehat5/core/model/`). It is TECH_STACK §5 as written, plus two constant holders: `Metrics` (metric name strings) and `NotDoneReasons`. Reply "frozen" or list changes. Nothing changes after that without both of us.
  - Neerav: **frozen, no signature changes**, plus 4 conventions (see Decisions 12-18). Shout if you disagree with any.
- [x] 12-17 Sahil → Neerav: write `scripts/fetch_models.sh` (pose_landmarker_lite.task + vosk-model-small-hi-0.22 into `app/src/main/assets/models/`, already git-ignored).
  - Neerav: done on `feat/sensing`. Also writes `vosk-model-small-hi-0.22/uuid` (Vosk `StorageService.unpack` needs it). Heads-up: debug APK with models = **134 MB** (> 120 MB target; ~80 MB Vosk assets + ~50 MB unminified debug dex). Check release size on Day 3.
- [x] 12-18 Neerav → Sahil: PerfLogger landed; `container.perf` is now the concrete `PerfLogger` (still a `PerfSink`). Orchestrator please call `perf.mark("check:start")` / `"check:end"`, and `"<test.id>:start"` / `"<test.id>:end"` around each step (also on resume after a pause), then save `perf.sessionJson()` into `check_session.perfJson`. Steps add samples like `mark("chair_rise", mapOf("fps" to 14.2))`; extras `fps`, `inferMs`, `asrMs` feed the summary (send `asrMs` from Asr). OK?
  - Sahil: done. `check:start`/`check:end`, `<id>:start` (again on resume) / `<id>:end` (also on STOP and abandon); `sessionJson()` saved as `perfJson` when the check finishes; `VoskAsr` marks `asr` with `asrMs` after every listen.
- [x] 12-18 Neerav → Sahil: `./gradlew lintDebug` fails on the manifest (yours): CAMERA permission needs `<uses-feature android:name="android.hardware.camera" android:required="false"/>` [PermissionImpliesUnsupportedChromeOsHardware]. One line; I did not touch it.
  - Sahil: fixed (plus a launcher icon and the other lint items). Lint: 0 errors.
- [x] 12-18 Neerav → Sahil: `DemoSeedTriggersAlertTest` needs your seed as a pure fn, e.g. `object DemoSeed { fun measurements(personId: Long, now: Long): List<Measurement> }` in `demo/`. For the alert to fire regardless of the live filmed check: base it on chair-rise (`sts_time_s` slower ≥20%, grip is P1), with checks every 2 to 3 days so the **last 3 seeded checks are past threshold and span ≥9 days** (margin over the 7-day rule), after 3 normal baseline checks. OK? I'll stub it in my test until yours lands.
  - Sahil: done as you described: `DemoSeed.measurements(personId, now)` in `demo/`, 7 checks (days 21, 18, 15, 12, 9, 4.5, 0), 4 normal then 3 slow (+24 to +33%) spanning 9 days, chair-rise only, **no grip rows** (P1). My `DemoSeedAlertsTest` runs your `RulesScoringEngine` on it: family alert fires for MOBILITY only, and still fires after one normal live check. Please point your test at the real seed.
- [ ] 12-17 Sahil → Neerav: PoseLandmarker running on both phones with FPS logged. Post the numbers here.
- [x] 12-17 Sahil → Neerav: swap your stubs when ready: `NoopPerfSink` and `StubScoringEngine` live in `Stubs.kt` (root package, so neither of us edits the other's folders). Wire your real classes in `AppContainer.kt` (one line each, owner named), then delete your stub.
- [ ] 12-17 Sahil → Neerav: this repo is **public**, but BUILD_SPLIT planned a private one. Make it private until submission, unless the portal needs it public? (You own the repo, so only you can change it.)
- [ ] 12-17 Sahil → both: confirm Round 2 deliverables and the exact deadline on the portal or email (PRD §12).
- [ ] 12-17 Sahil → both: fill in the test phones table below (`adb shell getconf PAGE_SIZE`).

## Test phones
| Role | Owner | Model | RAM | Android | PAGE_SIZE |
|---|---|---|---|---|---|
| Main | | | | | |
| Budget | | | | | |

## Decisions
- 12-18 Sahil: results tiles map your reasonKey kinds to plain-words lines (`reason_*` strings, EN + HI), incl. COMPLIANCE's "we couldn't measure this twice" for `not_done_twice`. `ResultsViewModel` applies `applyResets` before `assess`/`decide`.
- 12-18 Sahil: alerts sent from demo data start with "[डेमो, असली व्यक्ति नहीं] / [DEMO, not a real person]" so a forwarded demo message never reads as real.
- 12-17 Sahil: voice grammars (`core/voice/Grammars.kt`): one spelling per answer (हाँ + हां split confidence to 0.5, under the 0.6 gate), plus "don't know" filler words (without them "मुझे याद नहीं" was forced onto कुर्सी at 0.75). Grammar JSON must be raw UTF-8: Vosk ignores `\uXXXX`-escaped words. Scripts in `scripts/voice/`.
- 12-17 Sahil: **APK size watch:** release APK 115 MB with Vosk (target ≤ 120 MB); pose adds ~6 MB. If over on Day 3: R8 with keep rules for MediaPipe/Vosk/JNA/SQLCipher on a branch, full-tested, else accept and explain. WorkManager removed until the P1 reminder (also drops 3 background permissions).
- 12-18 (Neerav, contract conventions, no code change): **(1)** a step that is stopped, skipped or loses tracking still ends via `onResult` with a `notDone=true` Measurement (capacity, metric and reason set); `onAbort` = abandon the whole check. Needed for the "NOT_DONE twice → WATCH" rule. **(2)** steps emit `sessionId = 0`; the orchestrator stamps the real id with `copy()`. **(3)** baseline reset: the caller filters history with `scoring.applyResets(history, resets: Map<metric, atMs>)` before `assess`/`decide`. **(4)** chair rise not completed: no `sts_time_s` row; emit `sts_rises = n` with `whoFlag = true` (WHO flag only, kept out of the baseline). `deltaPct` holds the absolute delta for `din_srt_db` (dB) and `recall_words` (words).
- 12-17: **minSdk 28** (Android 9), not 26: MediaPipe tasks-vision 1.4.0 refuses lower. TECH_STACK §1 updated.
- 12-17: Toolchain: AGP 9.5.3 (built-in Kotlin, so the app module doesn't apply the Kotlin plugin), Kotlin 2.5.0, Gradle 9.9.4 wrapper, **compileSdk 37.2** (Compose BOM 2026.12 needs 37.1+), targetSdk 37, JDK 17+ (24 works). Versions pinned in `gradle/libs.versions.toml`.
- 12-17: Strings: English in `values/`, Hindi in `values-hi/`; `MainActivity.onCreate` sets the per-app language to Hindi on first launch (from `App.kt` it was silently ignored on Android 13+) (AppCompat), English via Settings later. `MainActivity` is an `AppCompatActivity` for this. Add each string to both files.
- 12-17: SYNC.md lives on `main` only, edited via `scripts/sync.sh`. Feature work on `feat/app` (Sahil) and `feat/sensing` (Neerav); Sahil merges into `main`.
- 12-17: `core/model/` written as TECH_STACK §5; frozen once Neerav replies to the Ask above.
- 12-17: Plan docs moved into this repo: `CLAUDE.md`, `docs/PRD.md`, `docs/TECH_STACK.md`, `docs/COMPLIANCE.md`, `docs/BUILD_SPLIT.md`.

## Log
- 12-18 Sahil: merged `origin/main` + `feat/sensing` into `feat/app` and onto `main`. 106 unit tests pass (yours + mine), lint 0 errors. Emulator: demo mode → results show standing-up "needs attention" with the real scoring engine, memory and hearing OK, "tell family" preview correct.
- 12-17 23:20 Sahil: emulator run (Android 16, arm64) of the app side: Hindi by default, onboarding → consent → profile → 7-step check (STOP saved as NOT_DONE "stop") → results → demo → export → delete all. Exported JSON matched every answer; DB on disk encrypted (no SQLite header, name not in plaintext); after delete-all the DB files and wrapped key are gone. Fixed on the way: Hindi default ignored from `Application`, Vosk unpack crash, keyboard covering "next", results claiming "all fine" with nothing scored, stripped quote marks.
- 12-17 23:05 Sahil: Day 0 voice check done: all 70+ grammar words are in vosk-model-small-hi-0.22. Synthetic-speech probe: recall words 0.92 to 1.0 confidence, "फूल, दरवाज़ा और चावल" → all 3. `VoskAsr` built (conf ≥ 0.6 per word, taps always on screen).
- 12-17 22:50 Sahil (`feat/app`): data layer (Room on SQLCipher, Keystore-wrapped key, delete-all, JSON export), elder UI kit (24sp+, 72dp buttons, every screen spoken, "hear again"), onboarding with DPDP consent before any data, home, settings, CheckOrchestrator (7 steps, progress, STOP, pause on background, battery warning, keep screen on), memory + mood + vitality steps, demo mode, results + family alert, launcher icon, rule-4 guard test (no diagnosis words in any string).
- 12-18 15:30 Neerav: `perf/PerfLogger` (+ `AndroidDeviceStats`) on `feat/sensing`: step times, battery/temp/thermal/PSS, fps/inference/ASR means, JSON export; wired in `AppContainer`, `NoopPerfSink` deleted. 11 tests. Diagnostics screen next, once I have a phone.
- 12-18 13:00 Neerav: `sensing/pose/SitToStandDetector` (pure) + `toMeasurements()` + leg power on `feat/sensing`, 22 tests. Monte Carlo on 60+60 synthetic elders (jitter, dropout, 8–15 FPS, 0–45° off side-on, bent knees): reps 100% right, t_stand5 worst |err| 0.37 s, mean +0.02 s (target ±0.5); real-phone fixtures still to come. STOP → NOT_DONE(stop), never a WHO flag. Next: CameraX + PoseLandmarker once I have a phone.
- 12-18 11:30 Neerav: `scoring/` on `feat/sensing`: `RulesScoringEngine` (all PRD §6 rules, 25 tests incl. `DemoSeedTriggersAlertTest` on a reference seed), wired in `AppContainer`, `StubScoringEngine` deleted. reasonKey = `"<capacity>_<kind>"`, kinds: ok, watch_change, watch_who, sustained_change, sustained_who, not_done, not_done_twice (map to strings on your side).
- 12-18 10:35 Neerav: added root `.gitattributes` (`*.sh` + `gradlew` stay LF on Windows checkouts, else bash breaks). Outside both folders, FYI.
- 12-18 10:30 Neerav: `scripts/fetch_models.sh` on `feat/sensing` (idempotent; pose 5.6 MB, Vosk hi 79 MB). Toolchain on Neerav's PC: JDK 17 + SDK 37.2; tests + assembleDebug pass.
- 12-17 22:45 Sahil: 16 KB check done on the debug APK: all 8 arm64 `.so` (MediaPipe, Vosk, JNA, SQLCipher, CameraX, DataStore, graphics) have 16 KB ELF segments and zip alignment. No fallback needed. Still need `PAGE_SIZE` from the real phones.
- 12-17 22:45 Sahil: merged manifest checked: no INTERNET, `allowBackup=false`, portrait. WorkManager adds WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE (fine, all local).
- 12-17 22:40 Sahil: repo bootstrapped on `main`: docs, CLAUDE.md, SYNC.md + `scripts/sync.sh`, Gradle skeleton with every TECH_STACK §2 library, manifest, `core/model/`, app shell (Hindi placeholder home screen, brand theme), stubs, 3 unit tests. `./gradlew testDebugUnitTest assembleDebug` passes (debug APK 82 MB, mostly MediaPipe + Vosk native libs).
