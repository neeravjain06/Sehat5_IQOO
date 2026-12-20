# Sehat5 — UI Screen Map & Feature List

Built from the code as of 2026-12-19 (`ui/AppNav.kt`, `check/CheckPlan.kt`, `AppContainer.kt` and every screen file). Use it as the source of truth for the screens to design.

---

## 0. TL;DR counts

| Bucket | Count | Notes |
|---|---|---|
| **Top-level nav routes** | **17** | Defined in `AppNav.kt` NavHost (+ `family_link`, 19 Dec) |
| **Gate flows (before NavHost)** | 3 | Onboarding (10 steps), Withdrawn → Re-consent, Family member's phone (§13) |
| **Onboarding step screens** | 10 | Language, Role, Guardian, Consent, Profile, Body, Chair, Contact, Done, Family-member notice |
| **Check orchestrator states** | 6 | Precheck, Running (step frame), Stopped, Paused, Saving, Done |
| **Check steps (inside the Running frame)** | 8 | Room, 3 words, Chair rise, Hearing, Mood, Vitality, Vision, Recall |
| **Sub-states inside steps** | ~20 | e.g. chair-rise: Gate → Camera → Tap fallback → Result |
| **Dialogs / sheets** | 6 | Send alert, Doctor PDF language, Settings confirm ×3, Meds notice |
| **System surfaces** | 2 notifications | Medicine reminder, weekly "check is due" |
| **Built but not routed** | 1 | `DiagnosticsScreen` (perf), see §9 |

**Realistic design count: ~45 unique frames** (16 routes + 9 onboarding + 6 check states + ~14 distinct step layouts). Many share one template (`ElderScreen`), so you're designing **~6 templates** and filling them in.

---

## 1. Users & modes (shape everything)

| Mode | Who holds the phone | Differences in UI |
|---|---|---|
| **FAMILY** | Elder + family member, one person | Home shows today's medicines + "check due in N days". Weekly check reminder. Alert goes to a family contact. |
| **ASHA** | Community health worker, many elders | Home adds **"Check someone else"** (People) and **Referral list**. No TodayMeds, no due-days line. Results say "add to referral list" instead of "tell family". Consent shows an ASHA note. |
| **Family member** (viewer, 19 Dec) | A relative on their own phone | No check, no medicines, no reminders. Own small app: connect with the elder's code, open update files, read-only Results ("their usual"), doctor PDF, trimmed Settings. See §13. |

Global modifiers that apply to **every** screen:
- **Demo banner** (lemon strip at top, "Demo data, not a real person") whenever demo mode is on or the active person is a demo person. It sits above the NavHost, including during the check.
- **Language**: Hindi (default, spoken first) / English. Every screen title + body is **spoken aloud (TTS)**, so design assumes voice + captions.
- **Screening disclaimer** line appears on Home, Check Done, Results, Referrals.

---

## 2. App entry: top-level routing logic

```
App launch
 ├─ settings loading ............................ blank (splash)
 ├─ !onboarded ................................... ONBOARDING FLOW (§3)
 ├─ settings.viewer ............................. FAMILY MEMBER'S PHONE (§13)
 ├─ person.withdrawnAt != null ................... WITHDRAWN FLOW (§3b)
 └─ NavHost(start = "home")
      └─ medicine notification tapped ........... deep-link → medtime/{slot}/{day}
```

### Navigation graph (all 16 routes)

```
                         ┌──────────────── home ────────────────┐
                         │                                       │
   check ─(done)→ results│  results    meds    settings   people* referrals*
                         │              │         │         │
                         │   ┌──────────┼────┐    ├ contact  └ add_person (reuses onboarding)
                         │   meds_scan  meds_strip meds_times ├ meds
                         │                                    ├ your_data
                         │                                    └ (export / withdraw / delete / reset / demo = actions)
   [notification] ──→ medtime/{slot}/{day} ──(done)→ home
                                                            * = ASHA mode only
```

