Read `design/sehat5-ui-handoff/UI_HANDOFF.md` and `UI_SCREEN_MAP.md` first.

Goal: reskin the existing Sehat5 Compose app so every screen matches the screenshots in `design/sehat5-ui-handoff/screenshots/` (light and dark), without changing app logic, navigation, scoring, DPDP flows or string rules.

Work in this order, and stop after each step for me to review:
1. Theme: add `Color.kt` from the handoff, create `SehatTheme` with light/dark `SehatColors`, the 3-size type scale and the shapes. Remove the old Brand colours.
2. Components: update `Elder.kt` (BigButton, ChoiceTile, ElderTextField, DemoBanner) and `StepFrame`, and add MountainHeader, Buddy (sun/blob/calm from the SVGs in `assets/`), ThemeCord, NoteBox, ElderCard/ElderRow, ElderLink. Add a `@Preview` for each, in light and dark.
3. Then go screen by screen in the order listed in UI_HANDOFF.md. For each screen: open its PNG and its HTML in `design-source/`, match spacing, sizes, radii and colours, bind to real data, and add light and dark `@Preview`s.

Rules: keep all CLAUDE.md hard rules (24 sp minimum, 64 dp targets, STOP 72 dp and always visible, one main action, no diagnostic words). Don't hard-code sample names or numbers from the mock. Run the existing tests after each step.
