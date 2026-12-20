package com.team1032.sehat5.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Line icons drawn in code (no icon library, no emoji): one stroke weight, ink = the text colour around them.

/** Speaker with two sound waves ("Hear again"). */
@Composable
fun SpeakerIcon(size: Dp = 24.dp, ink: Color = LocalContentColor.current) = Canvas(Modifier.size(size)) {
    val w = this.size.width; val h = this.size.height
    val line = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val body = Path().apply {
        moveTo(w * .08f, h * .38f); lineTo(w * .26f, h * .38f); lineTo(w * .48f, h * .18f)
        lineTo(w * .48f, h * .82f); lineTo(w * .26f, h * .62f); lineTo(w * .08f, h * .62f); close()
    }
    drawPath(body, ink, style = line)
    for (r in listOf(.16f, .32f)) {
        drawArc(ink, -45f, 90f, false, Offset(w * (.5f - r), h * .5f - w * r), Size(w * 2 * r, w * 2 * r), style = line)
    }
}

/** Backspace key: a tag pointing left with an x ("Erase last"). */
@Composable
fun EraseIcon(size: Dp = 24.dp, ink: Color = LocalContentColor.current) = Canvas(Modifier.size(size)) {
    val w = this.size.width; val h = this.size.height
    val sw = 2.dp.toPx()
    val tag = Path().apply {
        moveTo(w * .34f, h * .2f); lineTo(w * .94f, h * .2f); lineTo(w * .94f, h * .8f); lineTo(w * .34f, h * .8f); lineTo(w * .06f, h * .5f); close()
    }
    drawPath(tag, ink, style = Stroke(width = sw, join = StrokeJoin.Round))
    drawLine(ink, Offset(w * .5f, h * .36f), Offset(w * .78f, h * .64f), sw, StrokeCap.Round)
    drawLine(ink, Offset(w * .78f, h * .36f), Offset(w * .5f, h * .64f), sw, StrokeCap.Round)
}

/** Tick ("taken", ticked checklist rows). */
@Composable
fun TickIcon(size: Dp = 20.dp, ink: Color = LocalContentColor.current) = Canvas(Modifier.size(size)) {
    val w = this.size.width; val h = this.size.height
    val tick = Path().apply { moveTo(w * .12f, h * .52f); lineTo(w * .4f, h * .78f); lineTo(w * .88f, h * .24f) }
    drawPath(tick, ink, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Gear ("Settings"): a ring with eight teeth and a hub. */
@Composable
fun GearIcon(size: Dp = 24.dp, ink: Color = LocalContentColor.current) = Canvas(Modifier.size(size)) {
    val w = this.size.width
    val c = Offset(w / 2, this.size.height / 2)
    val line = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(ink, w * .27f, c, style = line)
    drawCircle(ink, w * .1f, c, style = line)
    for (i in 0 until 8) {
        val a = Math.toRadians(i * 45.0)
        val dx = kotlin.math.cos(a).toFloat(); val dy = kotlin.math.sin(a).toFloat()
        drawLine(ink, c + Offset(dx, dy) * (w * .3f), c + Offset(dx, dy) * (w * .44f), 3.dp.toPx(), StrokeCap.Round)
    }
}
