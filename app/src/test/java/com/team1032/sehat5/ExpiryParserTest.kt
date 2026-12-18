package com.team1032.sehat5

import com.team1032.sehat5.meds.ExpiryParser
import com.team1032.sehat5.meds.ExpiryParser.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class ExpiryParserTest {
    private fun p(s: String) = ExpiryParser.parse(s)
    private fun ym(y: Int, m: Int) = YearMonth.of(y, m)

    @Test fun slashFull() = assertEquals(ym(2026, 4), p("B.NO. AB1234\nMFG.DT. 05/2024\nEXP.DT. 04/2026"))
    @Test fun dashFull() = assertEquals(ym(2026, 8), p("EXPIRY 08-2026"))
    @Test fun twoDigitYear() = assertEquals(ym(2026, 4), p("E.D. 04/26"))
    @Test fun monthNameDot() = assertEquals(ym(2026, 8), p("Exp: AUG.26"))
    @Test fun monthNameFullYear() = assertEquals(ym(2027, 1), p("BEST BEFORE JAN 2027"))
    @Test fun monthNameApostrophe() = assertEquals(ym(2026, 3), p("EXP MAR'26"))
    @Test fun fullMonthWord() = assertEquals(ym(2026, 9), p("Expiry date: September 2026"))
    @Test fun useBeforeSpace() = assertEquals(ym(2026, 8), p("USE BEFORE 08 2026"))
    @Test fun isoYearMonth() = assertEquals(ym(2026, 8), p("EXP 2026-08"))
    @Test fun dayMonthYear() = assertEquals(ym(2026, 4), p("EXP 30/04/2026"))
    @Test fun lowercase() = assertEquals(ym(2026, 11), p("mfg: 12/2023 exp: 11/2026"))
    @Test fun mfgFirstOnSameLine() = assertEquals(ym(2027, 2), p("MFD. 03/2025 EXP. 02/2027"))
    @Test fun mfgAfterExp() = assertEquals(ym(2026, 6), p("EXP 06/2026 MFG 07/2024"))
    @Test fun ocrLetterO() = assertEquals(ym(2026, 10), p("EXP 1O/2026"))
    @Test fun ocrLetterI() = assertEquals(ym(2026, 1), p("EXP 0I/2026"))
    @Test fun labelLostTakesLatest() = assertEquals(ym(2026, 4), p("05/2024\n04/2026"))
    @Test fun onlyMfgIsNotExpiry() = assertNull(p("MFG.DT. 05/2024"))
    @Test fun nothing() = assertNull(p("PARACETAMOL TABLETS IP 500 mg"))
    @Test fun ignoresDoseNumbers() = assertNull(p("Each tablet contains 500 mg 10 x 10 tablets"))
    @Test fun badMonth() = assertNull(p("EXP 13/2026"))

    private val dec26 = ym(2026, 12)
    @Test fun expiredLastMonth() = assertEquals(Status.EXPIRED, ExpiryParser.status(ym(2026, 11), dec26))
    @Test fun thisMonthIsSoon() = assertEquals(Status.SOON, ExpiryParser.status(ym(2026, 12), dec26))
    @Test fun nextMonthIsSoon() = assertEquals(Status.SOON, ExpiryParser.status(ym(2027, 1), dec26))
    @Test fun twoMonthsOk() = assertEquals(Status.OK, ExpiryParser.status(ym(2027, 2), dec26))
}