| # | Route | Screen | Reached from | Exits to |
|---|---|---|---|---|
| 1 | `home` | HomeScreen | start | everything below |
| 2 | `check` | CheckScreen (orchestrator) | Home "Start check" | `results` (replaces stack to home) or back |
| 3 | `results` | ResultsScreen | Home, Check done | back |
| 4 | `meds` | MedicinesScreen | Home, Settings | `meds_scan`, `meds_strip`, `meds_times` |
| 5 | `meds_scan` | ScanScreen (prescription OCR) | Meds | back (adds meds) |
| 6 | `meds_strip` | StripCheckScreen (expiry OCR) | Meds | back |
| 7 | `meds_times` | ReminderTimesScreen | Meds | back |
| 8 | `medtime/{slot}/{day}` | MedicineTimeScreen | **Notification tap** | home |
| 9 | `settings` | SettingsScreen | Home | `contact`, `meds`, `your_data` |
| 10 | `contact` | ContactScreen | Settings | back |
| 11 | `your_data` | YourDataScreen | Settings | back |
| 12 | `people` | PeopleScreen (ASHA) | Home | picks active person → home; `add_person` |
| 13 | `add_person` | OnboardingFlow (addPerson=true, starts at Guardian) | People | home |
| 14 | `referrals` | ReferralScreen (ASHA) + Impact card | Home | back |
| 15 | *(gate)* | OnboardingFlow | first launch | home |
| 16 | *(gate)* | WithdrawnFlow → ConsentScreen | after withdraw | home |

---

## 3. Onboarding flow (first run) — 9 screens

Order is fixed (`ObStep`): consent comes **before** anything personal (DPDP). Back works on every step.

| Step | Screen | Content / inputs | Next |
|---|---|---|---|
| 1 | **Language** | 2 ChoiceTiles: हिन्दी / English (+ note). Spoken "भाषा चुनें. Choose a language." Shows "declined" note if user came back from declining consent. | Mode |
| 2 | **Role** | 3 ChoiceTiles with subtitles: Elder / ASHA / Family member. None highlighted until tapped. | Guardian (Elder, ASHA) / Family-member notice |
| 3 | **Guardian** | Who is agreeing: "Myself" / "Legal guardian" → if guardian, name text field. Next disabled until valid. | Consent |
| 4 | **Consent** (DPDP) | Intro, *What we keep* (3 bullets), *Never kept* (1), *Your rights* + privacy contact. **Separate unticked checkbox**: share alerts with contact. Buttons: **I agree** / **Not now**. ASHA: lemon note box at top. | Profile (agree) / back to Language (decline) |
| 5 | **Profile** | Name, Age (numeric, ≤3 digits), Sex (F/M/Other tiles) | Body |
| 6 | **Body** (optional) | Height cm, Weight kg. Secondary: **"Don't know"** skips. | Chair |
| 7 | **Chair height** | Big number display (35–60 cm) with **− / +** buttons (no typing) | Contact (or save if adding a person) |
| 8 | **Alert contact** | Name + phone. Body text differs Family vs ASHA. Secondary: **Skip**. | Done |
| 9 | **Done** | Title + body, Next → Home | Home |
| 10 | **Family-member notice** | What the family phone keeps and how to delete it. **I understand** → §13. Back → Role. | Family member's phone |

**3b. Add person (ASHA)**: same flow starting at **Guardian** (skips Language/Mode), skips Contact (the ASHA is the contact). Back on Guardian cancels.

**3c. Withdrawn flow**: one screen "You withdrew…" + "Agree again" → the Consent screen (decline returns to the withdrawn screen). Nothing else is reachable while withdrawn.

---

## 4. Home

Template: `ElderScreen` with one primary + one secondary action.

- Title: "Hello, {name}" (spoken)
- Tagline: *Catch the decline, not the fall.*
- Last check: "never" or relative time ("3 days ago")
- *(Family)* "Check due today" / "Check due in N days"
- Screening disclaimer
- *(Family)* **TodayMeds card**: today's slots (Morning/Noon/Evening/Night), tap to mark taken
- Outlined buttons: **Medicines**, *(ASHA)* **Check someone else**, *(ASHA)* **Referral list**, **Settings**
- **Primary: Start check** · **Secondary: My results**

---

## 5. The Check (core feature) — `check` route

### 5a. Orchestrator states (`RunPhase`)

