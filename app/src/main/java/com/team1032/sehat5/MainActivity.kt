package com.team1032.sehat5

import android.os.Bundle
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
        setContent {
            CompositionLocalProvider(LocalSpeaker provides speaker) {
                Sehat5Theme { AppNav() }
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
