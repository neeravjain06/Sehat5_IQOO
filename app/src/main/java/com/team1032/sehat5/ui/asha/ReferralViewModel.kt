package com.team1032.sehat5.ui.asha

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.model.AlertDecision
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.scoring.applyResets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of the referral list. [sentAt] is set once a referral was shared after the latest check. */
data class Referral(val person: Person, val decision: AlertDecision, val lastCheckAt: Long, val sentAt: Long?, val contact: ContactEntity? = null)

data class ReferralState(val loaded: Boolean = false, val rows: List<Referral> = emptyList())

/**
 * ASHA referral list (PRD P0 #10): everyone whose latest checks give an ASHA referral (any WHO flag,
 * PRD §6). Built over all people on the phone, so P1 multi-profile needs no rework.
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
            val sent = c.health.alerts(p.id).filter { it.kind == "asha_referral" && it.at >= last }.maxOfOrNull { it.at }
            val contact = c.health.contacts(p.id).let { cs -> cs.firstOrNull { it.role == "asha" } ?: cs.firstOrNull() }
            Referral(p, d, last, sent, contact)
        }.sortedWith(compareBy<Referral> { it.sentAt != null }.thenByDescending { it.lastCheckAt })
        ReferralState(loaded = true, rows = rows)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReferralState())

    fun logSent(r: Referral, text: String) = viewModelScope.launch {
        c.health.logAlert(
            AlertLogEntity(personId = r.person.id, at = now(), kind = "asha_referral",
                capacities = r.decision.capacities.joinToString(",") { it.name }, text = text),
        )
        sent.value++
    }
}
