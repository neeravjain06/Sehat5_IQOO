package com.team1032.sehat5.ui.guide

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.team1032.sehat5.R
import kotlin.math.roundToInt

/** The buttons now on screen that the helper can point at. Screens fill this with [guideTarget]. */
class GuideTargets {
    internal class Spot(val bring: BringIntoViewRequester) { var bounds by mutableStateOf<Rect?>(null) }
    internal val spots = mutableStateMapOf<GuideTarget, Spot>()
    internal var onPressed: (GuideTarget) -> Unit = {}
}

/** Null where there is no helper (the check, previews, tests): [guideTarget] then does nothing. */
val LocalGuideTargets = staticCompositionLocalOf<GuideTargets?> { null }

/** Marks a screen's own button, so the helper can scroll to it and point at it. The button keeps its own behaviour. */
fun Modifier.guideTarget(target: GuideTarget): Modifier = composed {
    val all = LocalGuideTargets.current ?: return@composed Modifier
    val spot = remember { GuideTargets.Spot(BringIntoViewRequester()) }
    DisposableEffect(all, target) {
        all.spots[target] = spot
        // During a screen change the new screen may have registered already: remove only our own.
        onDispose { if (all.spots[target] === spot) all.spots.remove(target) }
    }
    Modifier
        .bringIntoViewRequester(spot.bring)
        .onGloballyPositioned { spot.bounds = Rect(it.positionInRoot(), it.size.toSize()) }
        // Watches the press without taking it, so pointing ends when they do what was asked.
        .pointerInput(target) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Final)
                    if (e.type == PointerEventType.Release) all.onPressed(target)
                }
            }
        }
}

@StringRes
internal fun pointLine(t: GuideTarget): Int = when (t) {
    GuideTarget.START_CHECK -> R.string.guide_point_check
    GuideTarget.STRIP_DATE -> R.string.guide_point_strip
    GuideTarget.REMINDER_TIMES -> R.string.guide_point_times
    GuideTarget.DOCTOR_SHEET -> R.string.guide_point_doctor
}

/**
 * Everything dims except the real button at [target] (in this overlay's own pixels). Touches are blocked
 * around the button but not on it: the person presses the app's own button, so they learn where it is.
 */
@Composable
internal fun GuidePointer(target: Rect, text: String, onHear: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalGuideColors.current
    val insets = WindowInsets.safeDrawing
    val topInset = insets.getTop(LocalDensity.current)
    val bottomInset = insets.getBottom(LocalDensity.current)
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val pad = 4.dp.toPx()
            val hole = Rect(target.left - pad, target.top - pad, target.right + pad, target.bottom + pad)
            val corner = CornerRadius(minOf(hole.height / 2, 24.dp.toPx()))
            clipPath(Path().apply { addRoundRect(RoundRect(hole, corner)) }, ClipOp.Difference) { drawRect(c.scrim) }
            drawRoundRect(c.coral, hole.topLeft, hole.size, corner, Stroke(6.dp.toPx()))
        }
        Blockers(target)
        Layout(content = {
            Bubble(text)
            Canvas(Modifier.size(44.dp, 30.dp)) {
                val p = Path().apply { moveTo(2.dp.toPx(), 0f); lineTo(size.width - 2.dp.toPx(), 0f); lineTo(size.width / 2, size.height); close() }
                drawPath(p, c.panelLip)
                drawPath(Path().apply { addPath(p, Offset(0f, -7.dp.toPx())) }, c.panel)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), Arrangement.spacedBy(12.dp)) {
                PointerButton(GuideIcons.Say, stringResource(R.string.guide_hear), Modifier.weight(1.25f), onHear)
                PointerButton(GuideIcons.Close, stringResource(R.string.guide_close), Modifier.weight(1f), onClose)
            }
        }, modifier = Modifier.fillMaxSize()) { items, limits ->
            val loose = Constraints(maxWidth = limits.maxWidth)
            val (bubble, tail, bar) = items.map { it.measure(loose) }
            val gap = 34.dp.roundToPx()
            // Keep the bubble and the bar clear of the status bar and the gesture bar.
            val at = GuidePlacement.around(target, (limits.maxHeight - bottomInset).toFloat(), bubble.height.toFloat(), bar.height.toFloat(), gap.toFloat(), topInset.toFloat())
            layout(limits.maxWidth, limits.maxHeight) {
                // The tail points down at the button; below the button the lit ring is enough.
                if (at.bubbleAbove) tail.place((target.center.x - tail.width / 2).roundToInt().coerceIn(44.dp.roundToPx(), maxOf(44.dp.roundToPx(), limits.maxWidth - 88.dp.roundToPx())), at.bubbleTop.roundToInt() + bubble.height - 1)
                bubble.place(0, at.bubbleTop.roundToInt())
                bar.place(0, at.barTop.roundToInt())
            }
        }
    }
}

@Composable
private fun Bubble(text: String) {
    val c = LocalGuideColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp)
            .raised(RoundedCornerShape(30.dp), c.panel, c.panelLip, c.shade, c.edge, 7.dp, 14.dp)
            .padding(start = 8.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Bear(BearFace.POINT, 100.dp)
        Text(text, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = GuideTitle.copy(fontSize = GuideLabel.fontSize * 1.06f), color = c.ink)
    }
}

@Composable
private fun PointerButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGuideColors.current
    Pressable(onClick, CircleShape, modifier.heightIn(min = 68.dp)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(26.dp), tint = c.ink)
            Text(label, Modifier.weight(1f, fill = false), style = GuideLabel, color = c.ink)
        }
    }
}

/** Four invisible walls around the button. One full-screen layer with a hole would still take the button's touches. */
@Composable
private fun Blockers(target: Rect) = Layout(content = {
    repeat(4) {
        Box(Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
    }
}, modifier = Modifier.fillMaxSize()) { items, limits ->
    val w = limits.maxWidth; val h = limits.maxHeight
    val l = target.left.roundToInt().coerceIn(0, w); val r = target.right.roundToInt().coerceIn(l, w)
    val t = target.top.roundToInt().coerceIn(0, h); val b = target.bottom.roundToInt().coerceIn(t, h)
    val top = items[0].measure(Constraints.fixed(w, t))
    val bottom = items[1].measure(Constraints.fixed(w, h - b))
    val left = items[2].measure(Constraints.fixed(l, b - t))
    val right = items[3].measure(Constraints.fixed(w - r, b - t))
    layout(w, h) { top.place(0, 0); bottom.place(0, b); left.place(0, t); right.place(r, t) }
}
