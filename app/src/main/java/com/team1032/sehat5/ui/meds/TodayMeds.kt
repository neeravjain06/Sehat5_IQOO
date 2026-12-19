package com.team1032.sehat5.ui.meds

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.meds.ReminderPlan
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Home: today's medicine slots, tap to mark taken (for those who don't use the notification). */
@Composable
fun TodayMeds(c: AppContainer, personId: Long) {
    val meds by remember(personId) { c.health.observeMedicines(personId) }.collectAsState(initial = emptyList())
    // Home can stay open past midnight: yesterday's "taken" must not carry over to today.
    var today by remember { mutableIntStateOf(ReminderPlan.dayKey(System.currentTimeMillis())) }
    LifecycleResumeEffect(Unit) { today = ReminderPlan.dayKey(System.currentTimeMillis()); onPauseOrDispose { } }
    LaunchedEffect(Unit) { while (true) { delay(20_000); today = ReminderPlan.dayKey(System.currentTimeMillis()) } }
    val doses by remember(personId, today) { c.health.observeDoses(personId, today) }.collectAsState(initial = emptyList())
    if (meds.isEmpty()) return
    Text(stringResource(R.string.meds_today), style = MaterialTheme.typography.titleLarge, color = Brand.Steel)
    Slots.ALL.filter { s -> meds.any { it.slots and s != 0 } }.forEach { slot ->
        val inSlot = meds.filter { it.slots and slot != 0 }
        val taken = inSlot.all { m -> doses.any { it.medicineId == m.id && it.slot == slot && it.day == today } }
        val label = stringResource(slotName(slot))
        if (taken) Text(stringResource(R.string.meds_slot_taken, label), style = MaterialTheme.typography.titleMedium, color = Brand.Ok)
        else BigButton(stringResource(R.string.meds_slot_mark, label), { c.scope.launch { c.reminders.markTaken(personId, slot, today) } }, outlined = true)
    }
}
