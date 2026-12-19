package com.team1032.sehat5

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.db.Sehat5Database
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A phone with an older Sehat5 must keep every check after an update. Uses its own encrypted file. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val name = "migration-test.db"
    private val pass = ByteArray(32) { it.toByte() }
    private val inst = InstrumentationRegistry.getInstrumentation()

    @Before fun native() { System.loadLibrary("sqlcipher"); inst.targetContext.deleteDatabase(name) }

    /** The old database exactly as that version made it (app/schemas), then opened by today's app: Room migrates and checks every table. */
    private fun openFrom(version: Int, more: (SQLiteDatabase) -> Unit = {}): HealthRepo {
        val schema = JSONObject(inst.context.assets.open("${Sehat5Database::class.java.name}/$version.json").bufferedReader().readText()).getJSONObject("database")
        val file = inst.targetContext.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, pass, null, null).apply {
            fun each(a: org.json.JSONArray?, f: (JSONObject) -> Unit) { if (a != null) for (i in 0 until a.length()) f(a.getJSONObject(i)) }
            each(schema.getJSONArray("entities")) { e ->
                val t = e.getString("tableName")
                execSQL(e.getString("createSql").replace("\${TABLE_NAME}", t))
                each(e.optJSONArray("indices")) { execSQL(it.getString("createSql").replace("\${TABLE_NAME}", t)) }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) execSQL(setup.getString(i))
            execSQL("INSERT INTO person (id,name,age,sex,heightCm,weightKg,chairCm,consentAt,guardianName,isDemo,usualPlace,shareNumbers,alertsOptIn,withdrawnAt,createdAt) VALUES (1,'अम्मा',72,'F',152,58.5,45,10,NULL,0,'home',0,1,NULL,10)")
            execSQL("INSERT INTO check_session (id,personId,startedAt,durationS,perfJson,isDemo,mode,completed) VALUES (1,1,20,300,NULL,0,'FAMILY',1)")
            execSQL("INSERT INTO measurement (personId,sessionId,capacity,metric,value,unit,whoFlag,quality,notDone,notDoneReason,takenAt,rawJson) VALUES (1,1,'MOBILITY','sts_time_s',12.5,'s',0,1.0,0,NULL,21,NULL)")
            more(this)
            this.version = version
            close()
        }
        return HealthRepo(Room.databaseBuilder(inst.targetContext, Sehat5Database::class.java, name).openHelperFactory(SupportOpenHelperFactory(pass)).build())
    }

    private fun check(r: HealthRepo) = runBlocking {
        val p = r.person(1)!!
        assertEquals("अम्मा", p.name); assertEquals(58.5, p.weightKg!!, 0.0); assertNull(p.medsCountBand)
        val m = r.history(1).single()
        assertEquals("sts_time_s", m.metric); assertEquals(12.5, m.value, 0.0)
        assertTrue(r.allSessions().single().completed)
        assertNull(r.outgoingLink(1))
        assertEquals(26 + 6, r.createLink(1, 50).length)  // the new table works after the update
    }

    @Test fun from1() = check(openFrom(1))

    @Test fun from2() = runBlocking {
        val r = openFrom(2) { it.execSQL("INSERT INTO medicine (id,personId,name,slots,active,createdAt,expiry) VALUES (5,1,'Calcium',9,1,30,NULL)") }
        check(r)
        assertEquals("Calcium", r.medicines(1).single().name)
    }
}
