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
import com.team1032.sehat5.ui.theme.NunitoSans

/**
 * The helper's colours, matched by eye to the final mock ("Sehat5 app UI, first mock").
 * TODO once the reskin is on main: take these from SehatTheme, so there is one palette.
 */
@Immutable
data class GuideColors(
    val panel: Color, val panelLip: Color, val card: Color, val cardLip: Color, val edge: Color, val ink: Color,
    val chip: Brush, val coral: Color, val coralTop: Color, val coralLip: Color, val onCoral: Color,
    val scrim: Color, val shade: Color,
)

val GuideLight = GuideColors(
    panel = Color(0xFFF4F5FE), panelLip = Color(0xFFCFD3F3), card = Color.White, cardLip = Color(0xFFC9CDF0), edge = Color.White,
    ink = Color(0xFF1F2A6E), chip = Brush.verticalGradient(listOf(Color(0xFF7C8FF2), Color(0xFF4F62CF))),
    coral = Color(0xFFF57C5F), coralTop = Color(0xFFFF9A7E), coralLip = Color(0xFFC4502F), onCoral = Color(0xFF1B2368),
    scrim = Color(0xB80F143E), shade = Color(0xFF1B2368),
)

val GuideDark = GuideColors(
    panel = Color(0xFF26328A), panelLip = Color(0xFF141B55), card = Color(0xFF2B398A), cardLip = Color(0xFF18205E), edge = Color(0xFF5A6AC4),
    ink = Color.White, chip = Brush.verticalGradient(listOf(Color(0xFF95A5FA), Color(0xFF5F73DC))),
    coral = Color(0xFFF98B6F), coralTop = Color(0xFFFFB39B), coralLip = Color(0xFFB9492B), onCoral = Color(0xFF1B2368),
    scrim = Color(0xB80A0E32), shade = Color.Black,
)

internal val LocalGuideColors = staticCompositionLocalOf { GuideLight }

internal val GuideTitle = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 36.sp)
internal val GuideLabel = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 31.sp)
internal val GuideBody = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp)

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
