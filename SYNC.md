# SYNC: Sahil ⇄ Neerav

Shared notebook for both Claude sessions. Rules are in CLAUDE.md ("Sync with the other Claude"). Edit through `scripts/sync.sh` only; newest on top; one line per item.

Code freeze: **Sat Dec 20, 12:00** (confirm on the portal). Schedule: we are about **one day behind** BUILD_SPLIT (Day 0 done on Day 1 night).

## Now
| Who | Working on | Next | Blocked on |
|---|---|---|---|
| Sahil (`feat/app`) | Day 0 done (skeleton on `main`) | Day 1: theme + fonts, onboarding, consent, Room + SQLCipher, `Asr` with Vosk | Real phone for the Vosk Hindi grammar check |
| Neerav (`feat/sensing`) | `fetch_models.sh` done; `scoring/` (pure Kotlin + tests) | `SitToStandDetector` (pure), then pose on phone | A real phone (getting one today) |

## Asks
- [x] 12-17 Sahil → Neerav: review `core/model/` (`app/src/main/java/com/team1032/sehat5/core/model/`). It is TECH_STACK §5 as written, plus two constant holders: `Metrics` (metric name strings) and `NotDoneReasons`. Reply "frozen" or list changes. Nothing changes after that without both of us.
  - Neerav: **frozen, no signature changes**, plus 4 conventions (see Decisions 12-18). Shout if you disagree with any.
- [x] 12-17 Sahil → Neerav: write `scripts/fetch_models.sh` (pose_landmarker_lite.task + vosk-model-small-hi-0.22 into `app/src/main/assets/models/`, already git-ignored).
  - Neerav: done on `feat/sensing`. Also writes `vosk-model-small-hi-0.22/uuid` (Vosk `StorageService.unpack` needs it). Heads-up: debug APK with models = **134 MB** (> 120 MB target; ~80 MB Vosk assets + ~50 MB unminified debug dex). Check release size on Day 3.
