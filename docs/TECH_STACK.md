# Sehat5: Tech Stack and Architecture, final

## 1. Platform
- Android only. `minSdk 28` (MediaPipe tasks-vision 1.4 requires it), `targetSdk` and `compileSdk` on the latest stable. `arm64-v8a` (add `armeabi-v7a` only if the budget phone needs it).
- Kotlin, Jetpack Compose (Material 3), single activity, Navigation Compose.
- MVVM (ViewModel plus StateFlow), coroutines and Flow.
- Manual DI through `AppContainer`; no Hilt.
- Package `com.team1032.sehat5`. (Avoid an `in.` prefix, because `in` is a Kotlin keyword.)
- Pin the latest stable versions in `gradle/libs.versions.toml`.
- The activity is portrait-locked, and keeps the screen on during the check with `FLAG_KEEP_SCREEN_ON`.

## 2. Libraries and models
| Need | Choice | Notes |
|---|---|---|
| Camera | CameraX (`core`, `camera2`, `lifecycle`, `view`) | `ImageAnalysis`, KEEP_ONLY_LATEST, RGBA, 640×480; skip frames to cap at 15 FPS |
| Pose | MediaPipe Tasks Vision `PoseLandmarker` (`com.google.mediapipe:tasks-vision`) | `LIVE_STREAM`, `pose_landmarker_lite.task`; GPU delegate first, CPU fallback |
| Offline ASR | Vosk Android (`com.alphacephei:vosk-android`, which pulls in JNA) with `vosk-model-small-hi-0.22` (about 45 MB, about 300 MB RAM) | **Grammar-limited only.** Load once in the background at app start. Unpack from assets on first run with a progress bar |
| Voice prompts | Recorded Hindi and English prompts (`res/raw/*.ogg`); `TextToSpeech` as a fallback | Captions for every prompt |
| DIN audio | `AudioTrack`, PCM float, 16 kHz mono | Fixed speech level; noise scaled for SNR |
| Mic level | `AudioRecord`, 2 s RMS | Nothing stored |
| Storage | Room (KSP) on SQLCipher (`net.zetetic:sqlcipher-android`, `SupportOpenHelperFactory`), plus DataStore | Passphrase wrapped with an Android Keystore AES-GCM key |
| Background | WorkManager | Reminder (P1); vivo/iQOO battery optimisation may kill it, so test |
| Charts | Compose `Canvas` | No chart dependency |
| Grip (P1) | `Vibrator`/`VibratorManager` (`VibrationEffect`), accelerometer at the fastest rate | Above 200 Hz on Android 12+ needs `HIGH_SAMPLING_RATE_SENSORS` |
| Perf | `BatteryManager` (+ `ACTION_BATTERY_CHANGED` temperature), `PowerManager.currentThermalStatus` (API 29+), `Debug.getPss()` | JSON export |
| On-device LLM (P2) | **LiteRT-LM Android (Kotlin) API** with `litert-community/Gemma3-1B-IT` (`.litertlm`, about 530 MB, Gemma licence) | The MediaPipe LLM Inference API is maintenance-only, so don't use it. Side-load the model with adb. Only after the camera steps |
| Fonts | Domine and Atkinson Hyperlegible Next (OFL), bundled TTFs | No downloadable fonts (offline) |

The team's USD 50 of AI credits are for development help only, not the app's core flow.

## 3. Architecture
```
Compose screens ─▶ ViewModels ─▶ CheckOrchestrator ─▶ MeasurementTest steps
                                   │   (room · memory · pose · hearing · questions · recall · grip)
                                   ▼            │ List<Measurement>
                         Repositories (Room + SQLCipher) ◀──┘
                                   │
                                   ▼
                ScoringEngine (pure Kotlin) ─▶ CapacityAssessment + AlertDecision
                                   │
                                   ▼
             AlertComposer ─▶ share sheet (user confirms)   ·   Referral list (ASHA)
PerfSink ◀── every step (battery, thermal, memory, FPS, latency, step time)
```