| State | What shows | Actions |
|---|---|---|
| **PRECHECK** | "About 5 minutes, armless chair + earphones nearby, STOP any time." Low-battery variant (<15%). Mic explanation. **No-Hindi-voice warning card** (lemon) with "Fix in settings" if TTS lacks Hindi. | **Start** (asks mic permission; starts regardless) · Back |
| **RUNNING** | **StepFrame** around the current step (see 5b) | STOP, Hear again |
| **STOPPED** | "That's okay. Saved as not done, never counts against you." | **Next step** / **End check** |
| **PAUSED** | App was backgrounded (call, app switch). "This step will start again." | **Resume** |
| **SAVING** | Title only ("Saving…") | — |
| **DONE** | "Check saved." + *(if weekly reminder needs it)* "Remind me weekly" button (asks notification permission) + disclaimer | **Done** → Results |

Behaviours to design for: screen stays on; **system back = STOP**; any step interrupted restarts cleanly.

### 5b. StepFrame (shared chrome for all 8 steps)

```
┌──────────────────────────────────────────┐
│ Step 3 of 8                 ┌──────────┐ │
│ ▓▓▓▓▓▓▓░░░░░░░░ (progress)  │  STOP    │ │  ← red, ≥72dp, always visible
│                             └──────────┘ │
│ Standing up            (step title, H1)  │
│ [ Hear again ]  (hidden in Room/Hearing) │
│                                          │
│   …step content (scrolls)…               │
└──────────────────────────────────────────┘
```

### 5c. The 8 steps in order (`CheckPlan.steps`)

| # | Step id | Title | Capacity (ICOPE) | Internal screens / states | Input |
|---|---|---|---|---|---|
| 1 | `room` | Quiet room | — (context) | **Listening** (2 s mic level) → **OK** (Next) or **Noisy** (Try again / Continue anyway) | none |
| 2 | `memory_learn` | Three words | Cognition | Words spoken + shown → "Say them back" → **Done** / **Hear again** | voice |
| 3 | `chair_rise` | Standing up | **Mobility** (physical) | **Gate**: spoken checklist (chair ✓, floor ✓, helper optional) + "Ready?" **Yes / No** side-by-side → **Camera**: live pose preview, "sit in frame / step back", instruction, spoken "start", rise counter, **switch camera**, offer of tap mode → **Tap fallback**: helper taps big button once per stand / "cannot do" → **Result** → Next. "No camera" variant goes straight to tap. | camera pose / helper taps |
| 4 | `hearing` | Hearing | **Hearing** | **Intro** (put on earphones — optional, "Preparing…" while digits render, Start) → **Run**: 3-digit triplets in noise, **3×3 keypad 1–9**, then **⌫ Erase last** + **Done** (Done enabled at 3 digits; no auto-submit), progress, replay → **Done** → Next. **Failed** state if no TTS voice. Media volume locked during test. | keypad |
| 5 | `mood` | Mood | **Mood** | Q1 "felt down, sad…?" → Q2 "little interest or joy?" (Yes/No each). **Support card after any Yes**: Tele-MANAS 14416. Voice reprompt line. | Yes/No tiles or voice हां/नहीं |
| 6 | `vitality` | Appetite and weight | **Vitality** | **Loading** → **Weight** (only once a week): big "{n} kg" with −/+ picker, "That's my weight" / "No scale today" → **Questions**: lost >3 kg? / lost appetite? | picker + Yes/No |
| 7 | `vision` | Eyesight | **Vision** | 1 Yes/No question (distance/reading or eye treatment) | Yes/No / voice |
| 8 | `memory_recall` | Remembering | Cognition | **Word grid** "tap the 3 words" + "That's all I remember" → **Month** grid → **Weekday** grid → **Place** grid. Big tap tiles ≥72dp; voice also accepted. | tap grid / voice |

Each step can end as *done*, *not done (stopped/skipped)*, or *abort*. Not-done is never a decline; twice in a row → WATCH.

---

## 6. Results — `results` route

