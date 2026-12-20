package com.team1032.sehat5.ui.meds

import androidx.compose.ui.unit.dp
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
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderRow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    val settings by c.settings.settings.collectAsState(initial = null)
    if (meds.isEmpty()) return
    val minutes = ReminderPlan.decode(settings?.slotTimes)
    val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    val c2 = Sehat.colors
    ElderCard {
        ElderRow(stringResource(R.string.meds_today), divider = false, bold = true)
        Slots.ALL.filter { s -> meds.any { it.slots and s != 0 } }.forEach { slot ->
            val inSlot = meds.filter { it.slots and slot != 0 }
            val taken = inSlot.all { m -> doses.any { it.medicineId == m.id && it.slot == slot && it.day == today } }
            val label = stringResource(slotName(slot))
            val at = minutes[slot]
            // A slot more than an hour away shows its time; marking opens an hour before (the reminder can still be used).
            val due = at == null || nowMin >= at - 60
            ElderRow(label) {
                when {
                    taken -> androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        com.team1032.sehat5.ui.components.TickIcon(ink = c2.ok)
                        Text(stringResource(R.string.meds_taken), style = MaterialTheme.typography.titleLarge, color = c2.ok)
                    }
                    due -> {
                        val desc = stringResource(R.string.meds_slot_mark, label)
                        BigButton(stringResource(R.string.meds_mark), { c.scope.launch { c.reminders.markTaken(personId, slot, today) } },
                            Modifier.semantics { contentDescription = desc }, outlined = true, fill = false)
                    }
                    else -> Text(clock(at), style = MaterialTheme.typography.bodyLarge, color = c2.muted)
                }
            }
        }
    }
}

/** "9:00 PM" / "21:00" in the phone's clock format. */
@Composable
internal fun clock(minuteOfDay: Int?): String {
    val m = minuteOfDay ?: return ""
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val cal = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, m / 60); set(java.util.Calendar.MINUTE, m % 60) }
    return android.text.format.DateFormat.getTimeFormat(ctx).format(cal.time)
}
