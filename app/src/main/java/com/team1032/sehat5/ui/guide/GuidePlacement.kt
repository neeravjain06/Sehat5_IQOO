package com.team1032.sehat5.ui.guide

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Something on the screen the bear should keep clear of. [button]: it can be pressed, so it matters most. */
data class GuideObstacle(val bounds: Rect, val button: Boolean)

/**
 * Where the floating bear and the pointing bubble go. Pure geometry, in pixels, so it is unit-tested.
 * A helper that hides the button someone needs is worse than no helper.
 */
object GuidePlacement {
    private const val STEPS = 60

    /**
     * The best top edge for a [size] px bear at [left], between [minTop] and [maxTop]: clear of buttons first,
     * then of text, then as near to [wanted] as possible. Many screens are full of wide buttons, so there
     * may be no clear spot; then it covers the edge of a wide button, never its middle.
     */
    fun bestTop(left: Float, size: Float, minTop: Float, maxTop: Float, wanted: Float, obstacles: List<GuideObstacle>): Float {
        if (maxTop <= minTop) return max(0f, maxTop)
        val start = wanted.coerceIn(minTop, maxTop)
        val tops = listOf(start) + (0..STEPS).map { minTop + (maxTop - minTop) * it / STEPS }
        return tops.minBy { top -> cost(Rect(left, top, left + size, top + size), obstacles) + abs(top - start) / (maxTop - minTop) * 0.5f }
    }

    fun clear(box: Rect, obstacles: List<GuideObstacle>): Boolean = obstacles.none { overlap(box, it.bounds) > 0f }

    private fun cost(box: Rect, obstacles: List<GuideObstacle>): Float = obstacles.sumOf { o ->
        val hit = overlap(box, o.bounds)
        if (hit <= 0f) return@sumOf 0.0
        val ofBear = hit / (box.width * box.height)
        if (!o.button) return@sumOf 1.0 * ofBear
        val ofButton = hit / (o.bounds.width * o.bounds.height)
        val hidesMiddle = if (box.contains(o.bounds.center)) 20.0 else 0.0
        2.0 * ofBear + 10.0 * ofButton + hidesMiddle
    }.toFloat()

    private fun overlap(a: Rect, b: Rect): Float =
        max(0f, min(a.right, b.right) - max(a.left, b.left)) * max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))

    /** Pointing screen: where the bubble and the "hear again / close" bar go around the lit-up button. */
    data class Around(val bubbleTop: Float, val bubbleAbove: Boolean, val barTop: Float)

    /** The bubble sits above the button, or below when there is no room. The bar sits at the bottom, or at the top when the button is there. */
    fun around(target: Rect, height: Float, bubble: Float, bar: Float, gap: Float): Around {
        val above = target.top - gap - bubble >= 0f
        val bubbleTop = if (above) target.top - gap - bubble else min(target.bottom + gap, max(0f, height - bubble))
        val lowest = if (above) target.bottom else bubbleTop + bubble
        val barFitsBelow = height - bar >= lowest + gap / 2
        return Around(bubbleTop, above, if (barFitsBelow) height - bar else 0f)
    }
}
