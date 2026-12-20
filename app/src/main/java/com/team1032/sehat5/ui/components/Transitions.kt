package com.team1032.sehat5.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

// Screen changes: a short "shared axis" slide + fade. Forward comes in from the right, Back reverses it.
// Small travel (1/5 of the width) and no bounce, so it reads as calm for older eyes. With the phone's
// animations turned off, Compose skips these automatically.
private const val MS = 320
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val TRAVEL = 5  // 1/5 of the width

private fun enter(forward: Boolean): EnterTransition =
    slideInHorizontally(tween(MS, easing = Emphasized)) { w -> if (forward) w / TRAVEL else -w / TRAVEL } +
        fadeIn(tween(MS / 2, delayMillis = MS / 4))

private fun exit(forward: Boolean): ExitTransition =
    slideOutHorizontally(tween(MS, easing = Emphasized)) { w -> if (forward) -w / TRAVEL else w / TRAVEL } +
        fadeOut(tween(MS / 4))

/** For NavHost: `enterTransition = { NavMotion.enter }` etc. */
object NavMotion {
    val enter = enter(forward = true)
    val exit = exit(forward = true)
    val popEnter = enter(forward = false)
    val popExit = exit(forward = false)
}

/** For AnimatedContent over ordered steps (onboarding): direction from the step order. */
fun <T : Comparable<T>> AnimatedContentTransitionScope<T>.stepMotion(): ContentTransform {
    val forward = targetState > initialState
    return enter(forward) togetherWith exit(forward)
}