## 4. Repo layout and ownership
```
sehat5/
├── CLAUDE.md · README.md · THIRD_PARTY.md
├── scripts/fetch_models.sh            # downloads models; models are not committed (or use Git LFS)
├── docs/  PRD.md · TECH_STACK.md · COMPLIANCE.md · BUILD_SPLIT.md · prompts_hi.md
└── app/src/main/
    ├── java/com/team1032/sehat5/
    │   ├── App.kt · AppContainer.kt · MainActivity.kt
    │   ├── core/model/           SHARED contracts (both)
    │   ├── core/data/            Room + SQLCipher, keystore, repos, export      [Sahil]
    │   ├── core/voice/           prompt player, TTS fallback, Vosk + grammars    [Sahil]
    │   ├── ui/theme · onboarding · consent · home · check · results
    │   │   trends · asha · settings                                            [Sahil]
    │   ├── check/                CheckOrchestrator                               [Sahil]
    │   ├── steps/memory · steps/questions                                        [Sahil]
    │   ├── alerts/               AlertComposer + share intent                    [Sahil]
    │   ├── demo/                 seeder + banner                                 [Sahil]
    │   ├── sensing/room/         noise level                                     [Neerav]
    │   ├── sensing/pose/         CameraX, PoseLandmarker, detector, safety gate,
    │   │                         helper-tap fallback, fixture recorder (debug)   [Neerav]
    │   ├── sensing/hearing/      DIN engine, mixer, earphone check, keypad step  [Neerav]
    │   ├── sensing/grip/         grip index (P1)                                 [Neerav]
    │   ├── scoring/              WHO cut-offs, baseline, rules, Thresholds.kt    [Neerav]
    │   └── perf/                 PerfLogger + Diagnostics screen                 [Neerav]
    ├── assets/models/  pose_landmarker_lite.task · vosk-model-small-hi-0.22/
    └── res/raw/        prompt_*.ogg · digit_hi_*.wav · noise_ssn.wav
```

## 5. Shared contracts (`core/model/`): frozen at the end of Day 0
```kotlin
enum class Mode { FAMILY, ASHA }
enum class Capacity { MOBILITY, COGNITION, HEARING, VISION, MOOD, VITALITY }
enum class Status { OK, WATCH, NEEDS_ATTENTION, NOT_DONE }

data class Person(val id: Long, val name: String, val age: Int, val sex: String,
    val heightCm: Int?, val weightKg: Double?, val chairCm: Int = 45,
    val consentAt: Long?, val guardianName: String? = null, val isDemo: Boolean = false)

data class Measurement(
    val personId: Long, val sessionId: Long, val capacity: Capacity,
    val metric: String,  // sts_time_s · sts_full_time_s · sts_rises · sts_power_w · sts_power_wkg ·
                         // din_srt_db · recall_words · orientation_correct · mood_yes · vitality_yes ·
                         // grip_index · noise_dbfs
    val value: Double, val unit: String,
    val whoFlag: Boolean?,          // null = this metric has no WHO cut-off
    val quality: Float,             // 0..1
    val notDone: Boolean = false, val notDoneReason: String? = null,  // "stop" | "skip" | "tracking" | "safety"
    val takenAt: Long, val rawJson: String? = null)  // derived numbers only, never media

data class CapacityAssessment(val capacity: Capacity, val status: Status,
    val baseline: Double?, val latest: Double?, val deltaPct: Double?, val reasonKey: String)

data class AlertDecision(val familyAlert: Boolean, val ashaReferral: Boolean,
    val capacities: List<Capacity>, val reasonKeys: List<String>)

interface MeasurementTest {
    val id: String
    @Composable fun Run(person: Person, perf: PerfSink,
                        onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit)
}
interface ScoringEngine {
    fun assess(history: List<Measurement>, now: Long): List<CapacityAssessment>
    fun decide(history: List<Measurement>, mode: Mode, now: Long): AlertDecision
}
interface Asr { suspend fun listen(grammar: List<String>, timeoutMs: Long): AsrResult }  // Sahil implements
data class AsrResult(val text: String?, val confidence: Float)
interface PerfSink { fun mark(step: String, extra: Map<String, Number> = emptyMap()) }  // Neerav implements
```
Room tables: `person`, `check_session` (id, personId, startedAt, durationS, perfJson, isDemo), `measurement`, and `baseline_reset` (personId, metric, at).

