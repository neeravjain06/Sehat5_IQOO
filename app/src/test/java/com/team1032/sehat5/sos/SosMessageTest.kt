package com.team1032.sehat5.sos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class SosMessageTest {
    private val ist = ZoneId.of("Asia/Kolkata")
    private val at = ZonedDateTime.of(2026, 12, 20, 14, 32, 0, 0, ist).toInstant().toEpochMilli()

    private fun template(dir: String): String {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$dir/strings_sos.xml")).documentElement
        val all = root.getElementsByTagName("string")
        return (0 until all.length).map { all.item(it) as org.w3c.dom.Element }.first { it.getAttribute("name") == "sos_message" }.textContent.replace("\\'", "'")
    }

    @Test fun english() {
        val m = SosMessage.build(template("values"), "Amma Devi", at, Locale.forLanguageTag("en-IN"), ist)
        assertTrue(m, m.startsWith("SOS from Sehat5: Amma needs help now (20 Dec, 2:32"))
        assertTrue(m, m.endsWith("call 112."))
        assertFalse("first name only", "Devi" in m)
    }

    @Test fun hindi() {
        val m = SosMessage.build(template("values-hi"), "कमला देवी", at, Locale.forLanguageTag("hi"), ist)
        assertTrue(m, "कमला को अभी मदद चाहिए" in m && "112" in m)
        assertFalse(m, "देवी" in m || "%" in m)
    }

    @Test fun aNameWithAPercentSignIsSafe() {
        val m = SosMessage.build("%1\$s at %2\$s", "100% x", at, Locale.ENGLISH, ist)
        assertTrue(m, m.startsWith("100% at 20 Dec, 2:32"))
    }
}
