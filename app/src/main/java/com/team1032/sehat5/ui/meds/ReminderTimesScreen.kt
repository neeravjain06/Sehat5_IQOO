package com.team1032.sehat5.ui.meds

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.meds.ReminderPlan
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import kotlinx.coroutines.launch

/** Family sets reminder times with −/+ buttons (no typing). Asks for notification permission when switched on. */
@Composable
fun ReminderTimesScreen(c: AppContainer, onBack: () -> Unit) {
    val s by c.settings.settings.collectAsState(initial = null)
    val settings = s ?: return
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val minutes = ReminderPlan.decode(settings.slotTimes)
    fun save(on: Boolean = settings.remindersOn, m: Map<Int, Int> = minutes) = scope.launch {
        c.settings.update { it.copy(remindersOn = on, slotTimes = ReminderPlan.encode(m)) }
        c.reminders.reschedule()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { save(on = true) }
    val title = stringResource(R.string.meds_times)
    ElderScreen(title = title, speak = title, onBack = onBack) {
        Para(stringResource(if (settings.remindersOn) R.string.reminders_on else R.string.reminders_off))
        BigButton(stringResource(if (settings.remindersOn) R.string.reminders_turn_off else R.string.reminders_turn_on), {
            val needAsk = !settings.remindersOn && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needAsk) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else save(on = !settings.remindersOn)
        })
        Slots.ALL.forEach { slot ->
            val m = minutes.getValue(slot)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${stringResource(slotName(slot))}  %02d:%02d".format(m / 60, m % 60), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1.6f))
                BigButton("−15", { save(m = minutes + (slot to (m - 15).coerceAtLeast(0))) }, outlined = true, compact = true, modifier = Modifier.weight(1f))
                BigButton("+15", { save(m = minutes + (slot to (m + 15).coerceAtMost(23 * 60 + 45))) }, outlined = true, compact = true, modifier = Modifier.weight(1f))
            }
        }
        Para(stringResource(R.string.reminders_note))
    }
}
