# Third-party libraries, models and assets

All app code is written by Team Agentic Chaos (1032) during the iQOO Builders Cup. The libraries and models below are used under their own licences. Add a row whenever you add a dependency, model, font or audio file.

## Libraries
| Library | Use | Licence |
|---|---|---|
| AndroidX (Core, AppCompat, Activity, Lifecycle, Navigation, Room, DataStore, SQLite) | App framework, storage, background work | Apache 2.0 |
| Jetpack Compose + Material 3 | UI | Apache 2.0 |
| CameraX | Camera frames for the chair-rise test (frames are never stored) | Apache 2.0 |
| MediaPipe Tasks Vision (`PoseLandmarker`) | On-device pose landmarks | Apache 2.0 |
| Google ML Kit Text Recognition (bundled, Latin) | Reading the expiry date on medicine strips and prescription text, offline; frames never stored | ML Kit Terms of Service |
| Vosk Android | Offline, grammar-limited speech recognition | Apache 2.0 |
| JNA | Native bridge used by Vosk | Apache 2.0 / LGPL 2.1 (dual) |
| SQLCipher for Android (`net.zetetic:sqlcipher-android`) | Encrypted database | BSD-style (Zetetic community licence) |
| Kotlin coroutines | Concurrency | Apache 2.0 |
| JUnit 4 | Unit tests | EPL 1.0 |

## Models (downloaded by `scripts/fetch_models.sh`, not committed)
| Model | Use | Licence |
|---|---|---|
| `pose_landmarker_lite.task` (Google MediaPipe) | Chair-rise pose | Apache 2.0 |
| `vosk-model-small-hi-0.22` (Alpha Cephei) | Hindi offline ASR | Apache 2.0 |

## Fonts and audio
| Asset | Use | Licence |
|---|---|---|
| Domine, Atkinson Hyperlegible Next, Nunito Sans | Headings, body, launch tagline | SIL OFL 1.1 |
| Hindi prompts, digits 1 to 9, the 3 words | Voice prompts and hearing test | Recorded by the team |

## Methods (not code)
- WHO ICOPE (Integrated Care for Older People) Step 1 screening, WHO 2019 handbook.
- Five times sit-to-stand, digits-in-noise: see `docs/PRD.md` for sources.
