package com.team1032.sehat5.ui.guide

/** What the helper is doing. Pure, so every step is unit-tested without a screen. */
sealed interface GuideState {
    /** Only the floating bear is showing. */
    data object Closed : GuideState

    /** The popup is open. [misses]: times in a row the answer was not understood. */
    data class Open(val more: Boolean = false, val listening: Boolean = false, val misses: Int = 0) : GuideState {
        /** Say "didn't catch that" and offer the mic again. */
        val unsure: Boolean get() = !listening && misses > 0
        /** Stop asking them to speak; they choose by tapping. */
        val tapsOnly: Boolean get() = !listening && misses >= MAX_MISSES
    }

    /** On [route], pointing at [target] once that button is on screen. */
    data class Pointing(val route: String, val target: GuideTarget) : GuideState

    companion object { const val MAX_MISSES = 2 }
}

/** What the screen must do after a choice. */
sealed interface GuideAction {
    data class Go(val route: String) : GuideAction
    data object CallFamily : GuideAction
}

fun GuideState.open(): GuideState = if (this is GuideState.Open) this else GuideState.Open()

fun GuideState.showMore(more: Boolean): GuideState = if (this is GuideState.Open) GuideState.Open(more = more) else this

/** The mic button. Ignored once only taps are offered. */
fun GuideState.listen(): GuideState = if (this is GuideState.Open && !tapsOnly) copy(listening = true) else this

/** The mic closed without a usable answer. Ignored if the person has already tapped or closed the popup. */
fun GuideState.notUnderstood(): GuideState =
    if (this is GuideState.Open && listening) copy(listening = false, misses = misses + 1) else this

/** The mic was refused: don't ask for speech again, they choose by tapping. */
fun GuideState.micRefused(): GuideState = if (this is GuideState.Open) copy(listening = false, misses = GuideState.MAX_MISSES) else this

/** A choice by tap or voice. Only an open popup can choose, so a late voice answer does nothing. */
fun GuideState.choose(intent: GuideIntent): Pair<GuideState, GuideAction?> {
    if (this !is GuideState.Open) return this to null
    val route = intent.route ?: return GuideState.Closed to GuideAction.CallFamily
    val next = intent.target?.let { GuideState.Pointing(route, it) } ?: GuideState.Closed
    return next to GuideAction.Go(route)
}

/** The person moved to another screen: stop pointing at a button that is no longer there. */
fun GuideState.movedTo(route: String?): GuideState = if (this is GuideState.Pointing && this.route != route) GuideState.Closed else this
