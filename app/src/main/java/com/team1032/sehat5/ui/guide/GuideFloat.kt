package com.team1032.sehat5.ui.guide

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Resting size: small enough for the strip above the heading on the reskinned Home, still far over 64dp. */
internal val BEAR = 92.dp
internal val BEAR_OPEN = 108.dp
internal val Pop = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val EDGE = 8.dp

/** Where the bear is. The person's own choice of side and height ([wanted]) is kept; [top] steps aside for buttons. */
@Stable
internal class BearPlace(val size: Float, val sizeOpen: Float, val edge: Float) {
    /** The side the person chose. [onRight] is where it is now: the other side when theirs has no free spot. */
    var prefersRight = true
    var onRight by mutableStateOf(true)
    var wanted by mutableFloatStateOf(0f)
    var top by mutableFloatStateOf(0f)
    var drag by mutableStateOf<Offset?>(null)
    /** The "Need help?" label: until the first use, and only where it hides nothing. */
    var label by mutableStateOf(false)
    var onDrop: (Offset) -> Unit = {}
    var onUsed: () -> Unit = {}
    var width = 0f; var minTop = 0f; var maxTop = 0f; var cornerTop = 0f

    fun left(open: Boolean): Float { val s = if (open) sizeOpen else size; return if (onRight) width - edge - s else edge }
    /** [keepSide]: just dropped there by hand, so it must not jump to the other side. */
    fun settle(obstacles: List<GuideObstacle>, keepSide: Boolean = false) {
        if (keepSide) { onRight = prefersRight; top = GuidePlacement.bestTop(left(false), size, minTop, maxTop, wanted, obstacles); return }
        val s = GuidePlacement.bestSpot(width, edge, size, minTop, maxTop, wanted, prefersRight, obstacles)
        onRight = s.onRight; top = s.top
    }
}

@Composable
internal fun rememberBearPlace(
    width: Float, height: Float, topInset: Float, bottomInset: Float, origin: Offset, route: String?, scrolls: Int, resting: Boolean,
): BearPlace {
    val view = LocalView.current
    val density = LocalDensity.current
    var right by rememberSaveable { mutableStateOf(true) }
    var share by rememberSaveable { mutableFloatStateOf(0.62f) }  // height on the screen, kept across a language switch
    var used by rememberSaveable { mutableStateOf(false) }
    val p = remember(density) { with(density) { BearPlace(BEAR.toPx(), BEAR_OPEN.toPx(), EDGE.toPx()) }.apply { prefersRight = right; onRight = right; top = share * height } }
    p.width = width
    p.minTop = topInset + p.edge
    p.maxTop = height - bottomInset - p.size - p.edge
    p.cornerTop = height - bottomInset - p.sizeOpen - p.edge
    p.wanted = share * height

    fun look() = view.guideObstacles().map { it.copy(bounds = it.bounds.translate(-origin.x, -origin.y)) }
    // A new screen, or the end of a scroll: step aside if a button is now underneath.
    LaunchedEffect(route, scrolls, resting, width, height) {
        if (!resting) { p.label = false; return@LaunchedEffect }
        delay(if (scrolls == 0) 900 else 500)
        if (p.drag != null) return@LaunchedEffect
        val found = look()
        p.settle(found)
        val labelBox = with(density) { 176.dp.toPx() }.let { w -> if (p.onRight) Rect(p.left(false) - w, p.top, p.left(false), p.top + p.size) else Rect(p.left(false) + p.size, p.top, p.left(false) + p.size + w, p.top + p.size) }
        p.label = !used && GuidePlacement.clear(labelBox, found)
    }
    p.onDrop = { at ->
        right = at.x + p.size / 2 > width / 2; share = if (height > 0f) at.y / height else share
        p.prefersRight = right; p.wanted = at.y; p.settle(look(), keepSide = true); used = true
    }
    p.onUsed = { used = true; p.label = false }
    return p
}

/** The bear itself: tap to open, drag to move. When open it sits in the corner under the popup. */
@Composable
internal fun FloatingBear(p: BearPlace, face: BearFace, open: Boolean, onTap: () -> Unit) {
    val dragging = p.drag
    val goal = dragging ?: Offset(p.left(open), if (open) p.cornerTop else p.top)
    val at by animateOffsetAsState(goal, if (dragging != null) snap() else tween(360, easing = Pop), label = "bear")
    val size by animateDpAsState(if (open) BEAR_OPEN else BEAR, tween(300), label = "bearSize")
    val bob = remember { Animatable(0f) }
    // A few slow bobs when it first appears, then it rests. Compose skips them when animations are off.
    LaunchedEffect(Unit) { repeat(4) { bob.animateTo(-7f, tween(1300, easing = FastOutSlowInEasing)); bob.animateTo(0f, tween(1300, easing = FastOutSlowInEasing)) } }

    val name = stringResource(if (open) R.string.guide_close else R.string.guide_help_desc)
    val move = stringResource(R.string.guide_move)
    AnimatedVisibility(p.label && !open && dragging == null, enter = fadeIn(), exit = fadeOut()) { HelpLabel(p, at) }
    Box(
        Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
            .guideOwn()
            .semantics {
                contentDescription = name
                if (!open) customActions = listOf(CustomAccessibilityAction(move) { p.onDrop(Offset(if (p.onRight) 0f else p.width - p.size, p.top)); true })
            }
            .pointerInput(open) {
                if (open) return@pointerInput
                detectDragGestures(
                    onDragStart = { p.drag = Offset(p.left(false), p.top); p.label = false },
                    onDragEnd = { p.drag?.let { p.drag = null; p.onDrop(it) } },
                    onDragCancel = { p.drag = null },
                ) { change, by ->
                    change.consume()
                    p.drag = p.drag?.let { Offset((it.x + by.x).coerceIn(0f, p.width - p.size), (it.y + by.y).coerceIn(p.minTop, maxOf(p.minTop, p.maxTop))) }
                }
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { p.onUsed(); onTap() }
            .graphicsLayer { translationY = bob.value.dp.toPx() },
    ) { Bear(face, size) }
}

@Composable
private fun HelpLabel(p: BearPlace, at: Offset) {
    val c = LocalGuideColors.current
    Text(
        stringResource(R.string.guide_help), style = GuideLabel, color = c.ink, maxLines = 1,
        modifier = Modifier
            .clearAndSetSemantics { }  // the bear already says this
            .layout { m, limits ->
                val t = m.measure(limits.copy(minWidth = 0, minHeight = 0))
                layout(t.width, t.height) {
                    val x = if (p.onRight) at.x - t.width - 6.dp.toPx() else at.x + p.size + 6.dp.toPx()
                    t.place(x.roundToInt(), (at.y + (p.size - t.height) / 2).roundToInt())
                }
            }
            .raised(RoundedCornerShape(22.dp), c.card, c.cardLip, c.shade, c.edge)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    )
}
