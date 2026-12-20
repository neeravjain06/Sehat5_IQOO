# Sehat5 UI handoff for Claude Code

This folder is the source of truth for how the app should look. The behaviour is already in the codebase and described in `UI_SCREEN_MAP.md`. Your job is to **reskin the existing Compose screens so they match these screenshots exactly, without changing any logic, routes, strings rules or DPDP flows.**

## What is in this folder

| Path | What it is | How to use it |
|---|---|---|
| `screenshots/light/*.png`, `screenshots/dark/*.png` | 48 screens × 2 themes, rendered at 390 dp wide (2x pixels) | The visual target. Open the matching PNG before you touch a screen. |
| `design-source/light/*.html`, `design-source/dark/*.html` | The HTML mock behind each screenshot | Read it for exact sizes, paddings, radii and copy. Ignore `<x-dc>`, `<helmet>`, `{{…}}` holes and the `text/x-dc` script; they belong to the design tool. |
| `Color.kt` | Light and dark colour tokens as a `SehatColors` class | Drop into `ui/theme/`. Replace the old `Brand` colours with these. |
| `assets/character_sun.svg`, `character_blob.svg`, `character_calm.svg` | The three friendly characters | Import as Android vector drawables (Android Studio: New → Vector Asset → Local file). |
| `assets/mountain_scene_light.svg`, `mountain_scene_dark.svg` | The header illustration | Import as vector drawables, or draw with `Canvas` (paths are simple). |

## Design tokens

### Colours (`Color.kt`)

| Token | Light | Dark |
|---|---|---|
| `Background` | #F4F5FD | #1B2468 |
| `Surface` | #FFFFFF | #2C3A8C |
| `Outline` | #E1E4F7 | #3D4CA6 |
| `Pressed` | #E8EBFB | #3A4799 |
| `Chip` | #E6E9FB | #3D4CA6 |
| `Heading` | #1F2A6B | #FFFFFF |
| `OnBackground` | #26305E | #EEF0FF |
| `Muted` | #646EA3 | #B4BCF0 |
| `OnPanel` | #FFFFFF | #FFFFFF |
| `OnPanelMuted` | #DDE2FF | #DDE2FF |
| `Panel` | #4C5FCF | #5468D4 |
| `PanelDeep` | #2B3A8F | #222C7A |
| `PanelMid` | #3A4BB0 | #3A4BB0 |
| `Progress` | #6C7FD8 | #9AA8FF |
| `Accent` | #F47C5E | #F68A6C |
| `AccentPressed` | #E0623F | #E26E4E |
| `OnAccent` | #1F2A6B | #1B2468 |
| `Stop` | #D63B3B | #F05252 |
| `StopPressed` | #B32828 | #C93C3C |
| `Ok` | #2A8A55 | #6BE0A4 |
| `Note` | #FDE7DF | #3F3E8C |
| `Scrim` | #3B4485 | #0B0F33 |
| `SceneSky` | #F9D9D4 | #7183E2 |
| `SceneSun` | #FFE7C7 | #F9D5D3 |
| `SceneMountainFar` | #B4C0F4 | #5A6DD6 |
| `SceneMountainMid` | #8094E6 | #4053BD |
| `SceneMountainNear` | #5468D4 | #2E3D9E |
| `SceneSnow` | #FFFFFF | #DDE2FF |
| `SceneTree` | #1F2A6B | #141B5C |
| `SceneRiver` | #9CCBF2 | #8FB4FF |

Rules:
- **Accent (coral) is only for things you tap**: the one main button per screen, selected tiles, the pull-cord knob, toggles.
- Text on the accent uses `OnAccent` (navy), never white.
- `Stop` is reserved for the STOP button and destructive actions.
- Status text: `Ok` for OK, `Stop` for "Needs attention" (as a filled badge, max one badge per screen), `Muted` for "Not done".

### Type (keep the existing fonts)

| Role | Font | Size / line height |
|---|---|---|
| Key number (e.g. "4 days", "13.6 s") | Domine Bold | 48 / 56 sp |
| Heading | Domine Bold, letter-spacing −0.3 | 32 / 40 sp |
| Body, buttons, labels | Nunito Sans Regular / ExtraBold | 24 / 32 sp |

Only these three sizes. Body never below 24 sp (existing rule).

### Shape and spacing

- Screen side padding 20 dp. All spacing in multiples of 4 dp.
- Cards, tiles, fields, sheets: corner radius **24 dp**, 2 dp `Outline` border, `Surface` fill.
- Buttons, badges, chips, STOP: **fully rounded pill** (`CircleShape`/`RoundedCornerShape(50)`).
- Heights: buttons 64 dp, tiles ≥ 72 dp, STOP 72 × 128 dp, keypad keys 72 dp.
- Flat colours only: no gradients, no shadows or glows.
- Pressed state on everything tappable: fill `Pressed` (or `AccentPressed`) and scale 0.98.

## Components (map to `ui/components/Elder.kt`)