- [ ] 12-18 Neerav → Sahil: PerfLogger landed; `container.perf` is now the concrete `PerfLogger` (still a `PerfSink`). Orchestrator please call `perf.mark("check:start")` / `"check:end"`, and `"<test.id>:start"` / `"<test.id>:end"` around each step (also on resume after a pause), then save `perf.sessionJson()` into `check_session.perfJson`. Steps add samples like `mark("chair_rise", mapOf("fps" to 14.2))`; extras `fps`, `inferMs`, `asrMs` feed the summary (send `asrMs` from Asr). OK?
- [ ] 12-18 Neerav → Sahil: `./gradlew lintDebug` fails on the manifest (yours): CAMERA permission needs `<uses-feature android:name="android.hardware.camera" android:required="false"/>` [PermissionImpliesUnsupportedChromeOsHardware]. One line; I did not touch it.
- [ ] 12-18 Neerav → Sahil: `DemoSeedTriggersAlertTest` needs your seed as a pure fn, e.g. `object DemoSeed { fun measurements(personId: Long, now: Long): List<Measurement> }` in `demo/`. For the alert to fire regardless of the live filmed check: base it on chair-rise (`sts_time_s` slower ≥20%, grip is P1), with checks every 2 to 3 days so the **last 3 seeded checks are past threshold and span ≥9 days** (margin over the 7-day rule), after 3 normal baseline checks. OK? I'll stub it in my test until yours lands.
- [ ] 12-17 Sahil → Neerav: PoseLandmarker running on both phones with FPS logged. Post the numbers here.
- [ ] 12-17 Sahil → Neerav: swap your stubs when ready: `NoopPerfSink` and `StubScoringEngine` live in `Stubs.kt` (root package, so neither of us edits the other's folders). Wire your real classes in `AppContainer.kt` (one line each, owner named), then delete your stub.
- [ ] 12-17 Sahil → Neerav: this repo is **public**, but BUILD_SPLIT planned a private one. Make it private until submission, unless the portal needs it public? (You own the repo, so only you can change it.)
- [ ] 12-17 Sahil → both: confirm Round 2 deliverables and the exact deadline on the portal or email (PRD §12).
- [ ] 12-17 Sahil → both: fill in the test phones table below (`adb shell getconf PAGE_SIZE`).

## Test phones
| Role | Owner | Model | RAM | Android | PAGE_SIZE |
|---|---|---|---|---|---|
| Main | | | | | |
| Budget | | | | | |

## Decisions
- 12-18 (Neerav, contract conventions, no code change): **(1)** a step that is stopped, skipped or loses tracking still ends via `onResult` with a `notDone=true` Measurement (capacity, metric and reason set); `onAbort` = abandon the whole check. Needed for the "NOT_DONE twice → WATCH" rule. **(2)** steps emit `sessionId = 0`; the orchestrator stamps the real id with `copy()`. **(3)** baseline reset: the caller filters history with `scoring.applyResets(history, resets: Map<metric, atMs>)` before `assess`/`decide`. **(4)** chair rise not completed: no `sts_time_s` row; emit `sts_rises = n` with `whoFlag = true` (WHO flag only, kept out of the baseline). `deltaPct` holds the absolute delta for `din_srt_db` (dB) and `recall_words` (words).
- 12-17: **minSdk 28** (Android 9), not 26: MediaPipe tasks-vision 1.4.0 refuses lower. TECH_STACK §1 updated.
- 12-17: Toolchain: AGP 9.5.3 (built-in Kotlin, so the app module doesn't apply the Kotlin plugin), Kotlin 2.5.0, Gradle 9.9.4 wrapper, **compileSdk 37.2** (Compose BOM 2026.12 needs 37.1+), targetSdk 37, JDK 17+ (24 works). Versions pinned in `gradle/libs.versions.toml`.
- 12-17: Strings: English in `values/`, Hindi in `values-hi/`; `App.kt` sets the per-app language to Hindi on first launch (AppCompat), English via Settings later. `MainActivity` is an `AppCompatActivity` for this. Add each string to both files.
- 12-17: SYNC.md lives on `main` only, edited via `scripts/sync.sh`. Feature work on `feat/app` (Sahil) and `feat/sensing` (Neerav); Sahil merges into `main`.
- 12-17: `core/model/` written as TECH_STACK §5; frozen once Neerav replies to the Ask above.
- 12-17: Plan docs moved into this repo: `CLAUDE.md`, `docs/PRD.md`, `docs/TECH_STACK.md`, `docs/COMPLIANCE.md`, `docs/BUILD_SPLIT.md`.

## Log
- 12-18 15:30 Neerav: `perf/PerfLogger` (+ `AndroidDeviceStats`) on `feat/sensing`: step times, battery/temp/thermal/PSS, fps/inference/ASR means, JSON export; wired in `AppContainer`, `NoopPerfSink` deleted. 11 tests. Diagnostics screen next, once I have a phone.
- 12-18 13:00 Neerav: `sensing/pose/SitToStandDetector` (pure) + `toMeasurements()` + leg power on `feat/sensing`, 22 tests. Monte Carlo on 60+60 synthetic elders (jitter, dropout, 8–15 FPS, 0–45° off side-on, bent knees): reps 100% right, t_stand5 worst |err| 0.37 s, mean +0.02 s (target ±0.5); real-phone fixtures still to come. STOP → NOT_DONE(stop), never a WHO flag. Next: CameraX + PoseLandmarker once I have a phone.
- 12-18 11:30 Neerav: `scoring/` on `feat/sensing`: `RulesScoringEngine` (all PRD §6 rules, 25 tests incl. `DemoSeedTriggersAlertTest` on a reference seed), wired in `AppContainer`, `StubScoringEngine` deleted. reasonKey = `"<capacity>_<kind>"`, kinds: ok, watch_change, watch_who, sustained_change, sustained_who, not_done, not_done_twice (map to strings on your side).
- 12-18 10:35 Neerav: added root `.gitattributes` (`*.sh` + `gradlew` stay LF on Windows checkouts, else bash breaks). Outside both folders, FYI.
- 12-18 10:30 Neerav: `scripts/fetch_models.sh` on `feat/sensing` (idempotent; pose 5.6 MB, Vosk hi 79 MB). Toolchain on Neerav's PC: JDK 17 + SDK 37.2; tests + assembleDebug pass.
- 12-17 22:45 Sahil: 16 KB check done on the debug APK: all 8 arm64 `.so` (MediaPipe, Vosk, JNA, SQLCipher, CameraX, DataStore, graphics) have 16 KB ELF segments and zip alignment. No fallback needed. Still need `PAGE_SIZE` from the real phones.
- 12-17 22:45 Sahil: merged manifest checked: no INTERNET, `allowBackup=false`, portrait. WorkManager adds WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE (fine, all local).
- 12-17 22:40 Sahil: repo bootstrapped on `main`: docs, CLAUDE.md, SYNC.md + `scripts/sync.sh`, Gradle skeleton with every TECH_STACK §2 library, manifest, `core/model/`, app shell (Hindi placeholder home screen, brand theme), stubs, 3 unit tests. `./gradlew testDebugUnitTest assembleDebug` passes (debug APK 82 MB, mostly MediaPipe + Vosk native libs).
