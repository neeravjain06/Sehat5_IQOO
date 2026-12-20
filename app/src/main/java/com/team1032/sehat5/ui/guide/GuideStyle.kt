package com.team1032.sehat5.ui.guide

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team1032.sehat5.ui.theme.Domine
import com.team1032.sehat5.ui.theme.Atkinson
import com.team1032.sehat5.ui.theme.LightSehatColors
import com.team1032.sehat5.ui.theme.SehatColors
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * The helper's colours, taken from the app theme ([SehatColors]) so it follows light and dark with the
 * rest of the app. The raised look needs a few shades the theme doesn't name (lips, highlights): those
 * are mixed from theme colours, never new hues.
 */
@Immutable
data class GuideColors(
    val panel: Color, val panelLip: Color, val card: Color, val cardLip: Color, val edge: Color, val ink: Color,
    val chip: Brush, val coral: Color, val coralTop: Color, val coralLip: Color, val onCoral: Color,
    val scrim: Color, val shade: Color,
)

fun guideColors(c: SehatColors): GuideColors {
    val dark = c.background.luminance() < 0.3f
    val panel = if (dark) c.surface else c.background
    val card = if (dark) c.pressed else c.surface
    return GuideColors(
        panel = panel, card = card,
        panelLip = if (dark) lerp(c.panelDeep, Color.Black, 0.35f) else lerp(c.outline, c.panel, 0.16f),
        cardLip = if (dark) lerp(c.panelDeep, Color.Black, 0.2f) else lerp(c.outline, c.panel, 0.2f),
        edge = if (dark) lerp(c.outline, Color.White, 0.15f) else Color.White,
        ink = c.heading,
        chip = Brush.verticalGradient(listOf(lerp(c.panel, Color.White, if (dark) 0.3f else 0.22f), c.panel)),
        coral = c.accent, coralTop = lerp(c.accent, Color.White, 0.2f), coralLip = lerp(c.accentPressed, Color.Black, 0.12f), onCoral = c.onAccent,
        scrim = c.scrim.copy(alpha = if (dark) 0.78f else 0.82f), shade = if (dark) Color.Black else c.panelDeep,
    )
}

internal val GuideLight = guideColors(LightSehatColors)

internal val LocalGuideColors = staticCompositionLocalOf { GuideLight }

internal val GuideTitle = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 36.sp)
internal val GuideLabel = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 31.sp)
internal val GuideBody = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp)

/** The raised look: a soft shadow, a darker lip [depth] below, the [fill] on top and a light [edge]. */
internal fun Modifier.raised(shape: Shape, fill: Brush, lip: Color, shade: Color, edge: Color? = null, depth: Dp = 5.dp, lift: Dp = 8.dp): Modifier =
    shadow(lift, shape, clip = false, ambientColor = shade, spotColor = shade).drawBehind {
        val o = shape.createOutline(size, layoutDirection, this)
        translate(top = depth.toPx()) { drawOutline(o, lip) }
        drawOutline(o, fill)
        if (edge != null) drawOutline(o, edge, style = Stroke(1.5.dp.toPx()))
    }

internal fun Modifier.raised(shape: Shape, fill: Color, lip: Color, shade: Color, edge: Color? = null, depth: Dp = 5.dp, lift: Dp = 8.dp): Modifier =
    raised(shape, SolidColor(fill), lip, shade, edge, depth, lift)
