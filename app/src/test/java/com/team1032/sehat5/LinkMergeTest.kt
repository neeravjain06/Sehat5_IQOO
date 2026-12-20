package com.team1032.sehat5

import com.team1032.sehat5.core.data.LinkMerge
import com.team1032.sehat5.core.data.db.BaselineResetEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ASHA-phone import rule: her visit checks stay, the elder's self-checks are replaced by each new file. */
class LinkMergeTest {
    private fun session(id: Long, mode: String, person: Long = 1) = CheckSessionEntity(id = id, personId = person, startedAt = id, mode = mode, completed = true)
    private fun person(id: Long, name: String, at: Long, withdrawn: Long? = null, guardian: String? = null) =
        PersonEntity(id = id, name = name, age = 70, sex = "F", heightCm = null, weightKg = null, consentAt = at, createdAt = at, withdrawnAt = withdrawn, guardianName = guardian)

    @Test fun ashaVisitsStayAndSelfChecksAreReplaced() {
        val local = listOf(session(1, "ASHA"), session(2, "FAMILY"), session(3, "asha"), session(4, "FAMILY"))
        assertEquals(listOf(2L, 4L), LinkMerge.replacedSessions(local))
    }

    @Test fun aFileNeverBringsAshaVisits() {
        // Done in ASHA mode on the elder's phone is still not this ASHA's visit; kept as ASHA it would pile up on every file.
        val got = LinkMerge.incomingSessions(listOf(session(7, "ASHA"), session(8, "FAMILY")))
        assertTrue(got.none { LinkMerge.isAshaVisit(it.mode) })
        assertEquals(listOf(7L, 8L), got.map { it.id })
        assertTrue(LinkMerge.replacedSessions(got).size == 2)  // so the next file replaces them all
    }

    @Test fun resetsAreAUnionWithoutDoubles() {
        val local = listOf(BaselineResetEntity(id = 1, personId = 1, metric = "chair_rise_s", at = 10))
        val file = listOf(
            BaselineResetEntity(id = 5, personId = 9, metric = "chair_rise_s", at = 10),
            BaselineResetEntity(id = 6, personId = 9, metric = "gait_speed", at = 20),
            BaselineResetEntity(id = 7, personId = 9, metric = "gait_speed", at = 20),
        )
        assertEquals(listOf(6L), LinkMerge.newResets(local, file).map { it.id })
    }

    @Test fun medicinesOnlyReplacedWhenTheFileHasSome() {
        assertFalse(LinkMerge.replacesMedicines(emptyList()))
        assertTrue(LinkMerge.replacesMedicines(listOf(MedicineEntity(personId = 9, name = "B12", slots = 1, createdAt = 0))))
    }

    @Test fun personTakesTheProfileButKeepsThisPhonesRow() {
        val local = person(3, "", at = 100, withdrawn = 500, guardian = "Sunita")
        val got = LinkMerge.person(local, person(42, "Kamla", at = 1))
        assertEquals(3L, got.id)
        assertEquals("Kamla", got.name)
        assertEquals(100L, got.createdAt)
        assertEquals(500L, got.withdrawnAt)  // a withdrawal made here stands
        assertEquals("Sunita", got.guardianName)
    }

    @Test fun impactCountsOnlyTheAshasOwnWork() {
        val linked = setOf(1L)
        assertTrue(LinkMerge.countsAsAshaWork(session(1, "ASHA", person = 1), linked))   // her visit to a linked elder
        assertFalse(LinkMerge.countsAsAshaWork(session(2, "FAMILY", person = 1), linked)) // the elder's self-check
        assertTrue(LinkMerge.countsAsAshaWork(session(3, "FAMILY", person = 2), linked))  // someone only on her phone
    }
}
