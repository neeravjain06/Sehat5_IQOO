# Sehat5

**Catch the decline, not the fall.**

Sehat5 is an Android app that turns a phone into the WHO ICOPE Step 1 screen for older adults. The check takes about five minutes and is guided by voice in Hindi. It looks at all six capacities ICOPE covers (mobility, memory, hearing, vision, mood and vitality) using only the phone's own camera, microphone and speaker. The app has no internet permission, so everything stays encrypted on the phone. The family hears about a decline only when it lasts, measured against the person's own usual level, never after one bad day.

**Team Agentic Chaos (1032)** · iQOO Builders Cup 2026 · HealthTech · Round 2 prototype

| | |
|---|---|
| **Download the APK** | [Releases → `sehat5-round2.apk`](https://github.com/neeravjain06/Sehat5_IQOO/releases/latest) (Android 9+, 64-bit ARM, ~137 MB) |
| **Round 1 web demo** | [sehat5.vercel.app](https://sehat5.vercel.app) |
| **Try it in 1 minute** | Install → finish the short setup → Settings → Demo data → open results for "Amma, 72" |

> Sehat5 is a screening aid, not a diagnosis. Anything it flags is a reason to see a doctor or the local ASHA.

<p align="center">
  <img src="docs/images/home.jpg" width="15%" alt="Home screen with next check and today's medicines">
  <img src="docs/images/check-step-hindi.jpg" width="15%" alt="Chair-rise safety gate in Hindi with the STOP button">
  <img src="docs/images/results.jpg" width="15%" alt="Results: standing up needs attention, with a trend against the usual level">
  <img src="docs/images/alert-preview.jpg" width="15%" alt="Message to the family, previewed before sending">
  <img src="docs/images/asha-referrals.jpg" width="15%" alt="ASHA referral list with counts for the last 30 days">
  <img src="docs/images/your-data-hindi.jpg" width="15%" alt="Your data screen in Hindi showing that the app cannot use the internet">
</p>
<p align="center"><sub>Real app screens recorded on an emulator with demo data (hence the "Demo data" banner): Home · a check step in Hindi with STOP · Results · family message preview · ASHA referral list · Your data</sub></p>

---

## Contents
- [The problem](#the-problem)
- [What the check does](#what-the-check-does)
- [Beyond the check](#beyond-the-check)
- [Privacy and safety](#privacy-and-safety)
- [How it works](#how-it-works)
- [Install and try it](#install-and-try-it)
- [Build from source](#build-from-source)
- [Repository layout](#repository-layout)
- [Testing and results](#testing-and-results)
- [Limitations](#limitations)
- [Business](#business)
- [Docs](#docs) · [Team](#team) · [Sources](#sources)

## The problem
In India, older people usually reach a doctor after a fall, but the decline starts months earlier: standing up gets slower, memory slips, and speech gets harder to follow in a noisy room. WHO's ICOPE Step 1 screen is designed to catch exactly this. On paper, though, a health worker has to administer it, and one visit is a single snapshot with nothing to compare against. India has 149 million people aged 60+ (2022), and that number is projected to reach 347 million by 2050 (UNFPA, *India Ageing Report 2023*).

Sehat5 measures what the paper screen only asks about, repeats the check weekly on the phone the family already has, and compares each person with their own usual level.

## What the check does
There are nine spoken steps, and every one has a caption and a tap answer on screen. A STOP button is always visible.

| # | Step | Capacity | How the phone measures it |
|---|---|---|---|
| 1 | Quiet room | (setup) | 2 s of microphone level; nothing is stored |
| 2 | Three words | Memory | Three new words each check (a plant, a household thing, a food) to remember for later |
| 3 | Standing up | Mobility | After a safety gate, the camera tracks pose, then counts and times 5 chair rises; leg power comes from the published Alcázar equation |
| 4 | Hearing | Hearing | Hindi digits-in-noise test on earphones with an adaptive staircase; shown as a trend, never a grade |
| 5 | Mood | Mood | The two ICOPE questions, answered हां / नहीं by voice or tap |
| 6 | Appetite and weight | Vitality | The two ICOPE questions, plus a weekly weight (WHO flag if more than 3 kg is lost in 3 months) |
| 7 | Grip *(experimental)* | (vitality, unscored) | Seated: the phone buzzes while the person holds it lightly, then squeezes hard, 3 times. It is skippable and labelled Experimental. It failed its trial, so no number is shown and it never changes a result |
| 8 | Eyesight | Vision | The ICOPE eye question |
| 9 | Remembering | Memory | Recall of the three words, plus the month, weekday and place |

**Scoring.** Each result is compared with the WHO ICOPE cut-offs and with the person's own baseline: the median of their first 3 valid checks, which then stays fixed rather than rolling. Each capacity is marked **OK**, **Watch**, **Needs attention** or **Not done**. "Needs attention" fires only when a change has lasted across checks at least a week apart, so one bad day never raises an alarm. A deliberate stop is saved as "not done", never as a decline.

## Beyond the check
- **Two modes.** *Family mode* tells one relative, and only about a sustained decline, through a message the user reads first and sends themselves (SMS to the saved contact, or any app). *ASHA mode* holds many elders on one phone, each with their own consent. Because ASHA visits are infrequent, anyone with a WHO flag goes on the referral list straight away. The ASHA taps "saw the doctor" to close a referral, and the list counts checks, minutes per check and referrals sent and completed, with demo people never counted.
- **Family link without a server.** A one-time code (a 128-bit AES key) pairs a family member's phone. The elder's phone then shares sealed AES-GCM update files through any chat app, and the family phone opens them read-only. An ASHA's phone can import the same files.
- **Doctor sheet.** One tap makes a one-page PDF in English or Hindi. It lists each capacity's status and last three results, any WHO flag, the medicine list and a suggested ICOPE Step 2 assessment.
- **Medicines.** Family or the ASHA enters names and times once. The elder hears a spoken reminder and taps "ले ली" or says हां. Holding a strip up to the camera reads its printed expiry date aloud. With five or more medicines a day, the app suggests a medicine review with the doctor. It never gives dosing advice.
- **Helper bear and SOS.** "Need help?" opens a short menu and then points at the right button. SOS counts down from 5 s, texts one or two family numbers and calls the first. It is the only message the app ever sends by itself, so it has its own notice and its own unticked consent.
- **Easy for elders.** Text is 24 sp or larger and buttons are at least 56 dp. There is one action per screen, and every step has "फिर से सुनें" (hear again). The app ignores its own voice, so a replayed question can't answer itself. Hindi is the default; English is available from Settings. The app also handles portrait-only use, a screen that stays on during the check, pausing on a phone call and a warning when the battery is low.

## Privacy and safety
Built for India's Digital Personal Data Protection Act 2023 and the DPDP Rules 2025 (details in [`docs/COMPLIANCE.md`](docs/COMPLIANCE.md)).

- **No internet.** The manifest *removes* the `INTERNET` permission, including any copy a library merges in. Nothing leaves the phone unless the user sends a message or file themselves.
- **Notice, then consent, then data.** A spoken and written notice lists what is kept and why, what is never kept, and the user's rights. Sharing alerts is a separate, unticked choice. Only a legally appointed guardian can agree on an elder's behalf.
- **Never stored:** camera frames, audio, location or contacts. Only derived numbers and answers are kept.
- **Encrypted at rest:** a SQLCipher database whose key is wrapped by the Android Keystore, with `allowBackup=false`.
- **See it yourself:** Settings → Your data shows live counts of what is kept, every permission the app holds, and that it cannot use the internet.
- **Rights in two taps:** stop data use, delete everything (database, key and settings at once), or export a copy as JSON.
- **Physical safety:** a safety gate before the chair test, STOP always on screen, and no pressure to retry.
- **No diagnosis language:** a unit test (`NoDiagnosisLanguageTest`) fails the build if any Hindi or English string names a condition or claims to diagnose.
- **Honest demo:** demo data carries a "Demo data" banner on every screen, and any message sent from it starts with "[DEMO, not a real person]".

## How it works
Everything runs on the phone: there is no backend, account or analytics.

```mermaid
flowchart LR
    subgraph Check["Guided check (9 steps, STOP always on screen)"]
        R[Room noise<br/>mic RMS, 2 s] --> ML[Memory: learn]
        ML --> CR[Chair rise<br/>CameraX + MediaPipe pose]
        CR --> H[Hearing<br/>digits in noise, earphones]
        H --> Q[Mood, vitality, grip, vision<br/>ICOPE questions + weekly weight;<br/>grip experimental, unscored]
        Q --> MR[Memory: recall<br/>+ orientation]
    end
    V[Offline Hindi ASR<br/>Vosk, grammar-limited] -.answers.-> ML & Q & MR
    T[Hindi TTS + captions] -.speaks.-> Check
    Check -->|Measurement rows,<br/>no frames, no audio| DB[(Encrypted DB<br/>Room + SQLCipher,<br/>Keystore-wrapped key)]
    DB --> S[Scoring engine<br/>WHO flags + own fixed baseline]
    S --> RES[Results + trends<br/>Screening aid, not a diagnosis]
    S --> FA[Family alert<br/>sustained only, user sends]
    S --> AL[ASHA referral list<br/>any WHO flag]
    RES --> PDF[Doctor sheet PDF]
    DB --> FL[Family link<br/>AES-GCM update file]
    MED[Medicines: reminders,<br/>strip expiry by OCR] --> DB
    Check -.-> P[PerfLogger<br/>battery, heat, memory, FPS]
```

| Piece | Where | How |
|---|---|---|
| Chair rise | `sensing/pose/` | MediaPipe PoseLandmarker (GPU, CPU fallback) on CameraX frames at 15 FPS. Calibrates while seated, tracks hip rise relative to thigh length and counts side-on stands. `t_stand5` gives the WHO flag (> 14 s) and leg power (Alcázar 2018). A helper-tap counter is the fallback |
| Hearing | `sensing/hearing/` | Speech-shaped noise fixed at −24 dBFS while the digits move. Weighted staircase (2 dB down, 6 dB up) over 10 triplets. Volume is locked during the test and restored afterwards |
| Voice | `core/voice/` | Vosk small Hindi model with one grammar per question and confidence ≥ 0.6. Ignores the app's own speech. A tap answer is always on screen |
| Scoring | `scoring/` | Pure Kotlin rules from PRD §6: WHO flags, a fixed own baseline, sustained-change detection and baseline resets |
| Storage | `core/data/` | Room on SQLCipher, Keystore-wrapped key, JSON export, delete-all, migrations tested v1 → v3 |
| Contracts | `core/model/` | `Measurement`, `MeasurementTest`, `ScoringEngine`: the interface between the two builders, frozen on Day 0 |

## Install and try it
1. Download `sehat5-round2.apk` from [Releases](https://github.com/neeravjain06/Sehat5_IQOO/releases/latest) on an Android 9+ phone (64-bit ARM).
2. Open it and allow "install unknown apps" for your browser or file manager.
3. The app opens in Hindi. Go through the setup: language, who is using it, consent, profile. To switch to English, use Settings → Language.
4. **To see the alert flow straight away:** Settings → Demo data. This loads three weeks of checks for "Amma, 72", whose chair-rise time has been slipping, so Results shows "Needs attention" and "Tell family" drafts a message. Turn demo data off to return to the real person.
5. **To run a real check:** tap "Start check" in a quiet room, with a chair against a wall and earphones for the hearing step.

## Build from source
Needs JDK 17+ and the Android SDK with platform 37.2. Toolchain: AGP 9.5, Kotlin 2.5 and Gradle 9.9, pinned in `gradle/libs.versions.toml`.

```bash
./scripts/fetch_models.sh                   # first time: pose model + Vosk Hindi into app/src/main/assets/models/
./gradlew testDebugUnitTest assembleDebug   # unit tests + debug APK
./gradlew installDebug                      # use a real phone: the emulator has no usable camera, mic or sensors
adb logcat -s Sehat5
```

| Task | Command |
|---|---|
| Release APK (signed with `keystore.properties`, git-ignored) | `./gradlew assembleRelease` |
| Smaller release, R8 with keep rules (115 → 82 MB, opt-in) | `./gradlew assembleRelease -Psehat5.shrink=true` |
| Device tests on an emulator (they wipe app data) | `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` |
| Lint | `./gradlew lintDebug` |
| Build, install and tail logs on a phone | `scripts/phone.sh` |
| Build without the experimental grip step | add `-Psehat5.grip=false` |

## Repository layout
```
app/src/main/java/com/team1032/sehat5/
├── check/          CheckOrchestrator: 9-step plan, progress, STOP, pause on interruptions
├── steps/          memory (learn, recall) and question steps (mood, vitality, vision)
├── sensing/        pose/ chair rise · hearing/ digits in noise · room/ noise level · grip/ (experimental)
├── scoring/        RulesScoringEngine: WHO flags, own baseline, sustained change
├── core/model/     shared contracts (Measurement, ScoringEngine)
├── core/data/      encrypted Room DB, settings, export, delete-all, family-link merge
├── core/voice/     Vosk ASR, TTS speaker, grammars, self-voice gate
├── alerts/         family alert + ASHA referral wording and sending
├── link/           family link: one-time key, sealed update files
├── meds/           medicine reminders, strip expiry reader, weekly check reminder
├── sos/            SOS countdown, texts and call
├── demo/           "Amma, 72" demo seed
├── perf/           PerfLogger: step times, battery, heat, memory, FPS
└── ui/             Compose screens (onboarding, consent, home, check, results, trends, ASHA, meds, link, guide, settings, theme)
app/src/test/       unit tests (pure Kotlin logic, scoring, demo alert, wording rules)
app/src/androidTest/ device tests (migrations, reminders, full check flow)
acceptance/         raw phone runs (CSV + perf JSON), failures included
design/             UI handoff (colours, artwork, screenshots) and launch-screen spec
docs/               product, technical and compliance docs; images/ for this README; team/ for how we worked
scripts/            fetch_models.sh, phone.sh, acceptance_report.py, sync.sh, voice/ grammar tools
tools/dev/          laptop-only dev helper, not in the APK
```

## Testing and results
- **Unit tests:** 355 tests (`./gradlew testDebugUnitTest`) cover scoring rules, the sit-to-stand detector, the hearing staircase, expiry parsing, consent and data rights, wording rules (no diagnosis words in either language) and `DemoSeedTriggersAlertTest`, which guards the demo alert. There are also random walks over the check flow and 10,000 random histories run through the scoring engine.
- **Chair-rise detector:** Monte Carlo on 120 synthetic elders (jitter, dropout, 8 to 15 FPS, up to 45° off side-on). Every rep was counted correctly; the worst `t_stand5` error was 0.37 s against a ±0.5 s target.
- **Phones:** OnePlus 7T (Snapdragon 855+, Android 12) ran 2 full checks with 5 of 5 chair rises counted each time, about 30 ms per pose frame on the GPU, peak memory 435 MB and no thermal throttling. OnePlus 9 Pro (Android 14) ran a full check in airplane mode.
- **16 KB pages:** all 9 native libraries pass the zip and ELF alignment checks, so the app loads on Android 15+ phones with 16 KB pages.
- **Acceptance tables:** [`docs/RESULTS.md`](docs/RESULTS.md) is generated by `scripts/acceptance_report.py` from the raw runs in [`acceptance/`](acceptance/). It includes the failures: grip 0 of 10 (FAIL, so grip runs unscored) and the APK at 137 MB against a 120 MB target.

## Limitations
- **Not clinically validated.** So far the only testing is the team's own phone runs. Sehat5 is a screening aid, not a diagnosis.
- **Hearing** is shown only as a trend against the person's own usual level, with no pass/fail cut-off until pilot data sets one. The test uses 10 triplets and Hindi digits rendered by the phone's TTS, not studio recordings.
- **Grip** is in the check as an experimental step, but it failed the 10-trial check (PRD §5.6), so it shows no number and never affects results or alerts.
- **English** answers are tap-only, because voice is Hindi only (an English model would add about 40 MB).
- **APK size** is 137 MB with models. The R8 build is 82 MB but needs a full chair-rise run on a phone before it ships.
- **Phones:** 64-bit ARM (`arm64-v8a`), Android 9 or later. No budget phone has been tested yet.

## Business
- **Who pays:** families through a monthly subscription; public-health programmes per screen or per ASHA device (on phones ASHAs already carry); insurers and CSR programmes funding early-risk screening.
- **Cost per check:** about ₹0 at the margin, with no extra hardware and no cloud inference.
- Price points are hypotheses, to be tested with family interviews before quoting them. See [`docs/POSITIONING.md`](docs/POSITIONING.md).

## Docs
| Doc | What's in it |
|---|---|
| [`docs/PRD.md`](docs/PRD.md) | Scope (P0/P1/P2), acceptance criteria, scoring and alert rules |
| [`docs/TECH_STACK.md`](docs/TECH_STACK.md) | Libraries, architecture, contracts, algorithms, build gotchas |
| [`docs/COMPLIANCE.md`](docs/COMPLIANCE.md) | DPDP privacy, physical safety, claims wording |
| [`docs/RESULTS.md`](docs/RESULTS.md) | Acceptance and performance results from real phones |
| [`docs/UI_SCREEN_MAP.md`](docs/UI_SCREEN_MAP.md) | Every screen and feature, from the code |
| [`docs/POSITIONING.md`](docs/POSITIONING.md) | Where Sehat5 fits against paper ICOPE, apps, wearables and clinics |
| [`docs/team/`](docs/team/) | How we built it: folder ownership and day plan, video plan |
| [`THIRD_PARTY.md`](THIRD_PARTY.md) | Libraries, models, fonts and their licences |
| [`SYNC.md`](SYNC.md) | Live notebook between the two builders (log, decisions) |

## Team
**Team Agentic Chaos (1032):** Sahil Sadhwani (team lead) and Neerav Jain. All app code was written during the iQOO Builders Cup (16 to 20 December 2026). Privacy questions: sahilsadhwani25@gmail.com.

## Sources
- WHO. *Integrated care for older people (ICOPE): guidance for person-centred assessment and pathways in primary care.* 2019. Step 1 screening, adapted.
- UNFPA India and IIPS. *India Ageing Report 2023.*
- Alcázar J. et al. The sit-to-stand muscle power test: an easy, inexpensive and portable procedure to assess muscle power in older people. *Experimental Gerontology*, 2018.
- Tele-MANAS, the national tele-mental-health helpline: 14416.
