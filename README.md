# Sehat5

**Catch the decline, not the fall.**

Sehat5 turns any Android phone into the WHO ICOPE Step 1 screen for older adults. In about five minutes, guided by voice in Hindi, it checks all six capacities ICOPE looks at (mobility, memory, hearing, vision, mood, vitality), using only the phone's own sensors. It runs fully offline, keeps everything encrypted on the phone, and tells the family only when a decline persists against the person's own usual level, never after one bad day.

Team Agentic Chaos (1032), iQOO Builders Cup 2026, HealthTech. Round 2 prototype.

> Sehat5 is a screening aid, not a diagnosis. Anything it flags is a reason to see a doctor or the local ASHA.

## What the check does
| Step | Capacity | How the phone measures it |
|---|---|---|
| Quiet room | (setup) | 2 s of mic level, nothing stored |
| Three words | Memory | Three new words each check (one plant, one household thing, one food), to remember for later |
| Standing up | Mobility | Camera pose counts and times 5 chair rises; leg power from the published Alcázar equation |
| Hearing | Hearing | Hindi digits-in-noise test on earphones, adaptive |
| Mood | Mood | The two ICOPE questions, answered हां / नहीं by voice or tap |
| Appetite and weight | Vitality | A weekly weight (tap +/-; WHO flag on > 3 kg lost in 3 months) and the two ICOPE questions |
| Eyesight | Vision | The ICOPE eye question, answered हां / नहीं by voice or tap |
| Remembering | Memory | Recall of the three words, plus month, weekday and place |

Results are compared with WHO ICOPE cut-offs and with the person's own baseline (the median of their first 3 valid checks). Status per capacity is OK, Watch, Needs attention or Not done (PRD §6).

**Medicines.** Family or the ASHA lists the medicine names and times once. The elder then hears a spoken reminder and taps "ले ली" or says हां. Holding the back of a strip to the camera reads its printed expiry date aloud (expired → "ask the chemist"). With 5 or more medicines a day, Sehat5 suggests a medicine review with the doctor. It never gives medicine advice.

**For the doctor.** One tap makes a one-page PDF, in English or Hindi, to show at a clinic: each capacity's status and last three results, any WHO flag, the medicine list, and a suggested ICOPE Step 2 assessment for what was flagged. Nothing leaves the phone unless you send it.

**Easy for the elder.** Every step of the check has a "फिर से सुनें" (hear again) button (not during the room and hearing tests, which use the mic and earphones), and the app ignores its own voice so a replayed question can't answer itself. In Family mode a gentle reminder rings on the morning the weekly check is due, and Home shows "next check in N days".

**Two modes.** Family mode alerts a relative only on a sustained decline, through a message the user previews and sends (SMS to the saved contact, or any app). ASHA mode holds many elders on one phone, each with their own consent, and puts anyone with a WHO flag on the referral list straight away, because ASHA visits are infrequent. The ASHA marks "saw the doctor" to close a referral, and the list shows what the phone has done (elders checked, checks done, minutes per check, referrals sent and completed) for the last 30 days and all time, with demo people never counted.

## Privacy and safety
Built to India's Digital Personal Data Protection Act 2023 and DPDP Rules 2025 (details in [`docs/COMPLIANCE.md`](docs/COMPLIANCE.md)).
- **No internet.** The app removes the `INTERNET` permission, so nothing can leave the phone except a message the user sends themselves. Its full permission list is: camera, microphone, vibration, high-rate motion sensors (grip, P1), notifications, and "run at startup" (so medicine and weekly check reminders survive a phone restart).
- **Notice before consent, before any data.** A spoken and written notice lists each item kept and why, what is never kept, and the user's rights. Agreeing is a clear tap; sharing alerts is a separate, unticked choice. If someone else is helping, only a legally appointed guardian can agree on the elder's behalf.
- **Never stored:** camera frames, audio, location, the contact list. Only derived numbers and answers.
- **Encrypted:** SQLCipher database whose key is wrapped by the Android Keystore. Cloud backup and device transfer are turned off.
- **See it yourself:** Settings → Your data shows, live from the phone, what is kept (counts per kind), where, what is never kept, every permission the app holds, and that it cannot use the internet.
- **Rights in two taps:** stop data use, delete everything (database, key and settings at once), or save a copy of everything held (JSON).
- **Physical safety:** a safety gate before the chair test, a STOP button always on screen, and a stop is saved as "not done", never as a decline. Nobody is pushed to retry.
- **No diagnosis language:** an automated test (`NoDiagnosisLanguageTest`) fails the build if any Hindi or English string names a condition or claims to diagnose.
- **Honest demo:** demo data ("Amma, 72") carries a "Demo data" banner on every screen.