## 6. Manifest and build
- Permissions: `CAMERA`, `RECORD_AUDIO`, `VIBRATE`, `HIGH_SAMPLING_RATE_SENSORS` (grip only: debug builds and `-Psehat5.grip=true` release builds), `POST_NOTIFICATIONS` (P1). Ask for each when first needed, with a Hindi explanation.
- Add `<uses-permission android:name="android.permission.INTERNET" tools:node="remove"/>`.
- `android:allowBackup="false"`, with `dataExtractionRules` excluding everything.
- Release: `isMinifyEnabled = false`, `isShrinkResources = false`, signed with the team keystore.

## 7. Algorithms

### 7.1 Chair-rise detector (`SitToStandDetector`, pure Kotlin)
- **Input:** 33 landmarks per frame (x, y, visibility). Use the side (left or right) with the higher hip, knee and ankle visibility.
- **Seated calibration** (2 s still): `hipY_seat` (median) and `thigh = |hip − knee|` (pixels; the thigh is roughly horizontal when seated).
- **Signals:**
  - `rise = (hipY_seat − hipY) / thigh` (image y points down; about 0 seated, about 0.8 to 1.0 standing)
  - knee angle (hip–knee–ankle)
  - EMA smoothing with α 0.3
- **States** with hysteresis (tunable in `DetectorConfig`):
  - STANDING when `rise > 0.65` **and** knee angle > 145°
  - SITTING when `rise < 0.25`
  - The relaxed angle handles elders who can't fully straighten their knees.
- **Events:**
  - SITTING→STANDING is a rise; the 5th one marks `t_stand5`
  - the next STANDING→SITTING marks `t_full5`
  - no state change for 10 s → "not completed"
  - more than 2 s with hip, knee or ankle visibility under 0.5 → pause prompt; more than 10 s → `NOT_DONE` (tracking)
- **WHO flag:** `t_stand5 > 14 s` or not completed.
- **Leg power** (Alcázar et al., 2018, *Exp Gerontol* 112:38–43; it uses the time for 5 full repetitions):
  `P_mean (W) = 0.9 · m · g · (0.5 · height_m − chair_m) / (t_full5 · 0.1)` and `P_rel = P_mean / m`. Skip if height or weight is unknown.
- **Helper-tap fallback:** a big button; each tap is a rise. Time and flag only, `quality=0.5`.
- **Tests:**
  - JSON fixtures recorded with a debug-only "Record fixture" button (landmarks only)
  - 10 or more normal runs, plus partial stands, leaving the frame, using arms, not straightening the knees, and stopping after 3 rises

### 7.2 Digits in noise (`sensing/hearing`)
- **Digits:** record 1 to 9 in Hindi in one clear voice. **Exclude शून्य (0)** because it is much longer. Trim, then RMS-equalise.
- **Pilot check:** if any digit is almost always heard correctly in noise, drop it and show only the digits in use.
- **Noise:** white noise filtered to the digits' average spectrum (speech-shaped). Speech at a fixed −25 dBFS RMS; noise scaled to the target SNR; SNR clamped to [−20, +10] dB so nothing clips.
- **Volume:** before the test, set `STREAM_MUSIC` to a fixed level (for example 60% of max); restore it afterwards.
- **Staircase:** start at 0 dB, 2 dB steps, 20 triplets. SRT = mean SNR of triplets 5 to 20.
- **Earphones:** `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` for wired, USB or BT A2DP. With none, speaker mode with `quality 0.5`.
- **Tests:** the staircase with scripted answers, the SRT maths, and the clamp.

