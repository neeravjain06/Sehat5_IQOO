package com.team1032.sehat5.sos

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.team1032.sehat5.App
import com.team1032.sehat5.core.data.AppSettings
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.voice.Speaker
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.LocalSpeaker
import com.team1032.sehat5.ui.theme.SehatTheme

/**
 * Developer screen, not in release builds: the SOS flow before it is hooked into Home. Finish onboarding first.
 * It REALLY texts and calls the saved numbers, except in demo mode.
 * adb shell am start -n com.team1032.sehat5/.sos.SosTrialActivity
 */
class SosTrialActivity : AppCompatActivity() {
    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speaker = Speaker(this)
        val c = (application as App).container
        setContent { CompositionLocalProvider(LocalSpeaker provides speaker) {
            val s by c.settings.settings.collectAsState(AppSettings())
            // Same light/dark as the app: the pull cord on Home, else the phone's setting.
            SehatTheme(s.darkTheme) {
            val p by produceState<PersonEntity?>(null, s.activePersonId) { value = s.activePersonId?.let { c.health.person(it) } }
            var screen by rememberSaveable { mutableStateOf("home") }
            val who = p
            when {
                who == null -> ElderScreen("SOS trial", speak = null) { Para("Finish onboarding in the app first.") }
                screen == "sos" -> SosScreen(c.sos, who, onNoContacts = { screen = "setup" }, onClose = { screen = "home" })
                screen == "setup" -> SosSetupScreen(c.sos, who, on = s.sosPersonId == who.id, onDone = { screen = "home" })
                else -> ElderScreen("SOS trial", speak = null) {
                    val st = SosPlan.status(s, who)
                    Para("Debug only. Demo person: ${who.isDemo}. Status: $st")
                    if (st == SosStatus.ON) SosButton({ screen = "sos" })
                    if (!who.isDemo) BigButton("Set up", { screen = "setup" }, outlined = true)
                }
            }
        } } }
    }

    override fun onPause() { super.onPause(); speaker.stop() }
    override fun onDestroy() { speaker.shutdown(); super.onDestroy() }
}