- Title + **one-line summary** (5 variants): no checks · not scored yet · all usual · something different (watch) · sustained → tell family (Family) / add to referral list (ASHA)
- **6 capacity tiles** (always all six, fixed order): Mobility, Cognition, Hearing, Vision, Mood, Vitality
  - Name + **status chip**: OK (green) · Watch (amber) · Needs attention (red) · Not done (slate) · No result (slate)
  - Plain-words reason line (7 kinds: ok, watch_change, watch_who, sustained_change, sustained_who, not_done, not_done_twice)
  - **Trend block** (Mobility = seconds, Cognition = words, etc.): "Your usual X vs this time Y" + sparkline with dashed baseline. Worse is always drawn lower. Shown when ≥2 points.
- **Medicine review card** (lemon) if 5+ medicines/day
- "Medicines taken this week: X of Y"
- **Doctor sheet (PDF)** button → language dialog (English for doctor / Hindi) → share sheet
- *(linked elder)* **Send update to family** (outlined)
- Disclaimer
- **Primary (only if alert needed)**: "Share with family" / "Share with ASHA" → **Send alert dialog** (preview text, **Send SMS to {contact}**, **Other app**, Cancel)

---

## 7. Medicines module

| Screen | Purpose | Key UI |
|---|---|---|
| **Meds notice** (gate inside `meds`) | DPDP notice before first medicine entry | Title, body, I agree |
| **MedicinesScreen** | List + add | "Who sets this" note; list with Remove; Add: name field + slot chips (Morning/Noon/Evening/Night) + Add; buttons → Scan prescription, Check a medicine's date, Reminder times; "How many medicines a day?" bands (0 / 1–2 / 3–4 / 5+); "no medical advice" line |
| **ScanScreen** (experimental) | OCR a printed prescription | Live camera → seen lines as tickable list → pick slots → Add / Read again. Image never stored. |
| **StripCheckScreen** | Read expiry date aloud | Camera, "hold strip close and still", no buttons. Results: Good until / Ends soon / Expired / Couldn't read + "This is {med} from your list" + Check another. "Only reads the date" note. |
| **ReminderTimesScreen** | Set slot times | Per-slot time with −/+ (no typing), Reminders on/off, note. Asks notification permission. |
| **MedicineTimeScreen** | Opened from reminder notification | Med names spoken, one giant **"ले ली / Taken"**, **"Later"** (snooze 15 min), voice "हां/जी" works; thanks state |
| **TodayMeds** (component on Home) | Mark slots taken without the notification | Slot rows: taken ✓ / mark |

---

## 8. ASHA-only screens

| Screen | Content |
|---|---|
| **PeopleScreen** | "People on this phone", body text, list rows (name, "demo" tag, last check / "No check yet"), tap = make active → Home. **Add a person** → add_person flow. |
| **ReferralScreen** | Everyone whose latest check gives a referral. Row: person, "To look at: {capacities}", last check, sent at / done at. Actions per row: **Share with ASHA** (same alert dialog), **Saw the doctor**. Empty states: none / all sent. **Impact card**: last 30 days vs all time: elders, checks, minutes, referred, saw doctor; demo never counted. |

---

## 9. Settings & data rights

**SettingsScreen** (every DPDP right ≤2 taps):
- Language (current + Switch)
- Mode (Family ⇄ ASHA)
- *(Family)* Weekly check reminder on/off
- Alert contact → `contact`
- Family member's phone → `family_link` (notice + unticked box → Make a code (shown once) → Send the code / Send first update; once linked: last sent, Send update now, Make a new code, Remove link)
- Medicines → `meds`
- Your data → `your_data`
- Export my data (JSON share intent)
- Reset usual level → **confirm dialog**
- Withdraw consent → **confirm dialog** → Withdrawn flow
- Delete everything → **confirm dialog** → app restarts at onboarding
- Demo data on/off
- About (body + privacy contact)

**ContactScreen**: name + phone, Save, Remove (edits contact for current mode).

**YourDataScreen** (all numbers live from the phone): what is kept (counts: people, checks, measurements, medicines, taps, contacts, alerts sent, family links, size), where, never kept, internet (yes/no), permissions on/off (camera, mic, vibrate, sensors, notifications, boot), who sees it, Export.

**DiagnosticsScreen** (`perf/`, **built but not in AppNav yet**; meant to be reached from Settings/About): device, airplane mode, internet, last check time, pose FPS, inference ms, ASR, battery, temperature, thermal status, memory, Export JSON. Needs a route + an entry button if you want it in the design.

