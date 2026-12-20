package com.team1032.sehat5.ui.meds

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.voice.Grammars
import com.team1032.sehat5.meds.Reminders
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What the elder sees when a reminder is tapped: the medicine names, spoken, one giant "ले ली",
 * and voice "हां" / "जी" works too. "बाद में" snoozes 15 minutes. Nothing to set up here.
 */
@Composable
fun MedicineTimeScreen(c: AppContainer, personId: Long, personName: String, slot: Int, day: Int, onDone: () -> Unit) {
    var meds by remember { mutableStateOf<List<MedicineEntity>>(emptyList()) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val speaker = LocalSpeaker.current
    val slotName = stringResource(Reminders.slotLabel(slot))
    val names = meds.joinToString(", ") { it.name }
    val prompt = stringResource(R.string.medtime_prompt, personName, slotName, names)
    val thanks = stringResource(R.string.medtime_thanks)
    fun taken() {
        if (done) return
        done = true
        c.scope.launch { c.reminders.markTaken(personId, slot, day) }  // saved even if they leave at once
        scope.launch { speaker?.sayAndWait(thanks); onDone() }
    }
    LaunchedEffect(Unit) {
        meds = c.reminders.dueIn(personId, slot)
        if (meds.isEmpty()) onDone()  // removed since the reminder rang: nothing to show
    }
    LaunchedEffect(names) {
        if (names.isEmpty()) return@LaunchedEffect
        speaker?.sayAndWait(prompt)
        repeat(2) {
            if (Grammars.yesNo(c.asr.listen(Grammars.YES_NO, 6000).text) == true) { taken(); return@LaunchedEffect }
            delay(300)
        }
    }
    ElderScreen(
        title = stringResource(R.string.medtime_title, slotName),
        speak = null,
        onBack = onDone,
        primary = stringResource(R.string.reminder_taken) to { taken() },
        secondary = stringResource(R.string.medtime_later) to { c.reminders.snooze(slot, day); onDone() },
    ) {
        meds.forEach { m ->
            Text(m.name, style = MaterialTheme.typography.headlineLarge, color = Sehat.colors.heading, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }
        if (done) Text(thanks, style = MaterialTheme.typography.headlineLarge, color = Sehat.colors.heading)
    }
}
