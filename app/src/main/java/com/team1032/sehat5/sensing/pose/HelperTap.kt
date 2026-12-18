package com.team1032.sehat5.sensing.pose

/**
 * Helper-tap fallback (PRD §5.2): when the camera can't follow the person, a helper taps once at each full
 * stand. Time and the WHO flag only (no t_full5, so no leg power); the step reports quality 0.5.
 */
class HelperTap(private val startMs: Long, private val target: Int = 5) {
    var taps = 0
        private set

    /** Returns the result on the 5th tap, else null. */
    fun tap(tMs: Long): StsResult? {
        if (taps >= target) return null
        taps++
        return if (taps == target) StsResult(taps, (tMs - startMs) / 1000.0, null, completed = true) else null
    }

    /** The helper says the person couldn't finish: an ICOPE "not completed" flag, never NOT_DONE. */
    fun couldNotFinish() = StsResult(taps, null, null, completed = false)
}
