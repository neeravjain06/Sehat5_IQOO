package com.team1032.sehat5

import com.team1032.sehat5.core.data.ExportJson
import com.team1032.sehat5.core.data.PersonExport
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.MeasurementEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExportJsonTest {
    private val amma = PersonEntity(
        id = 1, name = "Amma \"Kamla\"", age = 72, sex = "F", heightCm = null, weightKg = 58.5,
        consentAt = 1_000L, createdAt = 0L, usualPlace = "घर",
    )

    @Test
    fun exportHoldsEverythingAndEscapes() {
        val json = ExportJson.build(
            exportedAt = 5L,
            people = listOf(
                PersonExport(
                    person = amma,
                    contacts = listOf(ContactEntity(personId = 1, name = "Raju", phone = "+91 98", role = "family")),
                    sessions = emptyList(),
                    measurements = listOf(
                        MeasurementEntity(
                            personId = 1, sessionId = 1, capacity = "MOBILITY", metric = "sts_time_s", value = 12.5,
                            unit = "s", whoFlag = false, quality = 0.75f, notDone = false, notDoneReason = null,
                            takenAt = 2L, rawJson = null,
                        ),
                    ),
                    alerts = emptyList(),
                ),
            ),
        )
        assertTrue(json.contains("\"name\": \"Amma \\\"Kamla\\\"\""))
        assertTrue(json.contains("\"usualPlace\": \"घर\""))
        assertTrue(json.contains("\"metric\": \"sts_time_s\""))
        assertTrue(json.contains("\"heightCm\": null"))
        assertTrue(json.contains("\"checks\": []"))
        assertEquals(json.count { it == '{' }, json.count { it == '}' })
        assertEquals(json.count { it == '[' }, json.count { it == ']' })
        // Written out so the build check can validate it with a real JSON parser.
        File("build/export-sample.json").writeText(json)
    }
}
