package com.team1032.sehat5.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.theme.Sehat
import kotlinx.coroutines.launch

// Artwork from sehat5-ui-handoff/assets/*.svg, drawn with Canvas so the scene takes the live theme colours.

private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

private object Scene {
    val far = svg("M0 168L58 112L110 146L176 78L236 130L300 92L390 140V300H0Z")
    val snow1 = svg("M176 78L192 98L182 96L170 108L164 92Z")
    val snow2 = svg("M300 92L314 108L304 106L294 116L288 104Z")
    val mid = svg("M0 208L72 160L132 196L214 146L292 196L390 160V300H0Z")
    val near = svg("M0 238L96 204L188 236L270 206L390 232V300H0Z")
    val trees = listOf(
        "40,202 27,236 53,236", "40,185 30,217 50,217", "66,216 56,242 76,242", "66,203 59,228 73,228",
        "300,194 286,232 314,232", "300,175 289,211 311,211", "330,212 319,240 341,240", "330,198 322,225 338,225",
        "356,204 344,236 368,236", "356,188 347,218 365,218",
    ).map { pts -> svg("M" + pts.replace(" ", "L").replace(",", " ") + "Z") }
    val river = svg("M150 300C170 272 214 268 204 250C196 238 222 230 240 226L252 230C232 236 222 242 230 254C242 272 210 282 196 300Z")
    val ground = svg("M0 270Q110 248 200 266T390 262V300H0Z")
}

/**
 * Mountain scene, 390 x 300 at full width, drawn behind the top of a screen; content goes over it.
 * The bottom edge melts into the screen background.
 */
@Composable
/** [ground]: false leaves out the curved strip in the screen colour (scene inside a card). */
fun MountainHeader(modifier: Modifier = Modifier, ground: Boolean = true) {
    val c = Sehat.colors
    Canvas(modifier.fillMaxWidth().aspectRatio(390f / 300f)) {
        scale(size.width / 390f, pivot = Offset.Zero) {
            drawRect(c.sceneSky, size = Size(390f, 300f))
            drawCircle(c.sceneSun, 26f, Offset(292f, 72f))
            drawPath(Scene.far, c.sceneMountainFar)
            drawPath(Scene.snow1, c.sceneSnow); drawPath(Scene.snow2, c.sceneSnow)
            drawPath(Scene.mid, c.sceneMountainMid)
            drawPath(Scene.near, c.sceneMountainNear)
            Scene.trees.forEach { drawPath(it, c.sceneTree) }
            drawPath(Scene.river, c.sceneRiver)
            if (ground) drawPath(Scene.ground, c.background)
            // Solid strip under the curve so the anti-aliased bottom edge never shows the sky through.
            if (ground) drawRect(c.background, Offset(0f, 276f), Size(390f, 30f))
        }
    }
}

enum class BuddyKind { Sun, Blob, Calm }

private val BlobBody = Color(0xFF8EA1F7)
private val Face = Color(0xFF1B2266)
private val Cheek = Color(0xFFF7A8C0)
private val SunBody = Color(0xFFFFC23D)
private val SunCheek = Color(0xFFFF9A7A)
private val mouth = svg("M53 70q8 8 16 0")
private val calmEyes = svg("M44 60q6 6 12 0M66 60q6 6 12 0")
private val sunEyes = svg("M38 50q7-9 14 0M68 50q7-9 14 0")
private val sunMouth = svg("M40 64q20 26 40 0z")

/** The friendly characters. Decorative only: hidden from TalkBack. [width] in dp; height follows (120:96). */
@Composable
fun Buddy(kind: BuddyKind, width: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.width(width).aspectRatio(120f / 96f)) {
        scale(size.width / 120f, pivot = Offset.Zero) {
            val line = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (kind == BuddyKind.Sun) {
                drawCircle(SunBody, 44f, Offset(60f, 58f))
                drawPath(sunEyes, Face, style = line)
                drawPath(sunMouth, Color.White); drawPath(sunMouth, Face, style = line)
                drawCircle(SunCheek, 5f, Offset(34f, 66f)); drawCircle(SunCheek, 5f, Offset(86f, 66f))
            } else {
                blob()
                if (kind == BuddyKind.Blob) {
                    drawCircle(Face, 6f, Offset(50f, 58f)); drawCircle(Face, 6f, Offset(72f, 58f))
                } else drawPath(calmEyes, Face, style = line)
                drawPath(mouth, Face, style = line)
                drawCircle(Cheek, 4f, Offset(40f, 70f)); drawCircle(Cheek, 4f, Offset(82f, 70f))
            }
        }
    }
}

private fun DrawScope.blob() {
    drawCircle(BlobBody, 26f, Offset(36f, 60f))
    drawCircle(BlobBody, 28f, Offset(60f, 40f))
    drawCircle(BlobBody, 26f, Offset(86f, 58f))
    drawRoundRect(BlobBody, Offset(24f, 52f), Size(74f, 36f), CornerRadius(18f))
}

/**
 * Pull cord for light/dark (top right of Home). Tap or pull down: the cord stretches 36 -> 64dp,
 * springs back and [onToggle] fires. The touch target is 64dp wide.
 */
@Composable
fun ThemeCord(onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val c = Sehat.colors
    val len = remember { Animatable(36f) }
    val scope = rememberCoroutineScope()
    val px = LocalDensity.current.density
    val label = stringResource(R.string.theme_toggle)
    fun pull() = scope.launch {
        len.animateTo(64f, tween(180)); onToggle()
        len.animateTo(36f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    Column(
        modifier.width(64.dp)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(role = Role.Switch, onClick = { pull() })
            .pointerInput(Unit) {
                var pulled = 36f
                detectVerticalDragGestures(
                    onDragEnd = { scope.launch { if (pulled > 52f) onToggle(); pulled = 36f; len.animateTo(36f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) } },
                    onVerticalDrag = { _, dy -> pulled = (pulled + dy / px).coerceIn(36f, 72f); scope.launch { len.snapTo(pulled) } },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.width(4.dp).height(len.value.dp).background(c.progress))
        Box(Modifier.size(32.dp, 44.dp).background(c.accent, Pill))
    }
}
