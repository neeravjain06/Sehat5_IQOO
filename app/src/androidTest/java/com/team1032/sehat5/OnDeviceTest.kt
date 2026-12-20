package com.team1032.sehat5

import android.app.NotificationManager
import android.os.Build
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.team1032.sehat5.check.CheckPlan
import com.team1032.sehat5.check.CheckViewModel
import com.team1032.sehat5.check.RunPhase
import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.ImportResult
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.data.db.Sehat5Database
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.data.toModel
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.link.LinkCode
import com.team1032.sehat5.link.LinkError
import com.team1032.sehat5.meds.Reminders
import com.team1032.sehat5.meds.ReminderPlan
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The real app objects, encrypted database included. It wipes the app's data, so it only runs on an emulator. */
@RunWith(AndroidJUnit4::class)
class OnDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val c get() = (ctx.applicationContext as App).container
    private val notes = ctx.getSystemService(NotificationManager::class.java)
    private val now = System.currentTimeMillis()
    private val today = ReminderPlan.dayKey(now)
    private var me = 0L

    private fun person(name: String) = PersonEntity(name = name, age = 70, sex = "F", heightCm = 150, weightKg = 55.0, consentAt = now, createdAt = now)

    @Before fun setUp() = runBlocking {
        assumeTrue("emulator only", Build.HARDWARE == "ranchu")
        if (Build.VERSION.SDK_INT >= 33) inst.uiAutomation.grantRuntimePermission(ctx.packageName, "android.permission.POST_NOTIFICATIONS")
        c.health.allPeople().forEach { c.health.deletePerson(it.id) }
        me = c.health.addPerson(person("Kamla"))
        c.settings.update { com.team1032.sehat5.core.data.AppSettings(onboarded = true, activePersonId = me, remindersOn = true) }
        notes.cancelAll()
    }

    @After fun tearDown() { notes.cancelAll() }

    // --- demo mode

    @Test fun demoTwiceThenOffGoesBackToTheRealPerson() = runBlocking {
        c.demo.enable(now); c.demo.enable(now)
        assertEquals(1, c.health.allPeople().count { it.isDemo })
        c.demo.disable()
        assertEquals(me, c.settings.current().activePersonId)
        assertEquals(0, c.health.allPeople().count { it.isDemo })
        assertFalse(c.settings.current().demoMode)
    }

    @Test fun demoTappedManyTimesAtOnce() = runBlocking {
        (1..6).map { i -> async(kotlinx.coroutines.Dispatchers.Default) { if (i % 3 == 0) c.demo.disable() else c.demo.enable(now) } }.awaitAll()
        c.demo.disable()
        assertEquals(me, c.settings.current().activePersonId)
        assertEquals(listOf(me), c.health.allPeople().map { it.id })
    }

    // --- the check

    private fun vm(p: PersonEntity): CheckViewModel { var v: CheckViewModel? = null; val s = runBlocking { c.settings.current() }; inst.runOnMainSync { v = CheckViewModel(c, p.toModel(), s) }; return v!! }
    private fun ui(block: () -> Unit) = inst.runOnMainSync(block)
    private suspend fun CheckViewModel.await(p: RunPhase) = withTimeout(5_000) { while (run.value.phase != p) delay(10) }
    private fun row(step: String) = CheckPlan.steps.first { it.id == step }.let { s -> s.notDoneMetrics.map { Measurement(0, 0, s.capacity!!, it, 1.0, "", false, 1f, takenAt = System.currentTimeMillis()) } }

    @Test fun aFullCheckSavesEveryRowOnce() = runBlocking {
        val v = vm(c.health.person(me)!!)
        ui { v.start(); v.start() }  // double tap
        v.await(RunPhase.RUNNING)
        for (s in CheckPlan.steps) ui { v.onResult(s.id, row(s.id)); v.onResult(s.id, row(s.id)) }  // every step reports twice
        v.await(RunPhase.DONE)
        assertEquals(1, c.health.counts().checks)
        assertEquals(CheckPlan.steps.sumOf { it.notDoneMetrics.size }, c.health.history(me).size)
        assertTrue(c.health.allSessions().single().completed)
    }

    @Test fun stopOnTheLastStepStillFinishes() = runBlocking {
        val v = vm(c.health.person(me)!!)
        ui { v.start() }; v.await(RunPhase.RUNNING)
        ui { CheckPlan.steps.dropLast(1).forEach { v.onResult(it.id, row(it.id)) }; v.stopPressed(); v.onResult("memory_recall", row("memory_recall")); v.continueAfterStop() }
        v.await(RunPhase.DONE)
        assertEquals(2, c.health.history(me).count { it.notDone })
        assertTrue(c.health.allSessions().single().completed)
    }

    @Test fun endedEarlyIsSavedButNotCountedAsFinished() = runBlocking {
        val v = vm(c.health.person(me)!!)
        ui { v.start() }; v.await(RunPhase.RUNNING)
        ui { v.onResult("room", emptyList()); v.pause(); v.stopPressed(); v.endNow(); v.endNow() }
        v.await(RunPhase.DONE)
        assertEquals(1, c.health.counts().checks)
        assertEquals(0, c.health.allSessions().size)  // finished checks only
        assertNull(c.checkReminder.lastCheckAt(me))
    }

    // --- reminders

    private suspend fun med(name: String, slots: Int) = c.health.addMedicine(MedicineEntity(personId = me, name = name, slots = slots, createdAt = now))
    private suspend fun shown(): List<String> { delay(300); return notes.activeNotifications
        .filter { it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY == 0 }  // newer Androids add a group header of their own
        .map { it.notification.extras.getCharSequence("android.title").toString() } }

    @Test fun reminderIsInTheAppLanguageAndStopsWhenTaken() = runBlocking {
        med("Calcium", Slots.MORNING)
        c.settings.update { it.copy(language = "hi") }
        c.reminders.notifyNow(Slots.MORNING, today)
        val t = shown().single()
        assertTrue(t, t.any { it in 'ऀ'..'ॿ' })
        c.reminders.markTaken(me, Slots.MORNING, today)
        assertEquals(emptyList<String>(), shown())
        c.reminders.notifyNow(Slots.MORNING, today, snoozed = true)  // the snooze rings after it was taken
        assertEquals(emptyList<String>(), shown())
        c.reminders.markTaken(me, Slots.MORNING, today)
        assertEquals(1, c.health.dosesSince(me, today).size)
    }

    @Test fun twoSlotsAtTheSameTimeBothRing() = runBlocking {
        med("A", Slots.MORNING); med("B", Slots.NOON)
        c.settings.update { it.copy(slotTimes = "00:00,00:00,19:00,21:00") }
        c.reminders.notifyNow(Slots.MORNING, today)
        val all = shown()
        assertEquals("$all", 2, all.size)
    }

    @Test fun noRemindersAfterConsentIsWithdrawnOrOnOtherPhones() = runBlocking {
        med("Calcium", Slots.MORNING)
        val p = c.health.person(me)!!
        c.health.updatePerson(p.copy(withdrawnAt = now))
        c.reminders.notifyNow(Slots.MORNING, today); c.checkReminder.notifyNow()
        assertEquals(emptyList<String>(), shown())
        c.health.updatePerson(p)
        for (s in listOf(c.settings.current().copy(viewer = true), c.settings.current().copy(mode = com.team1032.sehat5.core.model.Mode.ASHA))) {
            c.settings.update { s }
            c.reminders.notifyNow(Slots.MORNING, today); c.checkReminder.notifyNow()
            assertEquals(emptyList<String>(), shown())
        }
    }

    // --- data

    @Test fun changingAContactKeepsOneOfEach() = runBlocking {
        repeat(3) { i -> c.health.setContacts(me, listOf(ContactEntity(personId = me, name = "Raju $i", phone = "9", role = "family"))) }
        assertEquals("Raju 2", c.health.contacts(me).single().name)
    }

    @Test fun updateFileReachesTheFamilyPhoneOnce() = runBlocking {
        fun repo() = HealthRepo(Room.inMemoryDatabaseBuilder(ctx, Sehat5Database::class.java).build())
        val elder = repo(); val family = repo()
        val id = elder.addPerson(person("Kamla"))
        val sid = elder.startSession(id, com.team1032.sehat5.core.model.Mode.FAMILY, now)
        elder.saveMeasurements(listOf(Measurement(id, sid, Capacity.MOOD, "mood_yes", 1.0, "", true, 1f, takenAt = now)))
        val key = LinkCode.parse(elder.createLink(id, now))!!
        val file = elder.sealUpdate(id, now + 1)
        val got = family.importUpdate(file, key, now) as ImportResult.Imported
        assertEquals(1, family.history(got.personId).size)
        assertTrue(family.importUpdate(file, key, now) is ImportResult.AlreadyHave)
        assertEquals(1, family.history(got.personId).size)
        val wrong = runCatching { family.importUpdate(file, LinkCode.newKey(), now) }.exceptionOrNull()
        assertTrue("$wrong", wrong is LinkError.WrongCode)
        assertNotNull(runCatching { elder.importUpdate(file, key, now) }.exceptionOrNull())  // the elder's own file
    }

    /** ASHA phone: nobody is dropped, her visit check stays, the elder's self-checks are replaced by each file. */
    @Test fun updateFileJoinsTheAshaListAndKeepsHerVisits() = runBlocking {
        fun repo() = HealthRepo(Room.inMemoryDatabaseBuilder(ctx, Sehat5Database::class.java).build())
        val elder = repo(); val asha = repo()
        val other = asha.addPerson(person("Shanti"))
        val id = elder.addPerson(person("Kamla"))
        fun row(pid: Long, sid: Long, at: Long) = listOf(Measurement(pid, sid, Capacity.MOOD, "mood_yes", 1.0, "", true, 1f, takenAt = at))
        val s1 = elder.startSession(id, com.team1032.sehat5.core.model.Mode.FAMILY, now)
        elder.saveMeasurements(row(id, s1, now))
        val key = LinkCode.parse(elder.createLink(id, now))!!
        val local = asha.connectIncoming(key, now, single = false)
        assertEquals(2, asha.allPeople().size)
        val got = asha.importUpdate(elder.sealUpdate(id, now + 1), key, now, single = false) as ImportResult.Imported
        assertEquals(local, got.personId)
        assertEquals("Kamla", asha.person(local)!!.name)
        val visit = asha.startSession(local, com.team1032.sehat5.core.model.Mode.ASHA, now + 2)  // her visit
        asha.saveMeasurements(row(local, visit, now + 2))
        val s2 = elder.startSession(id, com.team1032.sehat5.core.model.Mode.FAMILY, now + 3)   // another check at home
        elder.saveMeasurements(row(id, s2, now + 3))
        asha.importUpdate(elder.sealUpdate(id, now + 4), key, now, single = false) as ImportResult.Imported
        assertEquals(3, asha.history(local).size)  // 2 self-checks (not 3) + her visit
        assertEquals(1, asha.history(local).count { it.sessionId == visit })
        assertNotNull(asha.person(other))
        asha.updatePerson(asha.person(local)!!.copy(withdrawnAt = now))
        assertTrue(asha.importUpdate(elder.sealUpdate(id, now + 5), key, now, single = false) is ImportResult.Paused)
    }
}
