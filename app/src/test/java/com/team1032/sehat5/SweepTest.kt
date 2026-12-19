package com.team1032.sehat5

import com.team1032.sehat5.core.data.ExportJson
import com.team1032.sehat5.core.data.PersonExport
import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.DoseLogEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.link.LinkCode
import com.team1032.sehat5.link.LinkError
import com.team1032.sehat5.link.LinkFile
import com.team1032.sehat5.link.Snapshot
import com.team1032.sehat5.link.SnapshotCodec
import com.team1032.sehat5.meds.CheckDue
import com.team1032.sehat5.meds.ReminderPlan
import com.team1032.sehat5.scoring.RulesScoringEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.random.Random

/** Many random inputs against rules that must always hold. Seeds are fixed, so a failure repeats. */
class SweepTest {
    private val day = 86_400_000L
    private val engine = RulesScoringEngine()

    // --- scoring -------------------------------------------------------------------------------

    private val metrics = listOf(
        Capacity.MOBILITY to Metrics.STS_TIME_S, Capacity.MOBILITY to Metrics.STS_POWER_WKG, Capacity.HEARING to Metrics.DIN_SRT_DB,
        Capacity.COGNITION to Metrics.RECALL_WORDS, Capacity.MOOD to Metrics.MOOD_YES, Capacity.VITALITY to Metrics.VITALITY_YES,
        Capacity.VITALITY to Metrics.GRIP_INDEX,
    )

    private fun history(r: Random, quality: () -> Float = { if (r.nextInt(5) == 0) 0.3f else 1f }): List<Measurement> {
        var t = 1_000 * day
        return (1..r.nextInt(1, 16)).flatMap { s ->
            t += r.nextLong(1, 12 * day)
            metrics.filter { r.nextInt(4) != 0 }.mapIndexed { i, (cap, m) ->
                val nd = r.nextInt(6) == 0
                Measurement(1, s.toLong(), cap, m, if (nd) 0.0 else r.nextDouble(-20.0, 40.0), "", if (r.nextBoolean()) r.nextBoolean() else null,
                    if (nd) 0f else quality(), notDone = nd, notDoneReason = if (nd) "stop" else null, takenAt = t + i)
            }
        }
    }

    @Test fun scoringRulesHoldOnRandomHistories() {
        repeat(10_000) { seed ->
            val r = Random(seed)
            val h = history(r)
            val now = (h.maxOfOrNull { it.takenAt } ?: 0) + day
            val a = engine.assess(h, now)
            val fam = engine.decide(h, Mode.FAMILY, now)
            val asha = engine.decide(h, Mode.ASHA, now)
            assertEquals("order of rows must not matter", a, engine.assess(h.shuffled(r), now))
            assertEquals(a.map { it.capacity }.distinct().size, a.size)
            assertEquals(a.any { it.status == Status.NEEDS_ATTENTION }, fam.familyAlert)
            assertFalse("family mode never refers", fam.ashaReferral)
            assertEquals(a.filter { it.status == Status.NEEDS_ATTENTION }.map { it.capacity }, fam.capacities)
            if (asha.ashaReferral) assertTrue(h.any { it.whoFlag == true && !it.notDone && it.quality >= 0.5f })
            // A family alert needs valid rows from at least two checks, days apart.
            for (cap in fam.capacities) {
                val ok = h.filter { it.capacity == cap && !it.notDone && it.quality >= 0.5f }
                assertTrue(ok.map { it.sessionId }.distinct().size >= 2)
                assertTrue(ok.maxOf { it.takenAt } - ok.minOf { it.takenAt } >= 2 * day)
            }
            // Rows that are from the future, or too poor to count, change nothing.
            val noise = h.take(3).map { it.copy(sessionId = 900, quality = 0.4f, notDone = false, whoFlag = true, takenAt = now - 1) } +
                h.take(2).map { it.copy(sessionId = 901, takenAt = now + day) }
            assertEquals(a, engine.assess(h + noise, now))
        }
    }

    @Test fun gripBelowTheGateNeverReachesAResultOrAnAlert() {
        repeat(2_000) { seed ->
            val h = history(Random(seed)) { 1f }.filter { it.metric != Metrics.GRIP_INDEX }
            if (h.isEmpty()) return@repeat
            val now = h.maxOf { it.takenAt } + day
            val grip = h.distinctBy { it.sessionId }.map { it.copy(capacity = Capacity.VITALITY, metric = Metrics.GRIP_INDEX, value = 0.01 * it.sessionId, whoFlag = null, quality = 0.4f, notDone = false) }
            assertEquals(engine.assess(h, now), engine.assess(h + grip, now))
            for (m in Mode.entries) assertEquals(engine.decide(h, m, now), engine.decide(h + grip, m, now))
        }
    }

