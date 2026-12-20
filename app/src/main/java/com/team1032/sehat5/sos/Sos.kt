package com.team1032.sehat5.sos

import android.content.Context
import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.SettingsRepo
import com.team1032.sehat5.core.data.db.AlertKinds
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.meds.inAppLanguage
import kotlinx.coroutines.CoroutineScope

/** Everything the SOS screens need: the saved numbers, the opt-in and the running SOS. One per app (AppContainer). */
class Sos(
    private val context: Context,
    private val health: () -> HealthRepo,
    private val settings: SettingsRepo,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val phone = SosSender(context)
    val controller = SosController(scope, phone, log = { id, at, text ->
        health().logAlert(AlertLogEntity(personId = id, at = at, kind = AlertKinds.SOS, capacities = "", text = text))
    }, now = now)

    suspend fun contacts(p: PersonEntity): List<SosContact> = SosPlan.saved(p, health().contacts(p.id))

    /** Prefills setup with the family contact already typed in, if SOS has no numbers yet. */
    suspend fun suggested(p: PersonEntity): List<SosContact> {
        val rows = health().contacts(p.id)
        return SosPlan.saved(p, rows).ifEmpty { SosPlan.contacts(rows.filter { it.role == "family" }.map { SosContact(it.name, it.phone) }) }
    }

    /** False if there is nobody to contact, so the screen can send them to setup. */
    suspend fun begin(p: PersonEntity): Boolean {
        val to = contacts(p)
        if (to.isEmpty()) return false
        val local = context.inAppLanguage(settings.current().language)
        controller.start(p.id, p.isDemo, to) { at -> SosMessage.compose(local, p.name, at) }
        return true
    }

    /** Saves the numbers and the opt-in together. The demo person can't be set up: it would replace the real person's SOS. */
    suspend fun enable(p: PersonEntity, contacts: List<SosContact>) {
        val mine = SosPlan.contacts(contacts)
        if (p.isDemo || mine.isEmpty()) return
        replace(p.id, mine)
        settings.update { it.copy(sosPersonId = p.id, sosConsentAt = now()) }
    }

    suspend fun disable(personId: Long) {
        settings.update { if (it.sosPersonId == personId) it.copy(sosPersonId = null, sosConsentAt = null) else it }
        replace(personId, emptyList())
    }

    private suspend fun replace(personId: Long, mine: List<SosContact>) {
        val others = health().contacts(personId).filter { it.role != SosPlan.ROLE }
        health().setContacts(personId, others + mine.map { ContactEntity(personId = personId, name = it.name, phone = it.phone, role = SosPlan.ROLE) })
    }
}
