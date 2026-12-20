# Sehat5 launch screen ("Sunrise") — exact spec

Reference: `launch_reference.html` (open in Chrome; it loops). Match it exactly.

## Canvas
Drawn in a 200 × 260 design box (scale uniformly to screen width; keep aspect). Wordmark block sits below the scene (top = 278/410 of a 200×410 phone).
Background = theme `Background` (light #F4F5FD, dark #1B2468).

## Layers (bottom → top), coordinates in the 200×260 box
| Layer | Shape | Light | Dark |
|---|---|---|---|
| Sky | rect 0,0 200×250 + lower band rect 0,120 200×130 | #F9D9D4 / #FBE3DA | #7183E2 / #8C8FE4 |
| Sun halo | circle (100,150) r40 | #FFE7C7 | #F9D5D3 |
| Sun | circle (100,150) r30 | #F8A27E | #F68A6C |
| Far mountains | M0 200 L40 150 L70 178 L104 120 L140 168 L170 140 L200 165 V260 H0 Z | #B4C0F4 | #5A6DD6 |
| Snowcaps (far) | M104 120 L115 135 L108 133 L100 142 L95 131 Z ; M40 150 L49 162 L43 160 L36 167 L33 158 Z | #FFFFFF | #DDE2FF |
| Mid mountains | M0 222 L52 182 L92 212 L140 170 L200 205 V260 H0 Z | #8094E6 | #4053BD |
| Snowcap (mid) | M140 170 L150 183 L143 181 L136 188 L132 178 Z | #FFFFFF | #DDE2FF |
| Near hills | M0 244 L60 220 L112 240 L160 222 L200 236 V260 H0 Z | #5468D4 | #2E3D9E |
| Trees | tri (30,214)(21,246)(39,246) + (30,204)(24,226)(36,226); tri (46,226)(39,248)(53,248); tri (166,210)(156,244)(176,244) + (166,198)(159,222)(173,222) | #1F2A6B | #141B5C |
| Ground fade | M0 252 Q60 238 110 252 T200 250 V260 H0 Z | = Background | = Background |

Wordmark: "Sehat5", Domine Bold 30 (scale with box), Heading colour (light #1F2A6B, dark #FFFFFF), centred. Tagline below (+4): "Catch the decline, not the fall", Nunito Sans 12, Muted (#646EA3 / #B4BCF0).

## Timeline (total 3.6 s cycle in the reference; app plays ONCE, ends on final frame, ~2.6 s)
Percentages of 3.6 s → milliseconds:
| Element | Animation | Start | End | Easing |
|---|---|---|---|---|
| Sky | alpha 0→1 | 0 | 720 ms | ease-out |
| Sun (halo+disc together) | translateY +90 → 0 | 720 | 2090 ms | ease-out |
| Far mountains | translateY +140 → 0 | 290 | 1220 ms | ease-out |
| Mid mountains | translateY +140 → 0 | 580 | 1440 ms | ease-out |
| Near hills | translateY +140 → 0 | 860 | 1660 ms | ease-out |
| Trees (each scales from its base centre) | scale 0 → 1 | 1660 (+0, +100, +150 ms) | 2090 ms | ease-out |
| Wordmark + tagline | alpha 0→1, translateY +8 → 0 | 2090 | 2590 ms | ease-out |
(All translate values in design-box units.) Sun is clipped by the mountains (draw order handles this).

## Behaviour
- Shown once after the system splash (Android 12 SplashScreen shows just the app icon), then navigate to onboarding or Home at ~2.8 s, or on tap.
- Reduced motion (ANIMATOR_DURATION_SCALE == 0 or accessibility setting): show the final frame for 800 ms.
- Follows the app theme (light/dark).
