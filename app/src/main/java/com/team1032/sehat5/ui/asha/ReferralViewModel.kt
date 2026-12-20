package com.team1032.sehat5.ui.asha

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.db.AlertKinds
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.model.AlertDecision
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.meds.MedicineReview
import com.team1032.sehat5.scoring.applyResets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of the referral list. [sentAt] is set once a referral was shared after the latest check. */
data class Referral(
    val person: Person, val decision: AlertDecision, val lastCheckAt: Long, val sentAt: Long?,
    val contact: ContactEntity? = null,
    /** Set when the ASHA marked "saw the doctor" after the latest check. A newer flagged check re-opens it. */
    val doneAt: Long? = null,
    val medicines: List<String> = emptyList(),
    val medsReview: Boolean = false,
)

data class ReferralState(
    val loaded: Boolean = false,
    val rows: List<Referral> = emptyList(),
    val last30: ImpactNumbers = ImpactNumbers(),
    val allTime: ImpactNumbers = ImpactNumbers(),
    val anyDemo: Boolean = false,
)

/**
 * ASHA referral list (PRD P0 #10): everyone whose latest checks give an ASHA referral (any WHO flag,
 * PRD §6). Built over all people on the phone, so P1 multi-profile needs no rework. Elders who send their
 * own checks from their phone are listed like everyone else; their self-checks only stay out of the impact card.
 */
class ReferralViewModel(private val c: AppContainer, private val now: () -> Long = System::currentTimeMillis) : ViewModel() {
    private val sent = MutableStateFlow(0)  // bumps after each referral so "sent" shows at once

    val state: StateFlow<ReferralState> = combine(c.health.observePeople(), sent) { people, _ -> people }.map { people ->
        val t = now()
        val rows = people.mapNotNull { p ->
            val all = c.health.history(p.id)
            if (all.isEmpty()) return@mapNotNull null
            val resets = c.health.baselineResets(p.id).groupBy { it.metric }.mapValues { (_, r) -> r.maxOf { it.at } }
            val d = c.scoring.decide(applyResets(all, resets), Mode.ASHA, t)
            if (!d.ashaReferral) return@mapNotNull null
            val last = all.maxOf { it.takenAt }
            val alerts = c.health.alerts(p.id)
            val sent = alerts.filter { it.kind == AlertKinds.ASHA_REFERRAL && it.at >= last }.maxOfOrNull { it.at }
            val contact = c.health.contacts(p.id).let { cs -> cs.firstOrNull { it.role == "asha" } ?: cs.firstOrNull() }
            val meds = c.health.medicines(p.id).map { it.name }
            Referral(p, d, last, sent, contact, doneAt = Impact.doneAt(alerts, last), medicines = meds,
                medsReview = MedicineReview.needsReview(meds.size, c.health.person(p.id)?.medsCountBand))
        }.sortedWith(compareBy<Referral> { it.doneAt != null }.thenBy { it.sentAt != null }.thenByDescending { it.lastCheckAt })
        val demoIds = people.filter { it.isDemo }.map { it.id }.toSet()
        val sessions = c.health.allSessions()
        val alerts = c.health.allAlerts()
        val linked = c.health.incomingLinks().map { it.personId }.toSet()  // elders who send from their own phone
        ReferralState(
            loaded = true, rows = rows,
            last30 = Impact.compute(sessions, alerts, demoIds, since = t - 30 * Impact.DAY_MS, linkedIds = linked),
            allTime = Impact.compute(sessions, alerts, demoIds, linkedIds = linked),
            anyDemo = demoIds.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReferralState())

    fun logSent(r: Referral, text: String) = viewModelScope.launch {
        c.health.logAlert(
            AlertLogEntity(personId = r.person.id, at = now(), kind = AlertKinds.ASHA_REFERRAL,
                capacities = r.decision.capacities.joinToString(",") { it.name }, text = text),
        )
        sent.value++
    }

    /** The ASHA confirms the person saw a doctor. Nothing is sent; it only closes the row and counts. */
    fun markDone(r: Referral) = viewModelScope.launch {
        c.health.logAlert(
            AlertLogEntity(personId = r.person.id, at = now(), kind = AlertKinds.REFERRAL_DONE,
                capacities = r.decision.capacities.joinToString(",") { it.name }, text = ""),
        )
        sent.value++
    }
}
