# Sehat5: Product Requirements (Round 2 prototype), final

Team Agentic Chaos, 1032 (Sahil Sadhwani, lead · Neerav Jain) · iQOO Builders Cup, HealthTech · Round 2: Dec 16 to 20, 2026
*Catch the decline, not the crisis.*

## 1. Summary
Sehat5 turns any Android phone into the WHO ICOPE Step 1 screen for older adults. It takes about five minutes, is guided by voice in Hindi and works offline. The phone does the measuring:
- the camera counts and times chair rises and estimates leg power
- earphones run a digits-in-noise hearing test
- offline speech recognition scores memory
- the vibration motor and motion sensors estimate grip (experimental)

Each result is compared with WHO cut-offs and with the person's own baseline. Family is alerted only when decline persists. In ASHA mode, any WHO flag goes straight onto the referral list.

## 2. How Round 2 is scored, and our plan for each criterion
| Criterion | Weight | What we show |
|---|---|---|
| Technical merit and feasibility | 35 | On-device pose and ASR working end to end; unit-tested detector, DIN and scoring; acceptance and performance tables; architecture diagram |
| Innovation | 20 | Leg power from the camera (published Alcázar equation); phone-only grip index; ICOPE on one phone; scoring against the person's own baseline |
| Business viability | 20 | Three paying channels, about ₹0 per check, fits existing ASHA workflows, DPDP-ready (§9) |
| Phone readiness | 15 | Airplane-mode demo, performance log (battery, heat, memory, FPS), runs on a budget phone, APK size within target |
| Presentation (team video) | 10 | Real tests on camera, Amma's alert, Diagnostics, privacy and safety, 2 to 3 minutes (§10) |

## 3. Users
- **Elder (primary):** 60+, may live alone, low digital literacy, Hindi speaker, may have weak hearing or eyesight. Needs voice-first steps, big text, no typing and safe tests.
- **Family member:** adult child elsewhere. Wants a trend and to be told only when something is wrong.
- **ASHA or health worker:** screens many elders on one budget phone, offline, a couple of times a year. Needs a fast flow and a referral list.

Recommended cadence: a full check **daily** in family mode (changed from weekly on 12-20 by the product owner), and at **each visit** in ASHA mode. The rules in §6 count checks, not days.

## 4. Scope

### P0: must ship in Round 2
1. **Onboarding:**
   - language (Hindi default; English uses tap answers only)
   - mode (Family or ASHA)
   - profile: name, age, sex, height and weight (each optional with "don't know"), chair height (default 45 cm)
   - family or ASHA contact
2. **DPDP consent** (COMPLIANCE §1): notice, clear "I agree", lawful-guardian path, and Withdraw / Delete all / Export my data in Settings.
3. **Guided check flow**, voice plus captions at every step, with an 8-step progress bar (vision added 12-18 so all six ICOPE capacities are covered):

| # | Step | Phone position | Time budget |
|---|---|---|---|
| 0 | Pre-check: battery 15% or more, screen kept on | in hand | 5 s |
| 1 | Room check: ambient noise | in hand | 10 s |
| 2 | Memory: learn 3 words | in hand | 20 s |
| 3 | Mobility: safety gate, place phone, chair rise | propped about 2.5 m away | 80 s |
| 4 | Hearing: pick the phone up, put on earphones, DIN (20 triplets) | in hand | 110 s |
| 5 | Mood: 2 questions | in hand | 25 s |
| 6 | Vitality: 2 questions | in hand | 25 s |
| 7 | Vision: the ICOPE eye question (yes flags it) | in hand | 10 s |
| 8 | Memory: recall plus orientation (month, weekday, place) | in hand | 40 s |
| | Summary | in hand | 10 s |

   Target: a median of 5.5 minutes or less (first-time onboarding not counted).

4. **Chair rise with pose:** auto count and time, WHO flag, leg power, and a helper-tap fallback.
5. **Memory:** 3-word recall plus orientation, with grammar-limited offline ASR and a tap fallback.
6. **Hearing (DIN):** Hindi digit triplets in noise, adaptive staircase, keypad answers, SRT result.
7. **Mood and vitality:** the 4 ICOPE yes/no questions.
8. **Scoring engine:** WHO flags, fixed personal baseline, change against baseline, status, alert and referral decisions.
9. **Family alert:** composed in Hindi and English and sent through the share sheet after the user confirms. SMS works without internet.
10. **ASHA referral list** for a single profile in Round 2 (the multi-profile list is P1).
11. **Results and trends:** per-capacity tiles, trend per metric, "Screening aid, not a diagnosis".
12. **Encrypted local storage.**
13. **Demo mode** with a "Demo data" banner.
14. **PerfLogger and Diagnostics screen** with JSON export.

