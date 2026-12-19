package com.team1032.sehat5.demo

import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.SettingsRepo
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Mode
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Turns demo mode on (adds Amma and her history) and off (removes every demo row). */
class DemoSeeder(private val health: HealthRepo, private val settings: SettingsRepo) {

    private val lock = Mutex()

    /** Removes every demo row even if the seeding is tapped twice; the real person to go back to is never lost. */
    suspend fun enable(now: Long) = lock.withLock {
        val before = settings.current()
        val real = health.allPeople().filter { !it.isDemo }.map { it.id }
        val prev = restore(before.activePersonId.takeIf { it in real } ?: before.prevPersonId, real)
        health.deleteDemoData()  // never two Ammas
        val id = health.addPerson(
            PersonEntity(
                name = DemoSeed.NAME, age = DemoSeed.AGE, sex = "F", heightCm = 152, weightKg = 58.0,
                consentAt = DemoSeed.takenAt(0, now), isDemo = true, alertsOptIn = true,
                usualPlace = "home", createdAt = DemoSeed.takenAt(0, now), medsConsentAt = DemoSeed.takenAt(0, now),
            ),
        )
        health.setContacts(id, listOf(ContactEntity(personId = id, name = "Raju (demo)", phone = "+91 00000 00000", role = "family")))
        // Two everyday supplements, so the video can show a reminder without implying any condition.
        health.addMedicine(MedicineEntity(personId = id, name = "Calcium + D3", slots = Slots.MORNING, createdAt = now))
        health.addMedicine(MedicineEntity(personId = id, name = "Vitamin B12", slots = Slots.MORNING or Slots.NIGHT, createdAt = now))
        val rows = DemoSeed.measurements(id, now)
        rows.groupBy { it.sessionId }.toSortedMap().forEach { (_, check) ->
            val at = check.first().takenAt
            val sid = health.startSession(id, Mode.FAMILY, at, isDemo = true)
            health.saveMeasurements(check.map { it.copy(sessionId = sid) })
            health.finishSession(sid, durationS = 300 + (at % 60).toInt(), perfJson = null)
        }
        settings.update { it.copy(demoMode = true, prevPersonId = prev, activePersonId = id) }
    }

    suspend fun disable() = lock.withLock {
        val real = health.allPeople().filter { !it.isDemo }.map { it.id }
        // Someone real may have been added or picked while demo was on: stay with them.
        settings.update { it.copy(demoMode = false, activePersonId = restore(it.activePersonId.takeIf { id -> id in real } ?: it.prevPersonId, real), prevPersonId = null) }
        health.deleteDemoData()  // cascades to sessions, measurements, contacts, alerts
    }

    companion object {
        /** [wanted] if that person still exists, else the first real person, else nobody. */
        fun restore(wanted: Long?, realIds: List<Long>): Long? = wanted?.takeIf { it in realIds } ?: realIds.minOrNull()
    }
}
