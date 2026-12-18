package com.team1032.sehat5

import android.content.Context
import com.team1032.sehat5.core.data.DataRights
import com.team1032.sehat5.core.data.DbKeyStore
import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.SettingsRepo
import com.team1032.sehat5.core.data.db.Sehat5Database
import com.team1032.sehat5.steps.memory.MemoryLearnTest
import com.team1032.sehat5.steps.memory.MemoryRecallTest
import com.team1032.sehat5.steps.questions.QuestionsTest
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.check.PendingTest
import com.team1032.sehat5.core.voice.VoskAsr
import com.team1032.sehat5.demo.DemoSeeder
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.ScoringEngine

/**
 * Manual DI: one instance per app, created in [App]. No Hilt.
 * Each line names its owner. Swap your own stub for the real thing; leave the other owner's lines alone.
 */
class AppContainer(val context: Context) {
    val perf: PerfSink = NoopPerfSink()             // Neerav: PerfLogger
    val scoring: ScoringEngine = StubScoringEngine() // Neerav: scoring engine
    val voice = VoskAsr(context)                      // Sahil: Vosk, loaded at app start (App.kt)
    val asr: Asr = voice

    // Sahil: storage and data rights
    val settings = SettingsRepo(context)
    private val keyStore = DbKeyStore(context)
    private val db: Sehat5Database by lazy { Sehat5Database.open(context, keyStore.passphrase()) }
    val health: HealthRepo by lazy { HealthRepo(db) }
    val dataRights = DataRights(context, keyStore, settings, closeDb = { db.close() })
    val demo: DemoSeeder by lazy { DemoSeeder(health, settings) }

    /** The check's steps by id (order lives in check/CheckPlan). Swap your PendingTest for the real step. */
    val stepTests: Map<String, MeasurementTest> = mapOf(
        "room" to PendingTest("room", "Neerav"),             // Neerav: sensing/room
        "memory_learn" to MemoryLearnTest(),                 // Sahil
        "chair_rise" to PendingTest("chair_rise", "Neerav"), // Neerav: sensing/pose
        "hearing" to PendingTest("hearing", "Neerav"),       // Neerav: sensing/hearing
        "mood" to QuestionsTest.mood(asr),                   // Sahil
        "vitality" to QuestionsTest.vitality(asr),           // Sahil
        "memory_recall" to MemoryRecallTest(asr),            // Sahil
    )
}