### P1: aim for Round 2; required by the final
- **Grip index (experimental):** vibration plus IMU.
- **Voice "stop"** during physical tests (only if FPS stays at 15 or above with ASR running).
- **ASHA multi-profile:** "run check for…", full referral list, CSV export.
- **Vision:** the ICOPE eye question (**done in Round 2**, step 7), plus a near-vision card at a distance checked by the camera (still P1).
- **Daily or weekly reminder.**

### P2: final on the iQOO 16 (30-hour build)
- Walk-and-count dual task (IMU gait plus counting backwards by voice).
- **On-device AI care assistant** (LiteRT-LM with Gemma 3 1B):
  - a conversational Hindi guide that can repeat or explain any step
  - plain-language family summaries
  - picking the next action (recheck, refer, reassure) from the scoring output
  - it never diagnoses
- Tamil; NPU or GPU tuning; profiling for HackTracker; optional ABHA linking with consent.

### Out of scope
Cloud accounts, doctor dashboards, wearables, iOS, diagnosing any condition, and any medicine advice (doses, interactions, suitability).

**Moved into Round 2 (Sahil, 18 Dec):** medicines — list (names + times), polypharmacy review nudge (5+ a day), spoken reminders with "taken", strip expiry check by camera, prescription reading (experimental). See COMPLIANCE §2.

**Added in Round 2 (Neerav, 19 Dec):** family link. A third onboarding role, *Family member*, pastes a one-time code from the elder's phone (Settings → Family member's phone) and then opens encrypted update files the elder sends after each check. It sees read-only Results and the doctor PDF; no checks, no reminders. Offline, no server. See COMPLIANCE §1. **20 Dec:** an ASHA phone can receive the same code and files (People → *Add a person from their phone*): the elder joins her list and referral list, her own visit checks are kept on each import, and the elder's self-checks never count toward her impact numbers.

## 5. Functional requirements and acceptance criteria

### 5.1 Room check
- Record 2 s of mic RMS (dBFS) and store nothing. If it's above the threshold, say "please move to a quieter place", and offer to continue with a quality penalty on the ASR and DIN steps.
- Earphones are checked at step 4, not here, because wired earphones can't reach a phone propped 2.5 m away.

### 5.2 Chair rise (mobility)
- **Safety gate** (spoken, with a tick for each):
  - an armless chair is pushed against a wall
  - the floor is clear and non-slip
  - "Can you stand up from a chair without using your arms?" (No → skip, `NOT_DONE`)
  - in ASHA mode, a helper stands beside the person
- **Placement and calibration:**
  - phone propped in portrait about 2.5 m away, side-on (front camera by default so the person sees the screen; a toggle switches to the rear camera)
  - a green frame shows when hip, knee and ankle are tracked
  - 2 s seated and still to calibrate seated hip position and thigh length
- **Instruction:** "Arms crossed on your chest. Stand up fully and sit down again, five times, as quickly as is safe."
- **Timing:** starts at the voice "start".
  - `t_stand5` is the 5th full stand, and gives the **WHO flag**: more than 14 s, or not completed.
  - `t_full5` is the sit after the 5th stand, and gives the **leg power** (Alcázar equation, defined on 5 full repetitions).
- **End conditions:**
  - after the 5th sit → complete
  - STOP pressed (or voice stop, P1) → `NOT_DONE`
  - no new rise for 10 s → "not completed": record the rises done, set the WHO flag, no power
  - tracking lost for more than 10 s → `NOT_DONE` (technical)
- **Fallback:** if pose stays below 8 FPS or can't see the body after 20 s, offer **helper-tap mode**. A helper taps a big button at each full stand. Time and the flag are still computed, with `quality=0.5`.
- **Outputs:** `sts_time_s`, `sts_full_time_s`, `sts_rises`, WHO flag, `sts_power_w` and `sts_power_wkg` (only if height and weight are known and the test completed), and quality.
- **Accept when:**
  - the rep count is right in at least 9 of 10 team runs
  - `t_stand5` is within ±0.5 s of a stopwatch in at least 9 of 10
  - it runs at 15 FPS or more on the test phone
  - it is usable (8 FPS or more, or helper-tap) on a budget phone

