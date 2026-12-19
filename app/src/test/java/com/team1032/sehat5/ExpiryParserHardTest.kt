package com.team1032.sehat5

import com.team1032.sehat5.meds.ExpiryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth
import kotlin.random.Random

/**
 * Real strips are messy. The dangerous mistake is reading a LATER date than the printed expiry (an expired
 * strip called fine), so these cases put prices, batch numbers and column headings around the date.
 */
class ExpiryParserHardTest {
    private val today = YearMonth.of(2026, 12)
    private fun p(s: String) = ExpiryParser.parse(s, today)
    private fun ym(y: Int, m: Int) = YearMonth.of(y, m)

    @Test fun priceIsNotADate() = assertNull(p("MFG.DT. 04/2022\nM.R.P. Rs. 12.50"))
    @Test fun priceDoesNotBeatTheExpiry() = assertEquals(ym(2024, 3), p("04/2022\n03/2024\nMRP 12.50 INCL. OF ALL TAXES"))
    @Test fun rupeeSignPrice() = assertEquals(ym(2024, 3), p("04/2022 03/2024 ₹ 11.40"))
    @Test fun columnHeadings() = assertEquals(ym(2026, 4), p("B.NO. MFG.DT. EXP.DT.\nAB12 05/2024 04/2026"))
    @Test fun columnHeadingsLineByLine() = assertEquals(ym(2026, 4), p("MFG.DT.\nEXP.DT.\n05/2024\n04/2026"))
    @Test fun columnHeadingsAdjacent() = assertEquals(ym(2026, 4), p("MFG. EXP.\n05/2024 04/2026"))
    @Test fun coatedIsNotAnExpiryLabel() = assertNull(p("FILM COATED 10 20 TABLETS"))
    @Test fun storeBelowTemperature() = assertNull(p("STORE BELOW 25 C. COATED TABLETS 10 X 10"))
    @Test fun farFutureIsAMisread() = assertNull(p("EXP 04/2062"))
    @Test fun oldExpiryStillRead() = assertEquals(ym(2021, 4), p("EXP 04/2021"))
    @Test fun empty() = assertNull(p(""))

    /** 4,000 made-up strips: whatever surrounds the dates, never read later than the printed expiry. */
    @Test fun neverLaterThanPrinted() {
        val r = Random(5)
        val names = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        fun fmt(d: YearMonth, style: Int) = when (style) {
            0 -> "%02d/%d".format(d.monthValue, d.year)
            1 -> "%02d/%02d".format(d.monthValue, d.year % 100)
            2 -> "%s.%d".format(names[d.monthValue - 1], d.year)
            3 -> "%s %02d".format(names[d.monthValue - 1], d.year % 100)
            else -> "%02d-%d".format(d.monthValue, d.year)
        }
        val noise = listOf("PARACETAMOL TABLETS IP 500 MG", "B.NO. AB1234", "M.L. NO. 12/UA/2009", "STORE BELOW 25 C",
            "MRP RS. 12.50 FOR 10 TABS", "M.R.P. 45.00", "FILM COATED", "SCHEDULE H1", "₹ 11.40", "10 X 10")
        var read = 0
        repeat(4000) { n ->
            val exp = today.plusMonths(r.nextLong(-30, 36))
            val mfg = exp.minusMonths(r.nextLong(18, 40))
            val style = r.nextInt(5)
            val lines = mutableListOf("MFG.DT. ${fmt(mfg, style)}", "EXP.DT. ${fmt(exp, style)}")
            repeat(r.nextInt(5)) { lines.add(r.nextInt(lines.size + 1), noise[r.nextInt(noise.size)]) }
            val text = lines.joinToString("\n")
            val got = p(text)
            if (got != null) { read++; assertEquals("case $n:\n$text", exp, got) }
        }
        assertNotEquals("parser reads nothing", 0, read)
        assertEquals("labelled dates should nearly always be read", true, read > 3900)
    }
}
