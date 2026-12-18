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
    private const val EXP_LABEL = """(?:EXP(?:IRY)?(?:\s*\.?\s*DT|\s*DATE)?|E\s*\.?\s*D\s*\.?|USE\s+BEFORE|USE\s+BY|BEST\s+BEFORE)"""
    private const val MFG_LABEL = """(?:MFG|MFD|MANUFACTURED|M\s*\.\s*D|MFG\s*\.?\s*DT|DOM)"""

    // A date token: month name + year, or numbers.
    private const val MON = "(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*"
    private val DATE = Regex(
        """(?:(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}))""" +          // dd/mm/yyyy
            """|(?:(\d{4})[/.\-](\d{1,2}))""" +                      // yyyy-mm
            """|(?:(\d{1,2})\s*[/.\-\s]\s*(\d{4}|\d{2}))(?!\d)""" + // mm/yyyy, mm/yy, mm yyyy
            """|(?:$MON\s*[.\-'/\s]?\s*(\d{4}|\d{2}))(?!\d)""",     // aug 2026, aug.26, aug'26
    )

    /** OCR often reads 0 as O and 1 as I or l inside numbers. */
    fun clean(text: String): String = text.uppercase()
        .replace(Regex("""(?<=\d)[O](?=\d|\b)|(?<=[/.\-\s])O(?=\d)""")) { "0" }
        .replace(Regex("""(?<=\d)[IL](?=\d|[/.\-])|(?<=[/.\-\s])[IL](?=\d)""")) { "1" }

    private fun year(s: String) = s.toInt().let { if (s.length == 2) 2000 + it else it }

    private fun toYm(m: MatchResult): YearMonth? {
        val g = m.groupValues
        return runCatching {
            when {
                g[1].isNotEmpty() -> YearMonth.of(g[3].toInt(), g[2].toInt())
                g[4].isNotEmpty() -> YearMonth.of(g[4].toInt(), g[5].toInt())
                g[6].isNotEmpty() -> YearMonth.of(year(g[7]), g[6].toInt())
                g[8].isNotEmpty() -> YearMonth.of(year(g[9]), MONTHS.indexOf(g[8].take(3)) + 1)
                else -> null
            }
        }.getOrNull()?.takeIf { it.year in 2000..2099 }
    }

    /** The expiry month printed in [ocrText], or null if none could be read. */
    fun parse(ocrText: String): YearMonth? {
        val t = clean(ocrText)
        // 1) A date right after an expiry label.
        Regex(EXP_LABEL + """\s*[:.\-]?\s*""").findAll(t).forEach { label ->
            DATE.find(t, label.range.last + 1)?.takeIf { it.range.first - label.range.last <= 4 }?.let { toYm(it) }?.let { return it }
        }
        // 2) No usable label: every date not preceded by a manufacturing label; the latest is the expiry.
        val dates = DATE.findAll(t).filter { d ->
            val before = t.substring(maxOf(0, d.range.first - 14), d.range.first)
            !Regex(MFG_LABEL).containsMatchIn(before)
        }.mapNotNull { toYm(it) }.toList()
        val all = DATE.findAll(t).mapNotNull { toYm(it) }.toList()
        return when {
            dates.isNotEmpty() && all.size >= 2 -> all.max()
            dates.size == 1 && all.size == 1 && Regex(EXP_LABEL).containsMatchIn(t) -> dates.single()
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
