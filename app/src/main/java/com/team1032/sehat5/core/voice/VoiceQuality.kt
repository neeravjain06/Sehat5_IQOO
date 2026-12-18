package com.team1032.sehat5.core.voice

/**
 * PRD §5.1: if the person chose to carry on in a noisy room, answers heard by voice are less
 * trustworthy. They stay valid (scoring needs quality ≥ 0.5) but are marked down; taps are unaffected.
 */
object VoiceQuality {
    const val NOISY_VOICE = 0.6f

    fun of(usedVoice: Boolean, noisyRoom: Boolean): Float = if (usedVoice && noisyRoom) NOISY_VOICE else 1f
}
