package com.team1032.sehat5.ui.guide

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Line icons for the helper, drawn by us on a 24 x 24 grid (no icon library). Tint them with `Icon`. */
internal object GuideIcons {
    val Check = icon("${circle(12f, 12f, 9f)}M8 12.4l2.8 2.8L16 9.6")
    val Pill = icon("M7 7.5h10a4.5 4.5 0 0 1 0 9H7a4.5 4.5 0 0 1 0 -9zM12 7.5v9")
    val Chart = icon("M4 20V4M4 20h16M8 15l4 -4 3 2 5 -6")
    val Phone = icon("M6 3h3l2 5-2.5 1.8a12 12 0 0 0 5.7 5.7L16 13l5 2v3a3 3 0 0 1-3 3A15 15 0 0 1 3 6a3 3 0 0 1 3-3z")
    val Date = icon("M7 5h10a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM4 10h16M8 3v4M16 3v4")
    val Clock = icon("${circle(12f, 13f, 8f)}M12 9v4l3 2M5 3L2.5 5.5M19 3l2.5 2.5")
    val Sheet = icon("M6 3h8l4 4v14H6zM14 3v4h4M9 12h6M9 16h6")
    val Gear = icon("${circle(12f, 12f, 3.2f)}M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1")
    val People = icon("${circle(9f, 8f, 3.5f)}M2.5 20a6.5 6.5 0 0 1 13 0M16 5a3.5 3.5 0 0 1 0 6.600M18.500 14.500a6.500 6.500 0 0 1 3 5.500")
    val Mic = icon("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3")
    val Go = icon("M9 5l7 7-7 7", 2.6f)
    val Back = icon("M15 5l-7 7 7 7", 2.4f)
    val Close = icon("M6 6l12 12M18 6L6 18", 2.8f)
    val Say = icon("M4 9.5v5h3.5L12 18V6L7.5 9.5zM15.5 9a4 4 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11")
    val More = icon("M4 7h16M4 12h16M4 17h10")

    fun of(i: GuideIntent): ImageVector = when (i) {
        GuideIntent.CHECK -> Check
        GuideIntent.MEDICINES -> Pill
        GuideIntent.RESULTS -> Chart
        GuideIntent.CALL_FAMILY -> Phone
        GuideIntent.STRIP_DATE -> Date
        GuideIntent.REMINDER_TIMES -> Clock
        GuideIntent.DOCTOR_SHEET, GuideIntent.REFERRALS -> Sheet
        GuideIntent.SETTINGS -> Gear
        GuideIntent.PEOPLE -> People
    }

    private fun circle(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    private fun icon(path: String, stroke: Float = 2.1f) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()
}
