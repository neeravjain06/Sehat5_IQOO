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

    fun setMode(asha: Boolean) = viewModelScope.launch { c.settings.update { it.copy(mode = if (asha) Mode.ASHA else Mode.FAMILY) } }

    fun setDemo(on: Boolean) = viewModelScope.launch { if (on) c.demo.enable(now()) else c.demo.disable() }
}
