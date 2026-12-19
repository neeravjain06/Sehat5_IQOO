package com.team1032.sehat5.core.voice

import com.team1032.sehat5.core.model.Asr

/**
 * Listens for the memory words for up to [budgetMs]. One [Asr.listen] ends at the first pause, and
 * people say "फूल ... दाल ... कुर्सी" with pauses, so this listens again until the time is used up or
 * [enough] is true. [onNew] gets the words heard so far after each phrase. Returns every word index heard.
 */
suspend fun Asr.hearWords(
    budgetMs: Long,
    clock: () -> Long = System::currentTimeMillis,
    enough: (Set<Int>) -> Boolean,
    onNew: (Set<Int>) -> Unit = {},
): Set<Int> {
    val end = clock() + budgetMs
    var heard = emptySet<Int>()
    while (true) {
        val left = end - clock()
        if (left < MIN_SLICE_MS) return heard
        val t = clock()
        val text = listen(Grammars.RECALL, left).text
        // Nothing, and at once: no mic, no model or English. Taps only, so don't spin.
        if (text == null && clock() - t < MIN_SLICE_MS) return heard
        val more = heard + Grammars.recall(text)
        if (more != heard) { heard = more; onNew(heard) }
        if (enough(heard)) return heard
    }
}

private const val MIN_SLICE_MS = 800L
