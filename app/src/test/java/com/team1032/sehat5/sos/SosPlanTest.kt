package com.team1032.sehat5.sos

import com.team1032.sehat5.core.data.AppSettings
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SosPlanTest {
    private val amma = PersonEntity(id = 7, name = "Amma", age = 72, sex = "F", heightCm = null, weightKg = null, consentAt = 1, createdAt = 1)
    private fun row(name: String, phone: String, role: String) = ContactEntity(personId = 7, name = name, phone = phone, role = role)

    @Test fun numbersAreCleaned() {
        assertEquals("+919876543210", SosPlan.cleanNumber(" +91 98765-43210 "))
        assertEquals("09876543210", SosPlan.cleanNumber("098765 43210"))
        assertEquals("9876543210", SosPlan.cleanNumber("९८७६५४३२१०"))
        listOf("", "112", "98765", "+", "hello", "1234567890123456").forEach { assertNull(it, SosPlan.cleanNumber(it)) }
    }

    @Test fun samePhoneOnceAndAtMostTwo() {
        val got = SosPlan.contacts(listOf(SosContact("Raju", "+91 98765 43210"), SosContact("Raju again", "09876543210"),
            SosContact("bad", "123"), SosContact(" Meena ", "9000000001"), SosContact("Third", "9000000002")))
        assertEquals(listOf(SosContact("Raju", "+919876543210"), SosContact("Meena", "9000000001")), got)
    }

    @Test fun onlySosNumbersAreUsedForARealPerson() {
        val rows = listOf(row("Son", "9000000001", "family"), row("ASHA", "9000000002", "asha"), row("Meena", "9000000003", "sos"))
        assertEquals(listOf("Meena"), SosPlan.saved(amma, rows).map { it.name })
        assertEquals(emptyList<SosContact>(), SosPlan.saved(amma, rows.take(2)))
        assertEquals(listOf("Raju"), SosPlan.saved(amma.copy(isDemo = true), listOf(row("Raju", "+91 00000 00000", "family"))).map { it.name })
    }

    @Test fun everyPhoneState() {
        for (tel in listOf(true, false)) for (sms in listOf(true, false)) for (call in listOf(true, false)) {
            assertEquals(SosActions(false, CallWay.NONE), SosPlan.actions(demo = true, tel, sms, call))
            val a = SosPlan.actions(demo = false, tel, sms, call)
            assertEquals(tel && sms, a.sms)
            assertEquals(if (tel && call) CallWay.AUTO else CallWay.DIALER, a.call)
        }
    }

    @Test fun shownOnlyOnTheEldersOwnPhone() {
        val on = AppSettings(sosPersonId = 7)
        assertEquals(SosStatus.ON, SosPlan.status(on, amma))
        assertEquals(SosStatus.OFF, SosPlan.status(AppSettings(), amma))
        assertEquals("someone else agreed", SosStatus.OFF, SosPlan.status(AppSettings(sosPersonId = 8), amma))
        assertEquals(SosStatus.HIDDEN, SosPlan.status(on.copy(mode = Mode.ASHA), amma))
        assertEquals(SosStatus.HIDDEN, SosPlan.status(on.copy(viewer = true), amma))
        assertEquals(SosStatus.HIDDEN, SosPlan.status(on, amma.copy(withdrawnAt = 5)))
        assertEquals(SosStatus.ON, SosPlan.status(AppSettings(), amma.copy(isDemo = true)))
    }
}
