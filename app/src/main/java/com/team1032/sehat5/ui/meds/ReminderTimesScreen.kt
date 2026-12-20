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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.RoundStepButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import com.team1032.sehat5.ui.theme.Sehat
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
        val toggle = {
            val needAsk = !settings.remindersOn && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needAsk) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else save(on = !settings.remindersOn)
        }
        ElderCard {
            // The whole 72dp row is the switch, so the target is never the small 32dp thumb.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp)
                    .toggleable(settings.remindersOn, role = androidx.compose.ui.semantics.Role.Switch) { toggle() }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.reminders_label), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
                androidx.compose.material3.Switch(
                    checked = settings.remindersOn, onCheckedChange = null,
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedTrackColor = Sehat.colors.accent, checkedThumbColor = Color.White, checkedBorderColor = Sehat.colors.accent,
                        uncheckedTrackColor = Sehat.colors.chip, uncheckedThumbColor = Sehat.colors.muted, uncheckedBorderColor = Sehat.colors.outline,
                    ),
                )
            }
        }
        ElderCard {
            Slots.ALL.forEachIndexed { i, slot ->
                val m = minutes.getValue(slot)
                if (i > 0) androidx.compose.material3.HorizontalDivider(thickness = 2.dp, color = Sehat.colors.outline)
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text(stringResource(slotName(slot)), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        RoundStepButton("−", stringResource(R.string.time_earlier)) { save(m = minutes + (slot to (m - 15).coerceAtLeast(0))) }
                        Text(clock(m), style = MaterialTheme.typography.titleLarge)
                        RoundStepButton("+", stringResource(R.string.time_later)) { save(m = minutes + (slot to (m + 15).coerceAtMost(23 * 60 + 45))) }
                    }
                }
            }
        }
        Text(stringResource(R.string.reminders_note), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
    }
}
