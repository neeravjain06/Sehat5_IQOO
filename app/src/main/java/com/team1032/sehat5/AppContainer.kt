package com.team1032.sehat5

import android.content.Context
import android.util.Log
import com.team1032.sehat5.check.PendingTest
import com.team1032.sehat5.core.data.DataRights
import com.team1032.sehat5.core.data.DbKeyStore
import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.SettingsRepo
import com.team1032.sehat5.core.data.db.Sehat5Database
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.ScoringEngine
import com.team1032.sehat5.core.voice.VoskAsr
import com.team1032.sehat5.demo.DemoSeeder
import com.team1032.sehat5.meds.CheckReminder
import com.team1032.sehat5.meds.Reminders
import com.team1032.sehat5.perf.PerfLogger
import com.team1032.sehat5.perf.androidDeviceStats
import com.team1032.sehat5.scoring.RulesScoringEngine
import com.team1032.sehat5.sensing.grip.GripTest
import com.team1032.sehat5.sensing.hearing.HearingTest
import com.team1032.sehat5.sensing.pose.ChairRiseTest
import com.team1032.sehat5.sensing.room.RoomTest
import com.team1032.sehat5.sos.Sos
import com.team1032.sehat5.steps.memory.MemoryLearnTest
import com.team1032.sehat5.steps.memory.MemoryRecallTest
import com.team1032.sehat5.steps.questions.QuestionsTest
import com.team1032.sehat5.steps.questions.VitalityTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual DI: one instance per app, created in [App]. No Hilt.
 * Each line names its owner. Swap your own stub for the real thing; leave the other owner's lines alone.
 */
class AppContainer(val context: Context) {
    /** For short writes that must finish even if the screen that asked for them has closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Neerav: PerfLogger. A PerfSink for the steps; the orchestrator also calls perf.sessionJson() for perfJson.
    val perf = PerfLogger(device = androidDeviceStats(context), log = { Log.d(TAG, it) })
    val scoring: ScoringEngine = RulesScoringEngine() // Neerav: scoring engine

    // Sahil: Vosk, loaded at app start (App.kt); reports asrMs to perf
    val voice = VoskAsr(context, perf)
    val asr: Asr = voice

    // Sahil: storage and data rights
    val settings = SettingsRepo(context)
    private val keyStore = DbKeyStore(context)
    private val db: Sehat5Database by lazy { Sehat5Database.open(context, keyStore.passphrase()) }
    val health: HealthRepo by lazy { HealthRepo(db) }
    val dataRights = DataRights(context, keyStore, settings, closeDb = { db.close() })
    val demo: DemoSeeder by lazy { DemoSeeder(health, settings) }
    val reminders = Reminders(context, { health }, settings)  // Sahil: medicine reminders
    val checkReminder = CheckReminder(context, { health }, settings)  // Sahil: weekly "check is due"
    val sos by lazy { Sos(context, { health }, settings, scope) }  // Sahil: SOS button

    /** The check's steps by id (order lives in check/CheckPlan). Swap your PendingTest for the real step. */
    val stepTests: Map<String, MeasurementTest> = mapOf(
        "room" to RoomTest(),                                // Neerav: sensing/room
        "memory_learn" to MemoryLearnTest(asr),              // Sahil
        "chair_rise" to ChairRiseTest(),                     // Neerav: sensing/pose
        "hearing" to HearingTest(),                          // Neerav: sensing/hearing
        "mood" to QuestionsTest.mood(asr),                   // Sahil
        "vitality" to VitalityTest(                          // Sahil: weekly weight + ICOPE questions
            asr,
            history = { id -> health.history(id) },
            saveProfileWeight = { id, kg -> health.person(id)?.let { health.updatePerson(it.copy(weightKg = kg)) } },
        ),
        "grip" to GripTest(),                                // sensing/grip, only reached when the plan includes it
        "vision" to QuestionsTest.vision(asr),               // Sahil: ICOPE eye question (6th capacity)
        "memory_recall" to MemoryRecallTest(asr),            // Sahil
    )
}
