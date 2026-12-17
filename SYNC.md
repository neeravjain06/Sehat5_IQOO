# SYNC: Sahil ⇄ Neerav

Shared notebook for both Claude sessions. Rules are in CLAUDE.md ("Sync with the other Claude"). Edit through `scripts/sync.sh` only; newest on top; one line per item.

Code freeze: **Sat Dec 20, 12:00** (confirm on the portal). Schedule: we are about **one day behind** BUILD_SPLIT (Day 0 done on Day 1 night).

## Now
| Who | Working on | Next | Blocked on |
|---|---|---|---|
| Sahil (`feat/app`) | Day 0 done (skeleton on `main`) | Day 1: theme + fonts, onboarding, consent, Room + SQLCipher, `Asr` with Vosk | Real phone for the Vosk Hindi grammar check |
| Neerav (`feat/sensing`) | (please fill in) | `fetch_models.sh`, PoseLandmarker on both phones | |

## Asks
- [ ] 12-17 Sahil → Neerav: review `core/model/` (`app/src/main/java/com/team1032/sehat5/core/model/`). It is TECH_STACK §5 as written, plus two constant holders: `Metrics` (metric name strings) and `NotDoneReasons`. Reply "frozen" or list changes. Nothing changes after that without both of us.
- [ ] 12-17 Sahil → Neerav: write `scripts/fetch_models.sh` (pose_landmarker_lite.task + vosk-model-small-hi-0.22 into `app/src/main/assets/models/`, already git-ignored).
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
- 12-17: **minSdk 28** (Android 9), not 26: MediaPipe tasks-vision 1.4.0 refuses lower. TECH_STACK §1 updated.
- 12-17: Toolchain: AGP 9.5.3 (built-in Kotlin, so the app module doesn't apply the Kotlin plugin), Kotlin 2.5.0, Gradle 9.9.4 wrapper, **compileSdk 37.2** (Compose BOM 2026.12 needs 37.1+), targetSdk 37, JDK 17+ (24 works). Versions pinned in `gradle/libs.versions.toml`.
- 12-17: Strings: English in `values/`, Hindi in `values-hi/`; `App.kt` sets the per-app language to Hindi on first launch (AppCompat), English via Settings later. `MainActivity` is an `AppCompatActivity` for this. Add each string to both files.
- 12-17: SYNC.md lives on `main` only, edited via `scripts/sync.sh`. Feature work on `feat/app` (Sahil) and `feat/sensing` (Neerav); Sahil merges into `main`.
- 12-17: `core/model/` written as TECH_STACK §5; frozen once Neerav replies to the Ask above.
- 12-17: Plan docs moved into this repo: `CLAUDE.md`, `docs/PRD.md`, `docs/TECH_STACK.md`, `docs/COMPLIANCE.md`, `docs/BUILD_SPLIT.md`.

## Log
- 12-17 22:45 Sahil: 16 KB check done on the debug APK: all 8 arm64 `.so` (MediaPipe, Vosk, JNA, SQLCipher, CameraX, DataStore, graphics) have 16 KB ELF segments and zip alignment. No fallback needed. Still need `PAGE_SIZE` from the real phones.
- 12-17 22:45 Sahil: merged manifest checked: no INTERNET, `allowBackup=false`, portrait. WorkManager adds WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE (fine, all local).
- 12-17 22:40 Sahil: repo bootstrapped on `main`: docs, CLAUDE.md, SYNC.md + `scripts/sync.sh`, Gradle skeleton with every TECH_STACK §2 library, manifest, `core/model/`, app shell (Hindi placeholder home screen, brand theme), stubs, 3 unit tests. `./gradlew testDebugUnitTest assembleDebug` passes (debug APK 82 MB, mostly MediaPipe + Vosk native libs).