### 5.3 Hearing: digits in noise
- Step start: "pick up the phone and put on your earphones". Detect wired or Bluetooth output. With none, run in speaker mode with `quality=0.5` (trend only).
- Set and lock the media volume at a fixed level during the test, and restore it afterwards.
- 20 triplets, 1-up/1-down staircase with 2 dB steps, starting at 0 dB SNR and clamped to [−20, +10] dB. A triplet counts as correct only if all 3 digits are right. SRT = mean SNR of triplets 5 to 20.
- Big keypad showing only the digits in use. Auto-advance after 3 digits. One replay per triplet.
- Flag: SRT worse than a configurable threshold set from team pilot data. The trend against own baseline is the main signal.
- **Accept when:** each teammate's SRT repeats within ±2 dB over 3 runs, and the test takes 2 minutes or less.

### 5.4 Memory and orientation (adapted from ICOPE)
- **Learn:** the guide says फूल, दरवाज़ा, चावल (flower, door, rice), and the person repeats them. Recall happens at step 7.
- **Orientation:** which month it is, which weekday, and "where are you now?" (home or the place in the profile).
- **Flag:** fewer than 3 words recalled, or any orientation answer wrong.
- **ASR:** grammar-limited per question:
  - recall: the 3 words, 6 distractors and `[unk]`
  - month: the 12 months in Hindi and English
  - weekday: the 7 weekdays
  - place: a short place list
- **Tap fallback:** a word grid, a month grid and a weekday grid are always visible.
- **Accept when:** recall is recognised correctly in at least 9 of 10 attempts by Hindi speakers in a quiet room.

### 5.5 Mood and vitality: the ICOPE questions (yes to either one flags that capacity)
- **Mood:** in the past two weeks, (a) felt down, depressed or hopeless? (b) little interest or pleasure in doing things?
- **Vitality:** (a) lost more than 3 kg without trying in the last three months? (b) lost appetite?
- Answers: हाँ / नहीं by voice (grammar-limited) or big buttons.
- A yes to a mood question shows a supportive message: talking to someone you trust or a doctor can help, and **Tele-MANAS 14416** (free, 24×7). There is never a label.

### 5.6 Grip (P1, experimental)
- Seated only. 3 trials, each a light hold for 2 s then a maximal squeeze for 2 s, while the phone vibrates.
- Grip index = 1 − (squeeze energy ÷ light-hold energy), taking the median of the 3 trials, shown as a percentage of the person's baseline.
- **Accept when:** firm and light squeezes are told apart in at least 9 of 10 trials on the test phone. If this fails, the feature stays hidden behind a developer flag.
- **Round 2 decision (20 Dec):** the trial failed (0 of 10). Grip still ships in the check as an experimental, skippable step, but its rows are saved below the scoring quality, so no grip number is shown and it never changes a result, alert or doctor sheet (`GripTest.VALIDATED = false`).

### 5.7 Results
- One tile per capacity: OK / WATCH / NEEDS ATTENTION / NOT DONE, the change in plain words, and the next step (recheck, talk to the ASHA, see a doctor).

## 6. Scoring, baseline and alert rules (all constants in `Thresholds.kt`)
- **Valid check step:** `quality ≥ 0.5` and not `NOT_DONE`.
- **Baseline (fixed):** the median of the first 3 valid values per metric.
  - It is **not** rolling, because a rolling baseline would absorb exactly the slow decline we want to catch.
  - It can be reset manually in Settings, for example after an illness is treated (the reset is logged).
  - Until 3 valid checks exist, only WHO flags apply.
- **Decline thresholds:**
  - chair-rise time +20% or more
  - relative power −15% or more
  - DIN SRT +3 dB or more (above test–retest noise)
  - recall −1 word or more
  - grip index −20% or more
- **Status:**
  - OK: no WHO flag and within threshold
  - WATCH: a single check past threshold or WHO-flagged, **or** the same step `NOT_DONE` on 2 checks in a row ("we couldn't measure this twice")
  - NEEDS ATTENTION: sustained
- **Sustained** means either:
  - (a) a metric is past its threshold on 3 or more of the last 4 valid checks, spanning at least 7 days, or
  - (b) a WHO flag on 2 valid checks in a row at least 3 days apart.
- **Family mode:** an alert goes out only for NEEDS ATTENTION. One bad day never alerts; the app says "Let's check again in a few days."
- **ASHA mode:** **any WHO flag** puts the person on the referral list right away (ICOPE Step 1 positive leads to further assessment), because ASHA checks are infrequent. Family alerts still follow the sustained rule.
- **Alert content:**
  - first name and capacity
  - the change in plain words, for example "standing up has been slower than usual for 2 weeks"
  - the next step: book a check-up (family) or add to visits (ASHA)
  - no diagnosis wording, and raw numbers only if the person opted in
- **Accept when:** unit tests cover every rule, including single bad day, low quality, `NOT_DONE` twice, ASHA referral, baseline reset, and the demo seed triggering the alert.

