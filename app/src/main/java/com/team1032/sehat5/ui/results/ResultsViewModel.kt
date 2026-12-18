package com.team1032.sehat5.ui.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.model.AlertDecision
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.scoring.applyResets
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ResultsState(
    val history: List<Measurement> = emptyList(),
    val assessments: List<CapacityAssessment> = emptyList(),
    val decision: AlertDecision? = null,
    val loaded: Boolean = false,
    /** Who an alert goes to by SMS: the family contact (Family mode) or the ASHA (ASHA mode), if saved. */
    val contact: ContactEntity? = null,
)

/** Runs the ScoringEngine (Neerav) over the stored history and exposes it for the results tiles. */
class ResultsViewModel(
    private val c: AppContainer,
    val person: Person,
    val mode: Mode,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val state: StateFlow<ResultsState> = c.health.observeHistory(person.id).map { all ->
        val t = now()
        // Baseline resets from Settings: the latest reset per metric (convention 12-18 (3), Neerav).
        val resets = c.health.baselineResets(person.id).groupBy { it.metric }.mapValues { (_, r) -> r.maxOf { it.at } }
        val h = applyResets(all, resets)
        val role = if (mode == Mode.ASHA) "asha" else "family"
        val contact = c.health.contacts(person.id).let { cs -> cs.firstOrNull { it.role == role } ?: cs.firstOrNull() }
        ResultsState(h, c.scoring.assess(h, t), c.scoring.decide(h, mode, t), loaded = true, contact = contact)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ResultsState())

    /** Called after the user picked an app in the share sheet: keeps a record for "Export my data". */
    fun logShared(text: String, d: AlertDecision) = viewModelScope.launch {
        c.health.logAlert(
            AlertLogEntity(
                personId = person.id, at = now(),
                kind = if (mode == Mode.ASHA && d.ashaReferral) "asha_referral" else "family",
                capacities = d.capacities.joinToString(",") { it.name }, text = text,
            ),
        )
    }
}
