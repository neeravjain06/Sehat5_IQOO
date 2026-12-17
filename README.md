# Sehat5

**Catch the decline, not the fall.** An Android app that runs the WHO ICOPE Step 1 elder health screen in about five minutes with the phone's own sensors: chair rises (camera pose), digits-in-noise hearing, memory recall, mood and vitality questions, and an experimental grip index. It runs fully offline, is voice-guided in Hindi, keeps data encrypted on the phone, and alerts the family only on a sustained decline against the person's own baseline.

Team 1032, iQOO Builders Cup 2026, HealthTech. Round 2 prototype.

> Screening aid, not a diagnosis.

## Run it
Needs JDK 17 and the Android SDK (compile SDK 37).
```bash
./scripts/fetch_models.sh        # first time: pose model + Vosk Hindi into app/src/main/assets/models/
./gradlew testDebugUnitTest assembleDebug
./gradlew installDebug           # on a real phone; the emulator has no usable camera, mic or sensors
adb logcat -s Sehat5
```

## Docs
- [`docs/PRD.md`](docs/PRD.md): scope, acceptance criteria, scoring and alert rules
- [`docs/TECH_STACK.md`](docs/TECH_STACK.md): architecture, contracts, algorithms
- [`docs/COMPLIANCE.md`](docs/COMPLIANCE.md): DPDP privacy, physical safety, claims wording
- [`docs/BUILD_SPLIT.md`](docs/BUILD_SPLIT.md): who owns what, day plan
- [`SYNC.md`](SYNC.md): live status between the two builders
- [`THIRD_PARTY.md`](THIRD_PARTY.md): libraries, models and licences

Architecture, acceptance and performance tables, privacy and safety, business and sources sections are filled in on Day 3 and 4.
