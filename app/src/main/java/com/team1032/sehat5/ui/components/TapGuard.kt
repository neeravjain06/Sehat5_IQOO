package com.team1032.sehat5.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Shaky or impatient hands double tap. When one tap replaces the question with the next one, the
 * second tap lands on the new question and answers it, which could raise a false flag. An answer
 * counts only if nothing changed on screen in the last [gapMs].
 */
class TapGuard(private val gapMs: Long = GAP_MS, private val clock: () -> Long = SystemClock::uptimeMillis) {
    private var last = clock()

    /** The question just changed (by tap, voice or a new step). */
    fun touch() { last = clock() }

    /** True if this tap is a real answer; taps right after a change are ignored. */
    fun allow(): Boolean {
        if (clock() - last < gapMs) return false
        touch()
        return true
    }

    companion object { const val GAP_MS = 600L }
}

/**
 * Swallows touches for the first moment after any of [keys] changes (a new step appeared). The end time is
 * taken here, when the step is drawn: a pointerInput block only starts running at the first touch, so a
 * clock read inside it would swallow the first real tap of every step.
 */
@Composable
fun Modifier.ignoreTouchesAtFirst(vararg keys: Any?): Modifier {
    val until = remember(*keys) { SystemClock.uptimeMillis() + TapGuard.GAP_MS }
    return pointerInput(until) {
        awaitPointerEventScope {
            while (SystemClock.uptimeMillis() < until) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (SystemClock.uptimeMillis() < until) e.changes.forEach { it.consume() }
            }
        }
    }
}