| Mock element | Compose component | Notes |
|---|---|---|
| Main button (coral pill, navy text, optional leading icon) | `BigButton(filled = true)` | One per screen, pinned to bottom. |
| Outline pill (2 dp `Heading` border) | `BigButton(filled = false)` | Secondary actions, "Hear again", list actions. |
| Text link (bold, underlined, ≥ 64 dp tall) | new `ElderLink` | Tertiary ("Not now", "Cancel"). |
| Choice tile | `ChoiceTile` | Selected = `Accent` fill, `OnAccent` text. Title bold, subtitle regular in `Muted`. |
| Text field | `ElderTextField` | 64 dp tall, 24 dp radius, label above in bold `Heading`. |
| Card list with dividers | new `ElderCard` + `ElderRow` | Rows ≥ 72 dp, 2 dp `Outline` divider between rows. |
| Note box | new `NoteBox` | `Note` fill, no border, bold title line. Replaces the old lemon note. |
| Demo banner | `DemoBanner` | 48 dp strip, `Chip` fill, bold `Heading` text. |
| Step frame | `StepFrame` | "Step n of 8" + 8-segment progress (`Progress` / `Outline`), red STOP pill on the right, heading, "Hear again" outline pill. |
| Header scene | new `MountainHeader` | 390 × 300 dp, behind the top of the screen, content drawn over it. Screens: Language, Setup done, Withdrawn, Before the check, Stopped, Paused, Saving, Check saved, Results, Medicines notice. |
| Characters | new `Buddy(kind = Sun / Blob / Calm, size)` | See placement list below. |
| Pull cord | new `ThemeCord` | Top-right of Home: 4 dp cord + 32 × 44 dp coral pill knob. Tap or drag down → cord stretches 36 → 64 dp over 180 ms, springs back, toggles theme. Persist the choice in settings. |

### Character placement

| Screen | Character | Size (dp wide) |
|---|---|---|
| Home (next to "Hello, name") | Blob | 72 |
| Home "Next check" card, bottom right | Sun | 72 |
| Language, Setup done, Check saved | Sun | 140–150 |
| Before the check | Sun | 110 |
| Mood step (big, cropped bottom-left of a sky panel) | Sun | 260 |
| Results, Medicines notice, People | Blob | 100–120 |
| Stopped, Paused, Withdrawn | Calm blob | 130 |

## Light / dark

- Two `SehatColors` sets. Provide through `CompositionLocalProvider(LocalSehatColors provides …)` in `SehatTheme`.
- Default follows the system setting. The pull cord on Home overrides it and is saved.
- Medicine-time and the notification styling use `Panel` / `PanelDeep` backgrounds in both modes.

## Screen → file map

Screenshot names match `UI_SCREEN_MAP.md`:

| Screenshot | Route / screen in code |
|---|---|
| ObLanguage, ObMode, ObGuardian, ObConsent, ObProfile, ObBody, ObChair, ObContact, ObDone | OnboardingFlow steps 1–9 |
| Withdrawn | WithdrawnFlow |
| HomeFamily, HomeAsha | `home` (FAMILY / ASHA mode) |
| CkPrecheck, CkStopped, CkPaused, CkSaving, CkDone | `check` RunPhase states |
| StRoomListen, StRoom, StWords, StChairGate, StChairCamera, StChairTap, StHearingIntro, StHearing, StMood, StWeight, StVitality, StVision, StRecall, StMonth | `check` steps inside StepFrame (weekday and place grids reuse the StMonth layout) |
| Results, DlgAlert, DlgPdf | `results`, Send alert dialog, Doctor PDF language dialog |
| MedsNotice, Meds, MedsScan, MedsStrip, MedsTimes, MedTime | `meds` notice gate, `meds`, `meds_scan`, `meds_strip`, `meds_times`, `medtime/{slot}/{day}` |
| People, Referrals | `people`, `referrals` (ASHA) |
| Settings, DlgWithdraw, Contact, YourData, Diagnostics | `settings`, withdraw confirm dialog, `contact`, `your_data`, DiagnosticsScreen |
| Notifications | Medicine and weekly-check notification styling |

The names, medicines and numbers in the mock are sample data. Always bind to real data; never hard-code mock values.

## Hard rules (unchanged from CLAUDE.md)

Touch targets ≥ 64 dp, portrait only, one main action per screen, no typing inside the check, STOP always visible in physical steps, no diagnostic words, every screen speakable, Hindi-first strings stay in resources.

## Suggested order of work

1. Theme: `Color.kt`, `SehatTheme`, type scale, shapes.
2. Components in `Elder.kt` + `StepFrame`, `MountainHeader`, `Buddy`, `ThemeCord`, `NoteBox`.
3. Home (both modes) and the theme toggle.
4. Onboarding (9) and Withdrawn.
5. Check states and the 8 steps.
6. Results and dialogs.
7. Medicines, ASHA, Settings and data screens.
8. Check every screen against its PNG in light and dark. Make sure 24 sp text still fits on a 360 dp-wide phone.