    @Test fun oddNumbersDontCrashScoring() {
        for (v in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.0, -0.0, Double.MAX_VALUE)) {
            val h = (1..6).map { Measurement(1, it.toLong(), Capacity.MOBILITY, Metrics.STS_TIME_S, if (it % 2 == 0) v else 10.0, "s", null, 1f, takenAt = it * 4 * day) }
            for (m in Mode.entries) engine.decide(h, m, 100 * day)
        }
    }

    // --- reminders -----------------------------------------------------------------------------

    /** Every chosen slot rings once a day for 40 days, whatever the times, even equal ones, and even when the phone rings late. */
    @Test fun everySlotRingsOncePerDay() {
        val zones = listOf("Asia/Kolkata", "America/New_York", "Australia/Lord_Howe").map { ZoneId.of(it) }
        repeat(600) { seed ->
            val r = Random(seed)
            val zone = zones[seed % zones.size]
            val used = r.nextInt(1, 16)
            val minutes = Slots.ALL.associateWith { r.nextInt(4, 48) * 30 - if (r.nextInt(3) == 0) 25 else 0 }
            val start = LocalDate.of(2026, 3, 1)
            var now = ReminderPlan.at(start, 0, zone)
            val rung = mutableListOf<Pair<Int, Int>>()
            val end = ReminderPlan.at(start.plusDays(40), 0, zone)
            while (true) {
                val n = ReminderPlan.next(now, used, minutes, zone) ?: break
                if (n.at >= end) break
                assertTrue(n.at > now)
                now = n.at + r.nextLong(0, 12 * 60_000)  // inexact alarm: up to 12 minutes late
                rung += ReminderPlan.ringNow(n.slot, n.day, now, used, minutes, zone).map { it to n.day }
            }
            assertEquals("seed $seed", rung.distinct().size, rung.size)
            val want = (0 until 40).flatMap { d -> Slots.ALL.filter { used and it != 0 }.map { it to ReminderPlan.dayKey(start.plusDays(d.toLong())) } }
            assertEquals("seed $seed $minutes", want.toSet(), rung.toSet())
        }
    }

    @Test fun slotTimesSurviveSavingAndBadText() {
        repeat(500) { seed ->
            val m = Slots.ALL.associateWith { Random(seed * 7 + it).nextInt(0, 1440) }
            assertEquals(m, ReminderPlan.decode(ReminderPlan.encode(m)))
        }
        for (bad in listOf(null, "", "x", "08:00", "08:00,13:00,19:00", "a:b,c:d,e:f,g:h", "99:99,13:00,19:00,21:00", "-1:00,13:00,19:00,21:00", ",,,")) {
            val m = ReminderPlan.decode(bad)
            assertEquals(Slots.ALL.toSet(), m.keys)
            assertTrue("$bad -> $m", m.values.all { it in 0 until 1440 })
        }
    }

    @Test fun weeklyReminderIsAlwaysAheadAndNeverEarly() {
        val zone = ZoneId.of("Asia/Kolkata")
        repeat(5_000) { seed ->
            val r = Random(seed)
            val last = if (r.nextInt(5) == 0) null else 1_780_000_000_000 + r.nextLong(0, 60 * day)
            val now = (last ?: 1_780_000_000_000) + r.nextLong(0, 30 * day)
            val at = CheckDue.nextRing(last, now, zone = zone)
            assertTrue(at > now)
            if (last != null) assertTrue(CheckDue.daysLeft(last, at, zone)!! <= 0)
            if (last != null && CheckDue.daysLeft(last, now, zone)!! <= 0) assertTrue(at - now <= day)  // overdue: within a day
        }
    }

    // --- family link ---------------------------------------------------------------------------

    private val person = PersonEntity(id = 4, name = "अम्मा \"K\"\n", age = 72, sex = "F", heightCm = null, weightKg = 58.5, consentAt = 1, createdAt = 2)

    @Test fun linkCodesRoundTripHoweverTheyAreTyped() {
        repeat(2_000) { seed ->
            val key = Random(seed).nextBytes(16)
            val code = LinkCode.format(key)
            for (typed in listOf(code, code.lowercase(), code.replace("-", " "), " $code ", code.replace("-", ""), code.replace('0', 'O').replace('1', 'l')))
                assertArrayEquals(key, LinkCode.parse(typed))
            assertEquals(null, LinkCode.parse(code.dropLast(1)))
        }
    }

    @Test fun damagedFilesGiveAnErrorNeverACrashOrWrongData() {
        val key = Random(1).nextBytes(16)
        val plain = SnapshotCodec.encode(Snapshot(5, person, emptyList(), emptyList(), emptyList(), listOf(MedicineEntity(1, 4, "दवा", 3, createdAt = 9)), emptyList()))
        val good = LinkFile.seal(key, plain)
        assertEquals(person.name, SnapshotCodec.decode(LinkFile.open(key, good)).person.name)
        repeat(5_000) { seed ->
            val r = Random(seed)
            val bad = when (r.nextInt(3)) {
                0 -> good.copyOf(r.nextInt(0, good.size))
                1 -> good.copyOf().also { val i = r.nextInt(it.size); it[i] = (it[i].toInt() xor (1 shl r.nextInt(8))).toByte() }
                else -> r.nextBytes(r.nextInt(0, 400))
            }
            try { LinkFile.open(key, bad); fail("damaged file was accepted, seed $seed") } catch (_: LinkError) { }
            // Past the encryption (an older or newer app version): still only a LinkError.
            val inner = if (r.nextBoolean()) plain.copyOf().also { it[r.nextInt(it.size)] = r.nextInt().toByte() } else plain.copyOf(r.nextInt(plain.size))
            try { SnapshotCodec.decode(inner) } catch (_: LinkError) { }
        }
    }

    // --- export --------------------------------------------------------------------------------

    @Test fun exportIsValidJsonForAnyName() {
        val nasty = listOf("\"", "\\", "\n\r\t", "\u0000\u0001\u001f", "</script>", "अम्मा 👵🏽", "a\\\"b", "{\"x\":[}", "\u2028", "")
        val people = nasty.mapIndexed { i, n ->
            val p = person.copy(id = i.toLong(), name = n, guardianName = n, usualPlace = n)
            PersonExport(p, listOf(ContactEntity(personId = p.id, name = n, phone = n, role = "family")), emptyList(), emptyList(), emptyList(),
                medicines = listOf(MedicineEntity(7, p.id, n, 1, createdAt = 1)),
                doses = listOf(DoseLogEntity(1, 7, 20261219, 1, 5)), resets = listOf(BaselineResetEntity(1, p.id, n, 3)))
        }
        val json = ExportJson.build(1, people)
        MiniJson(json).check()
        assertEquals(nasty.size, Regex("\"medicinesTaken\"").findAll(json).count())
        assertEquals(nasty.size, Regex("\"usualLevelResets\"").findAll(json).count())
    }

    /** A strict little JSON reader: throws on anything a real parser would refuse. */
    private class MiniJson(val s: String) {
        var i = 0
        fun check() { value(); ws(); if (i != s.length) error("trailing text at $i") }
        private fun ws() { while (i < s.length && s[i] in " \n\r\t") i++ }
        private fun need(c: Char) { ws(); if (s[i] != c) error("expected $c at $i: ${s.substring(maxOf(0, i - 20), minOf(s.length, i + 20))}"); i++ }
        private fun peek(): Char { ws(); return s[i] }
        private fun value() { when (peek()) {
            '{' -> { need('{'); if (peek() != '}') { do { string(); need(':'); value() } while (more('}')) }; need('}') }
            '[' -> { need('['); if (peek() != ']') { do value() while (more(']')) }; need(']') }
            '"' -> string()
            else -> { val m = Regex("true|false|null|-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?").matchAt(s, i) ?: error("bad value at $i"); i = m.range.last + 1 }
        } }
        private fun more(end: Char): Boolean { if (peek() == ',') { i++; if (peek() == end) error("trailing comma at $i"); return true }; return false }
        private fun string() { need('"'); while (s[i] != '"') { if (s[i] < ' ') error("raw control char at $i"); if (s[i] == '\\') { i++; if (s[i] == 'u') i += 4 else if (s[i] !in "\"\\/bfnrt") error("bad escape at $i") }; i++ }; i++ }
    }

    // --- strings -------------------------------------------------------------------------------

    private fun strings(dir: String): Map<String, List<String>> = File("src/main/res/$dir").listFiles()!!.filter { it.name.startsWith("strings") }.flatMap { f ->
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement
        (0 until root.childNodes.length).map { root.childNodes.item(it) }.filterIsInstance<org.w3c.dom.Element>()
            .filter { it.getAttribute("translatable") != "false" }
            .map { e ->
                val items = e.getElementsByTagName("item")
                "${e.tagName}/${e.getAttribute("name")}" to if (items.length == 0) listOf(e.textContent) else (0 until items.length).map { items.item(it).textContent }
            }
    }.toMap()

    @Test fun hindiAndEnglishHaveTheSameStringsAndPlaceholders() {
        val en = strings("values"); val hi = strings("values-hi")
        assertEquals("missing in Hindi", emptySet<String>(), en.keys - hi.keys)
        assertEquals("missing in English", emptySet<String>(), hi.keys - en.keys)
        val ph = Regex("%(\\d+\\$)?[-+0-9.]*[sdf]")
        for ((k, e) in en) {
            val h = hi.getValue(k)
            if (k.startsWith("string-array")) assertEquals(k, e.size, h.size)
            val want = e.flatMap { v -> ph.findAll(v).map { it.value } }.toSet()
            val got = h.flatMap { v -> ph.findAll(v).map { it.value } }.toSet()
            assertEquals(k, want, got)
            if (!k.startsWith("plurals")) assertEquals(k, e.map { v -> ph.findAll(v).count() }, h.map { v -> ph.findAll(v).count() })
            assertTrue("$k is empty", (e + h).none { it.isBlank() })
        }
    }
}
