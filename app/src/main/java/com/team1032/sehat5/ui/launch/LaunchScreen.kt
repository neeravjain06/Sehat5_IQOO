package com.team1032.sehat5.ui.launch

import android.content.Context
import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.theme.Domine
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.theme.SehatColors
import com.team1032.sehat5.ui.theme.SehatTheme
import kotlinx.coroutines.delay

// "Sunrise" launch screen. Spec and ground truth: design/sehat5-launch/launch_reference.html.
// Everything is drawn in its 200 x 260 design box; times are its keyframe % of the 3.6 s cycle.

private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)  // CSS ease-out

/** One element's eased 0..1 progress at [t] ms (CSS keyframes hold before the start, ease to the end). */
private fun p(t: Float, start: Float, end: Float) = EaseOut.transform(((t - start) / (end - start)).coerceIn(0f, 1f))

private const val FINAL_MS = 2592f   // wordmark ends at 72% of 3.6 s; everything else is done by then
private const val NAV_MS = 2800L
private const val REDUCED_HOLD_MS = 800L

private val NunitoSans = FontFamily(Font(R.font.nunito_sans, FontWeight(400), variationSettings = FontVariation.Settings(FontVariation.weight(400))))

private fun path(block: Path.() -> Unit) = Path().apply(block)
private fun poly(vararg xy: Float) = path {
    moveTo(xy[0], xy[1]); for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1]); close()
}

// Shapes in design units, ported 1:1 from the reference SVG.
private val Far = path { moveTo(0f, 200f); lineTo(40f, 150f); lineTo(70f, 178f); lineTo(104f, 120f); lineTo(140f, 168f); lineTo(170f, 140f); lineTo(200f, 165f); lineTo(200f, 260f); lineTo(0f, 260f); close() }
private val FarSnow1 = poly(104f, 120f, 115f, 135f, 108f, 133f, 100f, 142f, 95f, 131f)
private val FarSnow2 = poly(40f, 150f, 49f, 162f, 43f, 160f, 36f, 167f, 33f, 158f)
private val Mid = path { moveTo(0f, 222f); lineTo(52f, 182f); lineTo(92f, 212f); lineTo(140f, 170f); lineTo(200f, 205f); lineTo(200f, 260f); lineTo(0f, 260f); close() }
private val MidSnow = poly(140f, 170f, 150f, 183f, 143f, 181f, 136f, 188f, 132f, 178f)
private val Near = path { moveTo(0f, 244f); lineTo(60f, 220f); lineTo(112f, 240f); lineTo(160f, 222f); lineTo(200f, 236f); lineTo(200f, 260f); lineTo(0f, 260f); close() }
// Q60 238 110 252 T200 250: T reflects the control point, (2*110-60, 2*252-238) = (160, 266).
private val GroundFade = path { moveTo(0f, 252f); quadraticTo(60f, 238f, 110f, 252f); quadraticTo(160f, 266f, 200f, 250f); lineTo(200f, 260f); lineTo(0f, 260f); close() }

/** A tree: its triangles, the base centre it grows from, and its CSS animation-delay. */
private class Tree(val pivot: Offset, val delayMs: Float, vararg val parts: Path)
private val Trees = listOf(
    Tree(Offset(30f, 246f), 0f, poly(30f, 214f, 21f, 246f, 39f, 246f), poly(30f, 204f, 24f, 226f, 36f, 226f)),
    Tree(Offset(46f, 248f), 100f, poly(46f, 226f, 39f, 248f, 53f, 248f)),
    Tree(Offset(166f, 244f), 150f, poly(166f, 210f, 156f, 244f, 176f, 244f), poly(166f, 198f, 159f, 222f, 173f, 222f)),
)

private fun reducedMotion(ctx: Context) =
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * Plays once and holds the last frame, then calls [onDone] at ~2.8 s (or at once on a tap).
 * [previewMs] freezes the clock for previews and never navigates.
 */