## Run it
Needs JDK 17+ and the Android SDK with platform 37.2.
```bash
./scripts/fetch_models.sh        # first time: pose model + Vosk Hindi into app/src/main/assets/models/
./gradlew testDebugUnitTest assembleDebug
./gradlew installDebug           # use a real phone: the emulator has no usable camera, mic or sensors
adb logcat -s Sehat5
```
To try the alert flow without doing checks: Settings → Turn on demo mode.

## Business
- **Scale:** India had 149 million people aged 60+ in 2022, projected to reach 347 million by 2050 (UNFPA, *India Ageing Report 2023*).
- **Who pays:** families (a monthly subscription), public-health programmes (per screen or per ASHA device, on phones ASHAs already carry), and insurers or CSR programmes funding early-risk screening.
- **Cost per check:** about ₹0 at the margin. No extra hardware and no cloud inference.
- Price points are hypotheses we will test with family interviews before quoting them.

## Architecture
Everything runs on the phone. There is no server and no INTERNET permission.

```mermaid
flowchart LR
    subgraph Check["Guided check (check/, 8 steps, STOP always on screen)"]
        R[Room noise<br/>mic RMS, 2 s] --> ML[Memory: learn]
        ML --> CR[Chair rise<br/>CameraX + MediaPipe pose]
        CR --> H[Hearing<br/>digits in noise, earphones]
        H --> Q[Mood, vitality, vision<br/>ICOPE questions + weekly weight]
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

| Piece | Where | Notes |
|---|---|---|
| Chair rise | `sensing/pose/` | Seated calibration, hip rise relative to thigh length, counts side-on stands; `t_stand5` gives the WHO flag (> 14 s), `t_full5` gives leg power (Alcázar 2018); helper-tap fallback |
| Hearing | `sensing/hearing/` | Speech-shaped noise fixed at −24 dBFS, digits move; weighted staircase (2 dB down, 6 dB up); volume locked and restored |
| Voice | `core/voice/` | Vosk small Hindi model, one grammar per question, confidence ≥ 0.6, ignores the app's own voice; a tap answer is always on screen |
| Scoring | `scoring/` | PRD §6: baseline = median of the first 3 valid checks (fixed, not rolling); NEEDS ATTENTION only when a change is sustained |
| Contracts | `core/model/` | `Measurement`, `MeasurementTest`, `ScoringEngine`, frozen on Day 0 |

## Acceptance and performance
Results from real phones are in [`docs/RESULTS.md`](docs/RESULTS.md). They are generated by `scripts/acceptance_report.py` from the raw runs in [`acceptance/`](acceptance/), failures included.

Checked so far:
- **16 KB pages:** all 9 native libraries (MediaPipe, Vosk, JNA, SQLCipher, ML Kit OCR and AndroidX) pass, both in the zip (`zipalign -c -P 16`) and in their ELF LOAD segments (16384). The app loads on Android 15+ phones that use 16 KB pages.

## Limitations (Round 2)
- **Hearing** is shown only as a trend against the person's own usual level. There is no pass/fail cut-off until pilot data sets one. The test uses 10 triplets (PRD said 20) and Hindi digits rendered by the phone's TTS, not studio recordings.
- **Grip** is experimental and off by default. It stays off until the 10-trial check in PRD §5.6 passes.
- **English** answers are tap-only. Voice answers are Hindi only, because an English model adds about 40 MB.
- **Validation** so far is the team's own phone runs ([`docs/RESULTS.md`](docs/RESULTS.md)), not a clinical study. Sehat5 is a screening aid, not a diagnosis.
- **Phones:** 64-bit ARM (`arm64-v8a`), Android 9 or later. A 32-bit-only phone (some Android Go models) cannot install it.

## Docs
- [`docs/PRD.md`](docs/PRD.md): scope, acceptance criteria, scoring and alert rules
- [`docs/TECH_STACK.md`](docs/TECH_STACK.md): architecture, contracts, algorithms
- [`docs/COMPLIANCE.md`](docs/COMPLIANCE.md): DPDP privacy, physical safety, claims wording
- [`docs/BUILD_SPLIT.md`](docs/BUILD_SPLIT.md): who owns what, day plan
- [`SYNC.md`](SYNC.md): live status between the two builders
- [`THIRD_PARTY.md`](THIRD_PARTY.md): libraries, models and licences

## Sources
- WHO. *Integrated care for older people (ICOPE): guidance for person-centred assessment and pathways in primary care.* 2019. Step 1 screening, adapted.
- UNFPA India and IIPS. *India Ageing Report 2023.*
- Alcázar J. et al. The sit-to-stand muscle power test: an easy, inexpensive and portable procedure to assess muscle power in older people. *Experimental Gerontology*, 2018.
- Tele-MANAS, the national tele-mental-health helpline: 14416.
