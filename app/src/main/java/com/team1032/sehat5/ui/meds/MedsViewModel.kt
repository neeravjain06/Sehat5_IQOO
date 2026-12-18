package com.team1032.sehat5.ui.meds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Medicines for one person. Names and times of day only; set up by family or the ASHA. */
class MedsViewModel(private val c: AppContainer, val personId: Long, private val now: () -> Long = System::currentTimeMillis) : ViewModel() {
    val person: StateFlow<PersonEntity?> = c.health.observePersonEntity(personId).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val medicines: StateFlow<List<MedicineEntity>> = c.health.observeMedicines(personId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun updatePerson(block: (PersonEntity) -> PersonEntity) = viewModelScope.launch {
        c.health.person(personId)?.let { c.health.updatePerson(block(it)) }
    }

    fun agree() = updatePerson { it.copy(medsConsentAt = now()) }
    fun setBand(band: Int?) = updatePerson { it.copy(medsCountBand = band) }

    fun add(name: String, slots: Int) = viewModelScope.launch {
        if (name.isBlank() || slots == 0) return@launch
        c.health.addMedicine(MedicineEntity(personId = personId, name = name.trim(), slots = slots, createdAt = now()))
        c.reminders.reschedule()
    }

    fun remove(id: Long) = viewModelScope.launch { c.health.removeMedicine(id); c.reminders.reschedule() }
}