### 7.3 Room check (`sensing/room`)
2 s `AudioRecord` RMS → dBFS. Above the threshold (tune on Day 1; start around −35 dBFS), apply the quality penalty to ASR and DIN for this session.

### 7.4 Grip, vibration damping (`sensing/grip`, P1)
- Requires `hasAmplitudeControl()`. Play a constant 2 s vibration and sample the accelerometer at the fastest rate.
- High-pass each axis at 20 Hz, then take the RMS over all three (filtering the magnitude would lose any shaking at right angles to gravity). `gripIndex = 1 − RMS_squeeze / RMS_light`, median of 3 trials.
- This is a relative index only. Related research: UC San Diego preprint (Dec 2025), pinch force from motor plus IMU damping.
- In the check only with `-Psehat5.grip=true`. Until the PRD §5.6 trial passes on the test phone, rows are saved with quality 0.4, below `Thresholds.MIN_QUALITY`, so grip can't reach a result or an alert.

### 7.5 Scoring (`scoring`, pure Kotlin, 100% rule coverage)
Implement PRD §6 exactly; constants go in `Thresholds.kt`. Include `DemoSeedTriggersAlertTest`, which uses the same seed function as `demo/`.

### 7.6 Voice layer (`core/voice`)
- **Every grammar word must exist in the model vocabulary.** Check against the model's `graph/words.txt` (or equivalent) on Day 0, and use the spelling the model knows (for example दरवाजा without the nukta, if that's what's listed). Vosk ignores unknown grammar words.
- Each grammar list includes `[unk]`. Accept only results with confidence ≥ 0.6; otherwise reprompt once, then show the tap grid.
- The ASR is never active during camera steps, except P1 voice stop (enable only if FPS stays at 15 or above).

### 7.7 Security and data rights (`core/data`)
- 32-byte passphrase generated once, AES-GCM wrapped by Keystore, stored in DataStore.
- **Delete all:** close the DB, delete the DB files and the key, clear DataStore, restart onboarding.
- **Export my data:** a JSON summary of the profile, measurements and alerts sent, through the share sheet.

### 7.8 PerfLogger (`perf`)
Step start and end: battery %, temperature (°C), thermal status, PSS, pose FPS and mean inference ms, ASR latency, step time. Saved as `perfJson` per session, with a Diagnostics screen and export.

## 8. Assets (humans, Days 0 to 1)
- `docs/prompts_hi.md`: about 30 prompt lines in Hindi and English.
- Record prompts, digits 1 to 9 and the 3 words in one clear voice, in a quiet room, with the phone mic about 15 cm away. Export 16 kHz mono; digits as WAV, prompts as OGG.
- `scripts/fetch_models.sh` pulls `pose_landmarker_lite.task` and `vosk-model-small-hi-0.22`.

## 9. Native-library checks (Day 0) and final-round notes
- **16 KB pages:** Android 15+ devices can use 16 KB memory pages, and native libraries that aren't 16 KB-aligned can fail to load there.
  - Build a debug APK and open **APK Analyzer**: check the alignment column for MediaPipe, Vosk, JNA and SQLCipher `.so` files.
  - Run `adb shell getconf PAGE_SIZE` on each test phone, and on the iQOO 16 at the final.
  - If a library is unaligned **and** a phone reports 16384: update to the latest library version first. Otherwise fall back to Android's on-device `SpeechRecognizer` (Hindi offline pack) for ASR.
- **Final (iQOO 16):** LiteRT-LM with Gemma 3 1B, loaded only after camera steps; NPU or GPU tuning. HackTracker records performance from handover to build freeze with no live view, so keep PerfLogger running to know our own numbers.