@Composable
fun LaunchScreen(onDone: () -> Unit, previewMs: Float? = null) {
    val ctx = LocalContext.current
    val done by rememberUpdatedState(onDone)
    val reduced = remember { previewMs == null && reducedMotion(ctx) }
    val clock = remember { Animatable(previewMs ?: if (reduced) FINAL_MS else 0f) }
    LaunchedEffect(Unit) {
        if (previewMs != null) return@LaunchedEffect
        if (reduced) { delay(REDUCED_HOLD_MS); done(); return@LaunchedEffect }
        val t0 = System.currentTimeMillis()
        clock.animateTo(FINAL_MS, tween(FINAL_MS.toInt(), easing = LinearEasing))
        delay((NAV_MS - (System.currentTimeMillis() - t0)).coerceAtLeast(0))
        done()
    }
    val c = Sehat.colors
    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (previewMs == null) done() },
    ) {
        val unitPx = constraints.maxWidth / 200f
        Canvas(Modifier.fillMaxSize()) { drawScene(c, clock.value, unitPx) }

        // Wordmark block: top at 278/410 of the phone, fading in and sliding up 8 units (72% keyframe).
        val t = clock.value
        val wm = p(t, 2088f, 2592f)
        val density = LocalDensity.current
        Column(
            Modifier.fillMaxWidth()
                .offset(y = maxHeight * (278f / 410f))
                .graphicsLayer { alpha = wm; translationY = 8f * unitPx * (1f - wm) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Sizes scale with the box (30 and 12 units), like the reference, not with the font setting.
            val sp = { units: Float -> with(density) { (units * unitPx).toSp() } }
            Text(
                stringResource(R.string.launch_wordmark), color = c.heading, textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = sp(30f)),
            )
            Text(
                stringResource(R.string.launch_tagline), color = c.muted, textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = NunitoSans, fontSize = sp(12f)),
            )
        }
    }
}

private fun DrawScope.drawScene(c: SehatColors, t: Float, unitPx: Float) = scale(unitPx, unitPx, pivot = Offset.Zero) {
    // Clipped to the box so layers sliding up from below stay hidden until they enter.
    clipRect(0f, 0f, 200f, 260f) {
        // Sky, 0..20%. The two bands don't overlap, so per-shape alpha equals the reference's group opacity.
        val sky = p(t, 0f, 720f)
        drawRect(c.launchSky, Offset.Zero, Size(200f, 120f), alpha = sky)
        drawRect(c.launchSkyLow, Offset(0f, 120f), Size(200f, 130f), alpha = sky)
        // Sun (halo + disc), +90 -> 0, 20..58%.
        translate(top = 90f * (1f - p(t, 720f, 2088f))) {
            drawCircle(c.launchSunHalo, 40f, Offset(100f, 150f))
            drawCircle(c.launchSun, 30f, Offset(100f, 150f))
        }
        // Mountains, +140 -> 0: far 8..34%, mid 16..40%, near 24..46%.
        translate(top = 140f * (1f - p(t, 288f, 1224f))) {
            drawPath(Far, c.launchFar); drawPath(FarSnow1, c.launchSnow); drawPath(FarSnow2, c.launchSnow)
        }
        translate(top = 140f * (1f - p(t, 576f, 1440f))) { drawPath(Mid, c.launchMid); drawPath(MidSnow, c.launchSnow) }
        translate(top = 140f * (1f - p(t, 864f, 1656f))) { drawPath(Near, c.launchNear) }
        // Trees, scale 0 -> 1 from the base centre, 46..58% plus each one's delay.
        for (tree in Trees) {
            val k = p(t, 1656f + tree.delayMs, 2088f + tree.delayMs)
            if (k <= 0f) continue
            withTransform({ scale(k, k, pivot = tree.pivot) }) { tree.parts.forEach { drawPath(it, c.launchTree) } }
        }
        drawPath(GroundFade, c.background)
    }
}

@Preview(name = "Final, light", widthDp = 390, heightDp = 800)
@Preview(name = "Final, dark", widthDp = 390, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LaunchFinalPreview() = SehatTheme { LaunchScreen(onDone = {}, previewMs = FINAL_MS) }

@Preview(name = "1.2 s, light", widthDp = 390, heightDp = 800)
@Composable
private fun LaunchMidPreview() = SehatTheme { LaunchScreen(onDone = {}, previewMs = 1200f) }

