package com.team1032.sehat5

import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.core.data.db.DoseLogEntity
import com.team1032.sehat5.core.data.db.MeasurementEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.link.LinkError
import com.team1032.sehat5.link.Snapshot
import com.team1032.sehat5.link.SnapshotCodec
import com.team1032.sehat5.link.isNewer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotCodecTest {
    private fun sample(demo: Boolean = true) = Snapshot(
        exportedAt = 1_766_000_000_000,
        person = PersonEntity(id = 7, name = "अम्मा", age = 72, sex = "F", heightCm = null, weightKg = 54.5, consentAt = 1L, isDemo = demo, usualPlace = "home", createdAt = 1L, medsCountBand = 5),
        sessions = listOf(CheckSessionEntity(id = 3, personId = 7, startedAt = 10, durationS = 300, perfJson = "{}", mode = "FAMILY", completed = true)),
        measurements = listOf(MeasurementEntity(id = 9, personId = 7, sessionId = 3, capacity = "MOBILITY", metric = "sts_time_s", value = 12.4, unit = "s", whoFlag = null, quality = 0.9f, notDone = false, notDoneReason = null, takenAt = 11, rawJson = "x")),
        resets = listOf(BaselineResetEntity(id = 1, personId = 7, metric = "sts_time_s", at = 5)),
        medicines = listOf(MedicineEntity(id = 4, personId = 7, name = "Metformin", slots = 5, createdAt = 2, expiry = 202712)),
        doses = listOf(DoseLogEntity(id = 2, medicineId = 4, day = 20000, slot = 1, takenAt = 3)),
    )

    @Test fun roundTrip() {
        val s = sample(); val d = SnapshotCodec.decode(SnapshotCodec.encode(s))
        assertEquals(s.person.copy(withdrawnAt = null), d.person)
        assertEquals(s.sessions.map { it.copy(perfJson = null) }, d.sessions)
        assertEquals(s.measurements.map { it.copy(rawJson = null) }, d.measurements)
        assertEquals(s.resets, d.resets); assertEquals(s.medicines, d.medicines); assertEquals(s.doses, d.doses)
        assertTrue(d.person.isDemo)
    }

    @Test fun presentNullablesRoundTrip() {
        val b = sample()
        val s = b.copy(
            person = b.person.copy(guardianName = "Ravi"),
            measurements = b.measurements.map { it.copy(notDoneReason = "stop", whoFlag = true) },
        )
        val d = SnapshotCodec.decode(SnapshotCodec.encode(s))
        assertEquals(null, d.person.guardianName) // minimisation: the guardian name is never sent to the family phone
        assertEquals("stop", d.measurements[0].notDoneReason)
        assertEquals(true, d.measurements[0].whoFlag)
        assertEquals(202712, d.medicines[0].expiry)
    }

    @Test fun longString() {
        val name = "अ".repeat(30_000)
        val s = sample().let { it.copy(person = it.person.copy(name = name)) }
        assertEquals(name, SnapshotCodec.decode(SnapshotCodec.encode(s)).person.name)
    }

    @Test fun emptyHistory() {
        val s = sample().copy(sessions = emptyList(), measurements = emptyList(), medicines = emptyList(), doses = emptyList(), resets = emptyList())
        assertEquals(0, SnapshotCodec.decode(SnapshotCodec.encode(s)).sessions.size)
    }

    @Test(expected = LinkError.NotAnUpdate::class) fun versionMismatch() { val b = SnapshotCodec.encode(sample()); b[3] = 99; SnapshotCodec.decode(b) }
    @Test(expected = LinkError.NotAnUpdate::class) fun truncated() { SnapshotCodec.decode(SnapshotCodec.encode(sample()).copyOf(20)) }
    @Test fun sheetRequestRoundTrips() {
        assertEquals("hi", SnapshotCodec.decode(SnapshotCodec.encode(sample().copy(sheetLang = "hi"))).sheetLang)
        assertEquals(null, SnapshotCodec.decode(SnapshotCodec.encode(sample())).sheetLang)
    }

    @Test fun versionOneFilesStillOpen() {
        // A v1 file is the v2 bytes without the trailing "no sheet" flag, with version 1.
        val v2 = SnapshotCodec.encode(sample())
        val v1 = v2.copyOf(v2.size - 1).also { it[3] = 1 }
        val d = SnapshotCodec.decode(v1)
        assertEquals(null, d.sheetLang); assertEquals(sample().doses, d.doses)
    }

    @Test fun unknownSheetLanguageIsIgnored() {
        assertEquals(null, SnapshotCodec.decode(SnapshotCodec.encode(sample().copy(sheetLang = "fr"))).sheetLang)
    }

    @Test fun newer() { assertTrue(isNewer(5, null)); assertTrue(isNewer(6, 5)); assertFalse(isNewer(5, 5)); assertFalse(isNewer(4, 5)) }
}
