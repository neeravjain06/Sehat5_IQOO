package com.team1032.sehat5.meds

import java.time.YearMonth

/**
 * Reads the printed expiry date from the text on the back of a medicine strip (OCR output).
 * Only the date: Sehat5 never says whether a medicine is right or safe for someone (COMPLIANCE §2).
 *
 * Handles what Indian strips print: "EXP.DT. 04/2026", "Exp: AUG.26", "EXPIRY 08-2026", "USE BEFORE 08 2026",
 * "BEST BEFORE AUG 2026", "E.D. 04/26", "EXP 2026-08", "EXP 30/04/2026". Dates after MFG / MFD / M.D. are the
 * manufacturing date and are skipped. If no label survived OCR but several dates did, the latest one is the
 * expiry (a strip's expiry is always after its manufacture).
 */
object ExpiryParser {
    enum class Status { OK, SOON, EXPIRED }

    private val MONTHS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
    // \b around E.D. matters: "FILM COATED 10 20" is not an expiry label.
    private val EXP_LABEL = Regex("""\b(?:EXP(?:IRY)?(?:\s*\.?\s*DT|\s*DATE)?|E\s?\.?\s?D\b\.?|USE\s+BEFORE|USE\s+BY|BEST\s+BEFORE)\s*[:.\-]?\s*""")
    private val MFG_LABEL = Regex("""\b(?:MFG|MFD|MANUFACTURED|M\s*\.\s*D\b|DOM\b)(?:\s*\.?\s*(?:DT|DATE))?""")
    /** "MRP Rs. 12.50" would otherwise read as December 2050. */
    private val PRICE = Regex("""(?:M\s*\.?\s*R\s*\.?\s*P\b|\bRS\b|₹|\bINR\b|\bPRICE\b)[^\d\n]{0,12}\d+(?:[.,]\d{1,2})?(?![/\-]?\d)""")

    private const val MON = "(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*"
    private const val DMY = """(?:(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}|\d{2}))(?!\d)"""     // dd/mm/yyyy
    private const val ISO = """(?:(\d{4})[/.\-](\d{1,2}))(?!\d)"""                          // yyyy-mm
    private const val NAMED = """(?:$MON\s*[.\-'/\s]?\s*(\d{4}|\d{2}))(?!\d)"""            // aug 2026, aug.26, aug'26
    /** Anywhere in the text: only shapes that are clearly dates ("12.50" and "10 20" are not). */
    private val DATE = Regex("""(?<![\d./\-])(?:$DMY|$ISO|(?:(\d{1,2})(?:\s*[/.\-\s]\s*(?=\d{4})|\s*[/\-]\s*)(\d{4}|\d{2}))(?!\d)|$NAMED)""")
    /** Straight after an expiry label, looser shapes are fine: "EXP 08.26", "EXP 08 26", "EXP 30 APR 2026". */
    private val LABELLED = Regex("""[^\dA-Z]{0,3}(?:$DMY|$ISO|(?:(\d{1,2})\s*[/.\-\s]\s*(\d{4}|\d{2}))(?!\d)|(?:\d{1,2}[\s.\-/]*)?$NAMED)""")

    /** Shelf life is at most about 5 years, so a date far ahead is a misread, never "still good". */
    private const val MAX_YEARS_AHEAD = 8L
    private const val MAX_YEARS_BACK = 20L

    /** OCR often reads 0 as O and 1 as I or l inside numbers. */
    fun clean(text: String): String = text.uppercase()
        .replace(Regex("""(?<=\d)[O](?=\d|\b)|(?<=[/.\-\s])O(?=\d)""")) { "0" }
        .replace(Regex("""(?<=\d)[IL](?=\d|[/.\-])|(?<=[/.\-\s])[IL](?=\d)""")) { "1" }

    private fun year(s: String) = s.toInt().let { if (s.length == 2) 2000 + it else it }

    private fun toYm(m: MatchResult, today: YearMonth): YearMonth? {
        val g = m.groupValues
        return runCatching {
            when {
                g[1].isNotEmpty() -> YearMonth.of(year(g[3]), g[2].toInt())
                g[4].isNotEmpty() -> YearMonth.of(g[4].toInt(), g[5].toInt())
                g[6].isNotEmpty() -> YearMonth.of(year(g[7]), g[6].toInt())
                g[8].isNotEmpty() -> YearMonth.of(year(g[9]), MONTHS.indexOf(g[8].take(3)) + 1)
                else -> null
            }
        }.getOrNull()?.takeIf { it <= today.plusYears(MAX_YEARS_AHEAD) && it >= today.minusYears(MAX_YEARS_BACK) }
    }

    /**
     * The expiry month printed in [ocrText], or null if none could be read. When in doubt this returns null
     * ("hold it again"), because reading a later date than the printed one would call an old strip fine.
     */
    fun parse(ocrText: String, today: YearMonth = YearMonth.now()): YearMonth? {
        val t = PRICE.replace(clean(ocrText), " ")
        // 1) A date right after an expiry label.
        for (label in EXP_LABEL.findAll(t)) {
            val end = label.range.last + 1
            val first = LABELLED.matchAt(t, end) ?: continue
            val date = toYm(first, today) ?: continue
            // Column headings, "MFG. EXP." over "05/2024 04/2026": the first date belongs to MFG.
            val before = t.substring(maxOf(0, label.range.first - 14), label.range.first)
            val heading = MFG_LABEL.find(before)?.let { before.substring(it.range.last + 1).none(Char::isLetterOrDigit) } == true
            if (!heading) return date
            val second = DATE.find(t, first.range.last + 1)?.takeIf { it.range.first - first.range.last <= 12 }?.let { toYm(it, today) }
            return second?.let { maxOf(date, it) }
        }
        // 2) No usable label: every date not preceded by a manufacturing label; the latest is the expiry.
        val found = DATE.findAll(t).mapNotNull { m -> toYm(m, today)?.let { m.range.first to it } }.toList()
        val notMfg = found.filter { (at, _) -> !MFG_LABEL.containsMatchIn(t.substring(maxOf(0, at - 14), at)) }
        return when {
            found.size >= 2 && notMfg.isNotEmpty() -> found.maxOf { it.second }
            found.size == 1 && notMfg.size == 1 && EXP_LABEL.containsMatchIn(t) -> found.single().second
            else -> null
        }
    }

    /** Strips are good through the end of the printed month; "soon" = this month or next. */
    fun status(expiry: YearMonth, today: YearMonth): Status = when {
        expiry.isBefore(today) -> Status.EXPIRED
        !expiry.isAfter(today.plusMonths(1)) -> Status.SOON
        else -> Status.OK
    }
}
