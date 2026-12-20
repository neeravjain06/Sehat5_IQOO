package com.team1032.sehat5.ui.guide

import com.team1032.sehat5.core.voice.Grammars

/**
 * The Hindi words the helper listens for. Every word was checked against the vosk-model-small-hi-0.22
 * vocabulary (20 Dec 2026, all present) and tried with scripts/voice/guide_probe.py. As in [Grammars],
 * each word has ONE spelling, and filler words are listed so other speech isn't forced onto a command.
 */
object GuideWords {
    private val WORDS: Map<GuideIntent, List<String>> = mapOf(
        GuideIntent.CHECK to listOf("जांच"),
        GuideIntent.MEDICINES to listOf("दवा", "दवाई", "दवाइयां", "गोली"),
        GuideIntent.RESULTS to listOf("नतीजे", "रिपोर्ट"),
        GuideIntent.CALL_FAMILY to listOf("फोन", "परिवार", "बेटे", "बेटी"),
        GuideIntent.STRIP_DATE to listOf("तारीख", "एक्सपायरी"),
        GuideIntent.REMINDER_TIMES to listOf("समय", "याद"),
        GuideIntent.DOCTOR_SHEET to listOf("डॉक्टर"),
        GuideIntent.SETTINGS to listOf("सेटिंग"),
        GuideIntent.PEOPLE to listOf("दूसरे"),
        GuideIntent.REFERRALS to listOf("सूची"),
    )

    /** "दवा की तारीख" is about the date and "जांच के नतीजे" about the results: the general word gives way. */
    private val GIVES_WAY: Map<GuideIntent, Set<GuideIntent>> = mapOf(
        GuideIntent.MEDICINES to setOf(GuideIntent.STRIP_DATE, GuideIntent.REMINDER_TIMES),
        GuideIntent.CHECK to setOf(GuideIntent.RESULTS, GuideIntent.PEOPLE),
        GuideIntent.RESULTS to setOf(GuideIntent.DOCTOR_SHEET),
    )

    private const val NOT = "नहीं"
    private val FILLER = listOf("मुझे", "मेरी", "मेरे", "मदद", "क्या", "कैसे", "कहां", "देखना", "करना", "करो", "है", "की", "के", "को", "का", "और", "पता", NOT)

    val GRAMMAR: List<String> = WORDS.values.flatten() + FILLER + Grammars.UNK

    /**
     * The one choice the person asked for, or null when it is unclear, refused ("फोन नहीं") or not [offered]
     * here. Null asks again; it never guesses, because a guess would open the wrong screen.
     */
    fun match(text: String?, offered: Collection<GuideIntent>): GuideIntent? {
        val said = text?.split(' ')?.toSet() ?: return null
        if (NOT in said) return null
        val hits = WORDS.filter { (intent, words) -> intent in offered && words.any { it in said } }.keys
        return hits.filter { hit -> GIVES_WAY[hit].orEmpty().none { it in hits } }.singleOrNull()
    }
}
