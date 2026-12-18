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
import com.team1032.sehat5.ui.theme.Sehat5Theme

// Single activity. AppCompatActivity (not ComponentActivity) so the per-app Hindi locale
// also applies on Android 8 to 12.
class MainActivity : AppCompatActivity() {
    private lateinit var speaker: Speaker
    /** (slot, day) when opened from a medicine reminder. */
    private val pendingMed = mutableStateOf<Pair<Int, Int>?>(null)

    private fun readMed(i: Intent?) {
        val slot = i?.getIntExtra(Reminders.EXTRA_SLOT, 0) ?: 0
        if (slot != 0) pendingMed.value = slot to i!!.getIntExtra(Reminders.EXTRA_DAY, 0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readMed(intent)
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
        readMed(intent)
        setContent {
            CompositionLocalProvider(LocalSpeaker provides speaker) {
                Sehat5Theme { AppNav(pendingMed.value, onMedHandled = { pendingMed.value = null }) }
            }
        }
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
