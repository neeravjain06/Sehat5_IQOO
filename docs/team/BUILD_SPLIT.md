# Sehat5: Two-Person Build Split (Round 2, Dec 16 to 20), final

Each person runs their own Claude Code session on their own branch, inside their own folders. They meet only at `core/model/`. Sahil is the integration owner and merges into `main`.

| | **Neerav: sensing, scoring and performance** | **Sahil (lead): app, voice, privacy and story** |
|---|---|---|
| Owns | `sensing/room`, `sensing/pose` (detector, safety gate, helper-tap, fixture recorder), `sensing/hearing` (DIN, earphone check), `sensing/grip`, `scoring`, `perf` (with Diagnostics) | `core/data` (encryption, delete, export), `core/voice` (`Asr`, prompts, grammars), `ui/*` (with consent), `check`, `steps/memory`, `steps/questions`, `alerts`, `demo` |
| Implements | `ScoringEngine`, `PerfSink`, pose, hearing and room `MeasurementTest`s | `Asr`, the memory and question `MeasurementTest`s, `CheckOrchestrator` |
| P1 | Grip index, voice stop (using Sahil's `Asr`), budget-phone tuning | ASHA multi-profile, vision question, reminder |
| README | Architecture, algorithms, acceptance and performance tables | Overview, privacy and safety, business, sources, how to run |
| Video | Real chair-rise, DIN and grip footage; airplane mode with Diagnostics on both phones | Amma demo story, consent, delete and stop shots, edit, voiceover, submission |
| Branch | `feat/sensing` | `feat/app` |

**Shared:** contracts (Day 0), Hindi recordings, integration (Day 3), acceptance runs, usability test.

## Day plan
Code freeze is Dec 20 at 12:00 unless the portal says otherwise.

### Day 0: Tue Dec 16, tonight (together, about 3 h)
- [ ] **Both:** confirm the Round 2 deliverables and deadline on the portal or by email. Pick the main and budget test phones, and note each one's model, RAM, Android version and `adb shell getconf PAGE_SIZE`.
- [ ] **Sahil:** create a private repo; the Gradle skeleton with all dependencies; the manifest rules (TECH_STACK §6); CLAUDE.md, `docs/` and `THIRD_PARTY.md`; `main` plus the two branches.
- [ ] **Both:** write `core/model/` (TECH_STACK §5) and freeze it.
- [ ] **Neerav:** `scripts/fetch_models.sh`; PoseLandmarker running on both phones with FPS logged; build a debug APK and check native-library 16 KB alignment in APK Analyzer (TECH_STACK §9).
- [ ] **Sahil:** load Vosk Hindi on the main phone, check every planned grammar word against the model vocabulary (TECH_STACK §7.6), and run one grammar recognition end to end.
- [ ] **Both:** write `docs/prompts_hi.md`.

### Day 1: Wed Dec 17
**Neerav**
- [ ] CameraX plus pose overlay, green frame, placement guide.
- [ ] Debug "Record fixture" button; record 10 or more normal runs plus the edge cases (TECH_STACK §7.1).
- [ ] `SitToStandDetector` with seated calibration, `t_stand5`/`t_full5` and leg power, passing all fixtures.
- [ ] Safety gate, STOP button, helper-tap fallback.
- [ ] Room check.

**Sahil**
- [ ] Theme, Home, onboarding (height and weight optional), consent (notice, agree, lawful-guardian question).
- [ ] Room on SQLCipher with Keystore, repos, Delete all, Export.
- [ ] `Asr` (Vosk with grammars, confidence gate, reprompt), prompt player, TTS fallback.
- [ ] `CheckOrchestrator` with stubs, keep-screen-on, pause and resume, battery check.

**Both (evening):** record the prompts, digits 1 to 9 and the 3 words.

### Day 2: Thu Dec 18
**Neerav**
- [ ] DIN: digit pilot, noise generation, mixer, clamp, volume lock, earphone check, keypad step, 20 triplets.
- [ ] `ScoringEngine` with every PRD §6 rule unit-tested, including ASHA referral and baseline reset.
- [ ] `DemoSeedTriggersAlertTest`: agree the seed function's signature with Sahil in the morning.
- [ ] PerfLogger plus Diagnostics screen and export.

**Sahil**
- [ ] Memory steps (learn; recall with grammar and tap; month, weekday and place orientation).
- [ ] Mood and vitality steps, with the Tele-MANAS support message.
- [ ] Results and trends.
- [ ] Alert composer and share.
- [ ] Referral list (single profile).
- [ ] Demo seeder.

### Day 3: Fri Dec 19 (integrate and test)
- [ ] **Both, morning:** merge to `main`, run full checks end to end in airplane mode on both phones, fix bugs.
- [ ] **Both, midday:** build the **signed release APK**, install it fresh, and run a full check. Don't leave this for Day 4.
- [ ] **Sahil:** demo banner, polish (24sp, 64dp, captions, Hindi default), and ASHA multi-profile (P1) if time allows.
- [ ] **Neerav:** grip spike, time-boxed to 4 h (ship only if PRD §5.6 passes); budget-phone tuning; voice stop (P1) if FPS allows.
- [ ] **Both, evening:** acceptance runs (PRD §5), usability test with 3 non-team people (ideally 60+, with consent), README tables, and fix the top usability issue.

### Day 4: Sat Dec 20 (freeze at noon)
- [ ] **Morning:** fixes only, final signed APK, README, `THIRD_PARTY.md`, sources.
- [ ] **Neerav:** film the real tests and the Diagnostics/airplane-mode shots on both phones.
- [ ] **Sahil:** film the demo, consent, delete and stop shots; edit the 2 to 3 minute video (PRD §10); update the deck if allowed; submit.

## Rules for working together
1. Commit small and often. PR nightly; the other person skims; Sahil merges.
2. Never edit the other person's folders. Ask, or stub it behind an interface.
3. Agree any `core/model/` change in chat first.
4. Sync for 5 minutes at 10:00 and 22:00: landed / blocked / next.
5. **If you fall behind, cut in this order:**
   1. grip
   2. voice stop
   3. ASHA multi-profile
   4. trends chart (replace with a "last vs usual" line)
   5. orientation (keep the recall)

   **Never cut:** the safety gate and STOP, consent and delete, demo mode, PerfLogger, the chair-rise test, the release-APK test on Day 3.

## Submission checklist (Dec 20)
- [ ] Signed release APK, installed fresh on a second phone and run end to end in airplane mode.
- [ ] Repo shared as required: README (overview, architecture, how to run including `fetch_models.sh`, acceptance and performance tables, privacy and safety, business, sources) and `THIRD_PARTY.md`.
- [ ] A 2 to 3 minute video following PRD §10, with on-screen sources.
- [ ] Updated deck, if allowed, with real screenshots and performance numbers.
- [ ] Everything checked against what the portal actually asks for.