## 7. Non-functional
- **Offline:** the full check works in airplane mode.
- **Performance targets:**
  - 3% battery or less per check (mid-range phone)
  - thermal status LIGHT or below
  - pose at 15 FPS or more (mid-range) or 8 FPS or more (budget)
  - peak memory 700 MB or less
  - APK 120 MB or less
  - first launch unpacks the Vosk model with a progress bar in 20 s or less
- **Robustness:**
  - portrait lock, screen kept on during the check
  - pause and resume on calls or backgrounding
  - battery warning under 15%
  - ASR never runs during camera steps (except P1 voice stop)
- **Devices:** Android 9+ (minSdk 28, MediaPipe requires it) with 3 GB RAM or more. Test on the main phone and a budget phone.
- **Accessibility:** CLAUDE.md rule 7. Captions for every prompt.
- **Languages:** Hindi (default, with voice answers) and English (tap answers in Round 2). Tamil is P2.
- **Privacy, safety and claims:** COMPLIANCE.md.

## 8. Success metrics for the prototype (README tables)
- Acceptance results for §5.2 to §5.6 (pass or fail, with the numbers).
- Median full-check time.
- Diagnostics numbers on both phones.
- Usability: 3 or more non-team people (ideally 60+, with consent) finish the check without help. Record their time and any confusing steps, and fix the top issue.

## 9. Business and impact
- **Scale:** India had 149 million people aged 60+ in 2022, projected to reach 347 million by 2050 (UNFPA India Ageing Report 2023).
- **Channels:**
  1. Families: a monthly subscription.
  2. Public health: state missions and elderly-care programmes pay per screen or per ASHA device, on phones ASHAs already carry.
  3. Insurers and CSR: fund early-risk screening for members or communities.
- **Starting price hypotheses** (internal, to validate with 10 family interviews before quoting): about ₹99 a month for families, and about ₹15 to ₹25 per screen for programmes.
- **Cost:** about ₹0 per check at the margin. No hardware, no cloud inference.
- **Moat:**
  - phone-only measurement (leg power, grip index)
  - each person's own baseline history
  - offline Hindi-first design
  - DPDP-ready
- **Impact metrics:** elders screened, decline flagged early, referrals completed. Since 18 Dec the app counts these itself: the ASHA referral list shows elders checked, checks done, median minutes per check, referrals sent and "saw a doctor" for the last 30 days and all time, with demo people excluded.

## 10. Video plan (2 to 3 minutes)
1. Hook and problem: 20 s.
2. Real chair rise with skeleton, count and leg power: 30 s.
3. Hindi recall and DIN: 25 s.
4. Grip, if P1 lands: 15 s.
5. Demo mode: Amma's alert reaching her son on WhatsApp, with the "Demo data" banner visible: 20 s.
6. Airplane mode, the Diagnostics screen, the budget phone running it: 15 s.
7. Consent, delete and the stop button: 10 s.
8. Business and close: 20 s.

Every statistic gets an on-screen source.

## 11. Risks and mitigations
| Risk | Mitigation |
|---|---|
| Elder falls during the chair test | Safety gate, chair against a wall, arms crossed, helper in ASHA mode, STOP, auto-end after 10 s with no progress, no pressure to retry |
| Pose fails (light, framing, budget phone) | Green frame, placement guide, seated calibration, helper-tap fallback |
| Elder can't fully straighten knees | Detector uses hip rise relative to thigh length plus a relaxed knee angle (TECH_STACK §7.1) |
| Hindi ASR weak on open speech | Grammar-limited recognition only; vocabulary-checked words; tap fallback everywhere; noise check |
| No earphones | Speaker mode at lower quality, trend only |
| No Hindi TTS voice | Recorded prompts are the main path |
| Release build crashes (R8, JNI) | Minify off; release APK tested on Day 3 |
| Native libraries not 16 KB aligned | APK Analyzer check on Day 0; most current phones use 4 KB pages; check the iQOO 16's page size at the final; fallback ASR plan (TECH_STACK §9) |
| Grip too noisy | P1 behind a flag, relative index only |
| Claims challenged | COMPLIANCE wording, sources in the README, "Experimental" and "Demo data" labels |
| Code collisions | Folder ownership, contracts frozen on Day 0, nightly merges |
| Deadline or deliverables unclear | Check the portal and email tonight; prepare APK, repo, video and updated deck regardless |

## 12. Open items (answer by Day 1)
- The Round 2 deliverables and exact deadline time (portal or selection email).
- Test phones: model, RAM, Android version and `getconf PAGE_SIZE` for the main and budget phones.
- Book a mentor review of this PRD and the video plan for Day 2.
