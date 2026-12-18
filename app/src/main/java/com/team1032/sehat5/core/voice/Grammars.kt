package com.team1032.sehat5.core.voice

/**
 * Grammar lists for Vosk (TECH_STACK §7.6). Every word here was checked against the
 * vosk-model-small-hi-0.22 vocabulary with scripts/voice/vocab_check.py (17 Dec 2026: all present)
 * and tried on synthetic Hindi speech with scripts/voice/asr_probe.py.
 *
 * Two lessons from that probe, both built in here:
 * 1. Give each answer ONE spelling. With both हाँ and हां in the grammar, "yes" scored 0.5 and failed
 *    the 0.6 gate; with only हां it scored 1.0.
 * 2. Include "don't know" filler words. Without them, "मुझे याद नहीं" was forced onto कुर्सी at 0.75,
 *    a false recall. With मुझे / याद / नहीं / पता / भूल in the grammar it is heard as itself.
 *
 * Grammar JSON must be raw UTF-8: Vosk does not decode \uXXXX escapes and silently drops the word.
 */
object Grammars {
    const val UNK = "[unk]"

    /** Same order as MemoryScoring.WORD_KEYS: the 3 targets, then the 6 distractors. */
    val RECALL_WORDS = listOf("फूल", "दरवाज़ा", "चावल", "पत्ता", "खिड़की", "दाल", "पेड़", "कुर्सी", "रोटी")
    private val FILLER = listOf("मुझे", "याद", "नहीं", "पता", "भूल", "गया", "गई", "और")
    val RECALL = RECALL_WORDS + FILLER + UNK

    val YES = listOf("हां", "जी")
    val NO = listOf("नहीं", "ना")
    val YES_NO = YES + NO + UNK

    /** Months 1..12. */
    val MONTHS = listOf("जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")
    val MONTH = MONTHS + UNK

    /** Monday = 1 .. Sunday = 7, plus common alternatives mapped in [weekday]. */
    val WEEKDAYS = listOf("सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार", "रविवार")
    private val WEEKDAY_ALT = mapOf("बृहस्पतिवार" to 4, "वीरवार" to 4, "इतवार" to 7)
    val WEEKDAY = WEEKDAYS + WEEKDAY_ALT.keys + UNK

    /** Place keys in MemoryRecallTest.PLACE_KEYS order. */
    val PLACES = mapOf("घर" to "home", "अस्पताल" to "hospital", "क्लिनिक" to "hospital", "बाज़ार" to "market", "मंदिर" to "temple", "रिश्तेदार" to "relative")
    val PLACE = PLACES.keys.toList() + UNK

    /** Builds the grammar JSON Vosk expects, with raw UTF-8 (never \u escapes). */
    fun json(words: List<String>): String = words.joinToString(",", "[", "]") { "\"" + it.replace("\"", "") + "\"" }

    private fun tokens(text: String?) = text.orEmpty().split(' ').filter { it.isNotBlank() && it != UNK }

    /** Indices into [RECALL_WORDS] that were said; filler words are ignored. */
    fun recall(text: String?): Set<Int> = tokens(text).mapNotNull { w -> RECALL_WORDS.indexOf(w).takeIf { it >= 0 } }.toSet()

    /** true = yes, false = no, null = unclear (nothing, or both said). */
    fun yesNo(text: String?): Boolean? {
        val t = tokens(text)
        val y = t.any { it in YES }
        val n = t.any { it in NO }
        return if (y == n) null else y
    }

    fun month(text: String?): Int? = tokens(text).firstNotNullOfOrNull { w -> MONTHS.indexOf(w).takeIf { it >= 0 }?.plus(1) }

    fun weekday(text: String?): Int? = tokens(text).firstNotNullOfOrNull { w ->
        WEEKDAYS.indexOf(w).takeIf { it >= 0 }?.plus(1) ?: WEEKDAY_ALT[w]
    }

    fun place(text: String?): String? = tokens(text).firstNotNullOfOrNull { PLACES[it] }
}
