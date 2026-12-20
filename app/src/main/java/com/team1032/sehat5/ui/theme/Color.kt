package com.team1032.sehat5.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Generated from the Sehat5 UI mock (light + dark). Keep names in sync with UI_HANDOFF.md.
@Immutable
data class SehatColors(
    val background: Color,
    val surface: Color,
    val outline: Color,
    val pressed: Color,
    val chip: Color,
    val heading: Color,
    val onBackground: Color,
    val muted: Color,
    val onPanel: Color,
    val onPanelMuted: Color,
    val panel: Color,
    val panelDeep: Color,
    val panelMid: Color,
    val progress: Color,
    val accent: Color,
    val accentPressed: Color,
    val onAccent: Color,
    val stop: Color,
    val stopPressed: Color,
    val ok: Color,
    val note: Color,
    val scrim: Color,
    val sceneSky: Color,
    val sceneSun: Color,
    val sceneMountainFar: Color,
    val sceneMountainMid: Color,
    val sceneMountainNear: Color,
    val sceneSnow: Color,
    val sceneTree: Color,
    val sceneRiver: Color
)

val LightSehatColors = SehatColors(
    background = Color(0xFFF4F5FD),
    surface = Color(0xFFFFFFFF),
    outline = Color(0xFFE1E4F7),
    pressed = Color(0xFFE8EBFB),
    chip = Color(0xFFE6E9FB),
    heading = Color(0xFF1F2A6B),
    onBackground = Color(0xFF26305E),
    muted = Color(0xFF646EA3),
    onPanel = Color(0xFFFFFFFF),
    onPanelMuted = Color(0xFFDDE2FF),
    panel = Color(0xFF4C5FCF),
    panelDeep = Color(0xFF2B3A8F),
    panelMid = Color(0xFF3A4BB0),
    progress = Color(0xFF6C7FD8),
    accent = Color(0xFFF47C5E),
    accentPressed = Color(0xFFE0623F),
    onAccent = Color(0xFF1F2A6B),
    stop = Color(0xFFD63B3B),
    stopPressed = Color(0xFFB32828),
    ok = Color(0xFF2A8A55),
    note = Color(0xFFFDE7DF),
    scrim = Color(0xFF3B4485),
    sceneSky = Color(0xFFF9D9D4),
    sceneSun = Color(0xFFFFE7C7),
    sceneMountainFar = Color(0xFFB4C0F4),
    sceneMountainMid = Color(0xFF8094E6),
    sceneMountainNear = Color(0xFF5468D4),
    sceneSnow = Color(0xFFFFFFFF),
    sceneTree = Color(0xFF1F2A6B),
    sceneRiver = Color(0xFF9CCBF2)
)

val DarkSehatColors = SehatColors(
    background = Color(0xFF1B2468),
    surface = Color(0xFF2C3A8C),
    outline = Color(0xFF3D4CA6),
    pressed = Color(0xFF3A4799),
    chip = Color(0xFF3D4CA6),
    heading = Color(0xFFFFFFFF),
    onBackground = Color(0xFFEEF0FF),
    muted = Color(0xFFB4BCF0),
    onPanel = Color(0xFFFFFFFF),
    onPanelMuted = Color(0xFFDDE2FF),
    panel = Color(0xFF5468D4),
    panelDeep = Color(0xFF222C7A),
    panelMid = Color(0xFF3A4BB0),
    progress = Color(0xFF9AA8FF),
    accent = Color(0xFFF68A6C),
    accentPressed = Color(0xFFE26E4E),
    onAccent = Color(0xFF1B2468),
    stop = Color(0xFFF05252),
    stopPressed = Color(0xFFC93C3C),
    ok = Color(0xFF6BE0A4),
    note = Color(0xFF3F3E8C),
    scrim = Color(0xFF0B0F33),
    sceneSky = Color(0xFF7183E2),
    sceneSun = Color(0xFFF9D5D3),
    sceneMountainFar = Color(0xFF5A6DD6),
    sceneMountainMid = Color(0xFF4053BD),
    sceneMountainNear = Color(0xFF2E3D9E),
    sceneSnow = Color(0xFFDDE2FF),
    sceneTree = Color(0xFF141B5C),
    sceneRiver = Color(0xFF8FB4FF)
)

val LocalSehatColors = staticCompositionLocalOf { LightSehatColors }
