package com.team1032.sehat5

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import com.team1032.sehat5.meds.Reminders
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.runtime.CompositionLocalProvider
import com.team1032.sehat5.core.voice.Speaker
import com.team1032.sehat5.ui.AppNav
import com.team1032.sehat5.ui.theme.LocalSpeaker
import com.team1032.sehat5.ui.theme.SehatTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState

// Single activity. AppCompatActivity (not ComponentActivity) so the per-app Hindi locale
// also applies on Android 8 to 12.
class MainActivity : AppCompatActivity() {
    private lateinit var speaker: Speaker
    /** (slot, day) when opened from a medicine reminder. */
    private val pendingMed = mutableStateOf<Pair<Int, Int>?>(null)
    /** A family-link update file opened from another app (WhatsApp, Files, Gmail). */
    private val pendingUpdate = mutableStateOf<android.net.Uri?>(null)

    private fun readUpdate(i: Intent?) {
        if (i == null || i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return  // reopened from recents
        val uri = com.team1032.sehat5.ui.link.updateUri(i) ?: return
        pendingUpdate.value = uri
        i.action = Intent.ACTION_MAIN  // once only
    }

    private fun readMed(i: Intent?) {
        val slot = i?.getIntExtra(Reminders.EXTRA_SLOT, 0) ?: 0
        if (slot == 0 || i!!.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return  // reopened from recents, not from the reminder
        pendingMed.value = slot to i.getIntExtra(Reminders.EXTRA_DAY, 0)
        i.removeExtra(Reminders.EXTRA_SLOT)  // once only
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readMed(intent)
        readUpdate(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hindi is the default (rule 6). This must run after an AppCompat activity exists: from
        // Application.onCreate it is silently ignored on Android 13+ (found on the emulator, 17 Dec).
        // The choice is stored by the system, so this only fires on the very first launch.
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("hi"))
        }
        enableEdgeToEdge()
        speaker = Speaker(this)
        if (savedInstanceState == null) { readMed(intent); readUpdate(intent) }  // not again after a language switch
        rememberLanguage()
        setContent {
            CompositionLocalProvider(LocalSpeaker provides speaker) {
                val darkFlow = androidx.compose.runtime.remember { (application as App).container.settings.settings.map { it.darkTheme } }
                val dark by darkFlow.collectAsState(initial = null)
                val isDark = dark ?: androidx.compose.foundation.isSystemInDarkTheme()
                // Status/nav bar icons follow the app's theme, not only the phone's (the pull cord can differ).
                androidx.compose.runtime.SideEffect {
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !isDark; isAppearanceLightNavigationBars = !isDark
                    }
                }
                SehatTheme(isDark) { AppNav(pendingMed.value, onMedHandled = { pendingMed.value = null },
                    pendingUpdate = pendingUpdate.value, onUpdateHandled = { pendingUpdate.value = null }) }
            }
        }
    }

    /** Reminders need the language when no screen is open; a switch recreates this activity, so this keeps up. */
    private fun rememberLanguage() {
        val lang = if (AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en")) "en" else "hi"
        val c = (application as App).container
        c.scope.launch { if (c.settings.current().language != lang) c.settings.update { it.copy(language = lang) } }
    }

    override fun onPause() {
        super.onPause()
        speaker.stop()  // never keep talking in the background
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }
}
