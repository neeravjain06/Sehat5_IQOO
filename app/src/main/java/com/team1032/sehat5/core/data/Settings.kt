package com.team1032.sehat5.core.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.team1032.sehat5.core.model.Mode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "settings")

/** App-level settings. Nothing health-related lives here; that is all in the encrypted DB. */
data class AppSettings(
    val onboarded: Boolean = false,
    val mode: Mode = Mode.FAMILY,
    val activePersonId: Long? = null,
    val demoMode: Boolean = false,
    /** The real person to go back to when demo mode is turned off. */
    val prevPersonId: Long? = null,
    /** Language picked during onboarding: "hi" or "en". */
    val language: String = "hi",
    /** Medicine reminders switched on by the family (Family mode only). */
    val remindersOn: Boolean = false,
    /** Reminder time per slot, "HH:MM,HH:MM,HH:MM,HH:MM" (morning, noon, evening, night). */
    val slotTimes: String = "08:00,13:00,19:00,21:00",
    /** Weekly "check is due" reminder (Family mode). On unless switched off. */
    val checkReminderOn: Boolean = true,
    /** Family-member phone: read-only viewer of an elder's results. Never schedules reminders. */
    val viewer: Boolean = false,
    /** Pull cord on Home: null follows the phone's dark-mode setting; true/false is the user's override. */
    val darkTheme: Boolean? = null,
    /** The person who agreed to the SOS notice on this phone, and when; null = SOS is off. */
    val sosPersonId: Long? = null,
    val sosConsentAt: Long? = null,
)

class SettingsRepo(private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val mode = stringPreferencesKey("mode")
        val activePerson = longPreferencesKey("active_person")
        val demo = booleanPreferencesKey("demo_mode")
        val prevPerson = longPreferencesKey("prev_person")
        val language = stringPreferencesKey("language")
        val reminders = booleanPreferencesKey("reminders_on")
        val slotTimes = stringPreferencesKey("slot_times")
        val checkReminder = booleanPreferencesKey("check_reminder_on")
        val viewer = booleanPreferencesKey("viewer")
        val darkTheme = booleanPreferencesKey("dark_theme")
        val sosPerson = longPreferencesKey("sos_person")
        val sosConsentAt = longPreferencesKey("sos_consent_at")
    }

    val settings: Flow<AppSettings> = context.store.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(block: (AppSettings) -> AppSettings) {
        context.store.edit { p ->
            val s = block(p.toSettings())
            p[K.onboarded] = s.onboarded
            p[K.mode] = s.mode.name
            if (s.activePersonId != null) p[K.activePerson] = s.activePersonId else p.remove(K.activePerson)
            p[K.demo] = s.demoMode
            if (s.prevPersonId != null) p[K.prevPerson] = s.prevPersonId else p.remove(K.prevPerson)
            p[K.language] = s.language
            p[K.reminders] = s.remindersOn
            p[K.slotTimes] = s.slotTimes
            p[K.checkReminder] = s.checkReminderOn
            p[K.viewer] = s.viewer
            if (s.darkTheme != null) p[K.darkTheme] = s.darkTheme else p.remove(K.darkTheme)
            if (s.sosPersonId != null) p[K.sosPerson] = s.sosPersonId else p.remove(K.sosPerson)
            if (s.sosConsentAt != null) p[K.sosConsentAt] = s.sosConsentAt else p.remove(K.sosConsentAt)
        }
    }

    suspend fun clear() {
        context.store.edit { it.clear() }
    }

    private fun Preferences.toSettings() = AppSettings(
        onboarded = this[K.onboarded] ?: false,
        mode = this[K.mode]?.let { runCatching { Mode.valueOf(it) }.getOrNull() } ?: Mode.FAMILY,
        activePersonId = this[K.activePerson],
        demoMode = this[K.demo] ?: false,
        prevPersonId = this[K.prevPerson],
        language = this[K.language] ?: "hi",
        remindersOn = this[K.reminders] ?: false,
        slotTimes = this[K.slotTimes] ?: "08:00,13:00,19:00,21:00",
        checkReminderOn = this[K.checkReminder] ?: true,
        viewer = this[K.viewer] ?: false,
        darkTheme = this[K.darkTheme],
        sosPersonId = this[K.sosPerson],
        sosConsentAt = this[K.sosConsentAt],
    )
}
