package com.team1032.sehat5.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.AppSettings
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Mode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide state: settings (null until loaded) and the active person. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(private val c: AppContainer, private val now: () -> Long = System::currentTimeMillis) : ViewModel() {
    val settings: StateFlow<AppSettings?> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val person: StateFlow<PersonEntity?> = c.settings.settings
        .map { it.activePersonId }
        .flatMapLatest { id -> if (id == null) flowOf(null) else c.health.observePersonEntity(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Time of the latest saved measurement for the active person, or null before the first check. */
    val lastCheckAt: StateFlow<Long?> = person
        .flatMapLatest { p -> if (p == null) flowOf(emptyList()) else c.health.observeHistory(p.id) }
        .map { h -> h.maxOfOrNull { it.takenAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Withdraw consent: stop collection now; data stays until the user deletes it. */
    fun withdraw() = viewModelScope.launch {
        person.value?.let { c.health.updatePerson(it.copy(withdrawnAt = now())) }
    }

    /** Agree again after a withdrawal. */
    fun reconsent(alertsOptIn: Boolean) = viewModelScope.launch {
        person.value?.let { c.health.updatePerson(it.copy(withdrawnAt = null, consentAt = now(), alertsOptIn = alertsOptIn)) }
    }

    /**
     * PRD §6: reset the usual level, e.g. after an illness is treated. Every metric this person has
     * gets a logged reset now; until 3 new valid checks exist only WHO flags apply.
     */
    fun resetBaseline() = viewModelScope.launch {
        val p = person.value ?: return@launch
        val t = now()
        c.health.history(p.id).map { it.metric }.distinct().forEach { c.health.resetBaseline(p.id, it, t) }
    }

    fun setActive(personId: Long) = viewModelScope.launch { c.settings.update { it.copy(activePersonId = personId) }; rescheduleAll() }

    fun setMode(asha: Boolean) = viewModelScope.launch { c.settings.update { it.copy(mode = if (asha) Mode.ASHA else Mode.FAMILY) }; rescheduleAll() }

    fun setDemo(on: Boolean) = viewModelScope.launch { if (on) c.demo.enable(now()) else c.demo.disable(); rescheduleAll() }

    fun setCheckReminder(on: Boolean) = viewModelScope.launch { c.settings.update { it.copy(checkReminderOn = on) }; rescheduleAll() }

    /** Reminders follow the active person and the mode, so both are re-planned whenever those change. */
    private suspend fun rescheduleAll() {
        runCatching { c.reminders.reschedule() }
        runCatching { c.checkReminder.reschedule() }
    }
}
