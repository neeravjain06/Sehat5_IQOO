package com.team1032.sehat5.core.voice

/**
 * Shared between [Speaker] and [VoskAsr]: while the app is talking (and a short tail after), anything
 * the mic hears is the app's own voice. Prompts contain "हां", so a replayed prompt could otherwise
 * answer its own question. Process-wide because Speaker lives in the Activity and Vosk in the container.
 */
object VoiceGate {
    const val TAIL_MS = 400L

    /** If the engine never says it finished, the mic works again after this long instead of never. */
    const val MAX_SHUT_MS = 30_000L
    @Volatile private var quietFrom = 0L
    @Volatile private var current: String? = null

    /** Utterance [id] started. */
    @Synchronized fun speaking(id: String?, now: Long = System.currentTimeMillis()) { current = id; quietFrom = now + MAX_SHUT_MS }

    /**
     * Utterance [id] ended. A late "stopped" callback for a line that was cut off by a newer one is
     * ignored, so the gate stays shut while the newer line plays. [id] null = everything stopped.
     */
    @Synchronized fun done(id: String?, now: Long = System.currentTimeMillis()) {
        if (id != null && current != null && id != current) return
        current = null
        quietFrom = now + TAIL_MS
    }

    /** True when a heard word may be the person, not the app's own voice. */
    fun open(now: Long = System.currentTimeMillis()): Boolean = now >= quietFrom

}
