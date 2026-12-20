package com.team1032.sehat5.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Mode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Steps in order. Consent comes before anything personal is asked (DPDP notice before collection). */
enum class ObStep { LANGUAGE, ROLE, GUARDIAN, CONSENT, PROFILE, BODY, CHAIR, CONTACT, DONE, VIEWER_NOTICE }

data class ObState(
    val step: ObStep = ObStep.LANGUAGE,
    val language: String = "hi",
    val mode: Mode = Mode.FAMILY,
    val viewer: Boolean = false,
    val rolePicked: Boolean = false, // no role tile looks chosen until one is tapped
    val guardianLegal: Boolean = false,
    val guardianName: String = "",
    val alertsOptIn: Boolean = false,
    val consentAt: Long? = null,
    val name: String = "",
    val age: String = "",
    val sex: String = "",
    val heightCm: String = "",
    val weightKg: String = "",
    val chairCm: Int = 45,
    val contactName: String = "",
    val contactPhone: String = "",
    val saving: Boolean = false,
    /** Tapped "Not now" on consent: show that nothing was saved. */
    val declined: Boolean = false,
) {
    val profileValid get() = name.isNotBlank() && (age.toIntOrNull() ?: 0) in 40..120 && sex.isNotEmpty()
    val guardianValid get() = !guardianLegal || guardianName.isNotBlank()
    val contactValid get() = contactPhone.filter { it.isDigit() }.length >= 10
}

/**
 * [addPerson]: ASHA adds another elder. Starts at "who is consenting", records that elder's own
 * consent (COMPLIANCE §1, ASHA mode), skips language/mode and the alert contact, and only switches the
 * active person at the end (settings are otherwise untouched).
 */
class OnboardingViewModel(
    private val c: AppContainer,
    val addPerson: Boolean = false,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _s = MutableStateFlow(if (addPerson) ObState(step = ObStep.GUARDIAN, mode = com.team1032.sehat5.core.model.Mode.ASHA) else ObState())
    val state: StateFlow<ObState> = _s

    fun edit(block: (ObState) -> ObState) = _s.update(block)

    fun go(step: ObStep) = _s.update { it.copy(step = step) }

    fun back() = _s.update {
        if (it.step == ObStep.VIEWER_NOTICE) return@update it.copy(step = ObStep.ROLE)
        val prev = ObStep.entries.getOrNull(it.step.ordinal - 1) ?: return@update it
        it.copy(step = prev)
    }

    fun agree() = _s.update { it.copy(consentAt = now(), step = ObStep.PROFILE) }

    /** "Not now": nothing was stored, so just start over. */
    fun decline() = _s.update { if (addPerson) ObState(step = ObStep.GUARDIAN, mode = it.mode, declined = true) else ObState(language = it.language, declined = true) }

    /** After chair height: the contact step, or straight to saving when adding a person (the ASHA is the contact). */
    fun afterChair() { if (addPerson) finish(skipContact = true, onDone = {}) else go(ObStep.CONTACT) }

    /** Family-member phone: no person, no consent record; only the files the elder sends are added later. */
    fun finishViewer() {
        val s = _s.value
        if (s.saving) return
        _s.update { it.copy(saving = true) }
        viewModelScope.launch {
            c.settings.update { it.copy(onboarded = true, viewer = true, mode = Mode.FAMILY, language = s.language, activePersonId = null) }
            _s.update { it.copy(saving = false) }
        }
    }

    /** Saves the person, contact and settings. Only called after consent. */
    fun finish(skipContact: Boolean, onDone: () -> Unit) {
        val s = _s.value
        if (s.consentAt == null || s.saving) return
        _s.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = c.health.addPerson(
                PersonEntity(
                    name = s.name.trim(),
                    age = s.age.toInt(),
                    sex = s.sex,
                    heightCm = s.heightCm.toIntOrNull()?.takeIf { it in 100..220 },
                    weightKg = s.weightKg.replace(',', '.').toDoubleOrNull()?.takeIf { it in 25.0..200.0 },
                    chairCm = s.chairCm,
                    consentAt = s.consentAt,
                    guardianName = s.guardianName.trim().takeIf { s.guardianLegal && it.isNotEmpty() },
                    alertsOptIn = s.alertsOptIn,
                    usualPlace = "home",
                    createdAt = now(),
                ),
            )
            if (!skipContact && s.contactValid) {
                val role = if (s.mode == Mode.ASHA) "asha" else "family"
                c.health.setContacts(id, listOf(ContactEntity(personId = id, name = s.contactName.trim(), phone = s.contactPhone.trim(), role = role)))
            }
            if (addPerson) c.settings.update { it.copy(activePersonId = id) }
            else c.settings.update { it.copy(onboarded = true, mode = s.mode, activePersonId = id, language = s.language) }
            _s.update { it.copy(saving = false, step = ObStep.DONE) }
            onDone()
        }
    }

    /** Leaves the "All set" screen. Everything is already saved by [finish]. */
    fun closeDone() = _s.update { if (it.step == ObStep.DONE) it.copy(step = ObStep.LANGUAGE) else it }
}