---

## 10. System surfaces (outside the app)

| Notification | Trigger | Tap action |
|---|---|---|
| **Medicine reminder** | Each enabled slot time | Opens `medtime/{slot}/{day}` |
| **Check is due** (Family, weekly) | 7 days since last check | Opens app (Home). Title prefixed "[Demo]" for demo people. |

Permissions asked in context (design a moment for each): **Mic** (precheck), **Camera** (chair rise / scan / strip), **Notifications** (check done, reminder times).

---

## 11. How features link (data flow)

```
Onboarding ─→ Person + Consent + Contact + chair height + weight
                     │
Check (8 steps) ─→ Measurements (per capacity, with not-done rows)
                     │  room noise lowers hearing quality
                     │  weekly weight → vitality
                     ▼
Scoring engine (WHO cut-offs + person's own baseline, needs 3 valid checks)
                     │
                     ▼
Results tiles + trends ─→ Alert decision ─→ Send alert (SMS/share) ─→ logged as "sent"
        │                         │
        │                         └─→ (ASHA) Referral list ─→ "Saw the doctor" ─→ Impact numbers
        └─→ Doctor PDF (results + medicines + suggested ICOPE Step 2)

Medicines ─→ reminders (notification) ─→ MedicineTime / TodayMeds taps ─→ "X of Y this week" on Results
          └─→ 5+ meds band ─→ review card on Results + in alert text + PDF
Settings: reset baseline → scoring · withdraw → blocks app · delete → wipes, back to onboarding
Mode/active person change → reminders re-planned
```

---

## 12. Design system already in code (reuse, don't reinvent)

**Templates/components** (`ui/components/Elder.kt`): `ElderScreen` (title, spoken text, optional back, primary + secondary buttons pinned), `BigButton` (filled/outlined, compact), `ChoiceTile` (big selectable tile), `ElderTextField` (24sp, onboarding only), `Para`, `DemoBanner`. Check uses its own `StepFrame`.

**Colours** (`ui/theme/Theme.kt` `Brand`): Navy `#0F2340`, Steel `#2E6290` (primary), Slate `#34465F`, Glacier `#EAF3F9`, GlacierDeep `#D4E6F2`, Snow `#F7FBFE`, Lemon `#F2E85C` (notes/banner), Ok `#1E6B3A`, Watch `#B26B00`, Attention `#B3261E` (also STOP).

**Type**: Domine (headings, 48/34/30sp) + Atkinson Hyperlegible Next (body, **24sp minimum everywhere**).

**Hard rules (CLAUDE.md + code)**: touch targets ≥64dp (STOP and tiles use 72dp) · portrait only · one main action per screen · no typing inside the check · STOP always visible in physical steps · never diagnostic words (a test enforces this on strings) · every screen speakable · Hindi first.

---

## 13. Family member's phone (viewer, added 19 Dec)

Chosen at onboarding (Role → Family member → notice). Its own small nav, no check, no medicines, never schedules reminders. Demo banner and "Screening aid, not a diagnosis." still apply.

| Screen | Content | Actions |
|---|---|---|
| **Connect to an elder** (no elder yet) | How to get the code from the elder's phone; one paste box (26 letters and numbers; spaces, dashes and lower case are fine). Errors: "paste the whole code", "Could not connect". | **Connect**, Settings |
| **Connected, waiting** | "Waiting for the first update." | **Open update file**, Remove, Settings |
| **Elder home** | Elder's name, last check, update received N ago, one status line ("already have this update", "not a Sehat5 update file", "doesn't match") | **See results**, **Open new update**, Remove {name} from this phone, Settings |
| **Enter code** | Only when a file comes from an elder not yet connected | Paste box + Open |
| **Results** | Same tiles, trends and doctor PDF as the elder, in the third person ("their usual"); summary "talk to them and plan a doctor visit together"; no share button | Back |
| **Settings** | Language, Your data, Save a copy, Delete all my data, About | — |

Files open through the system picker (Downloads, Drive, Gmail attachments). The newest file wins; an older or repeated one changes nothing.

