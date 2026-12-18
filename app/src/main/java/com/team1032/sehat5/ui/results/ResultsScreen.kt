package com.team1032.sehat5.ui.results

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.alerts.AlertComposer
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Brand

/** The capacities shown in Round 2 (vision is P1 and appears only once it has data). */
private val shown = listOf(Capacity.MOBILITY, Capacity.COGNITION, Capacity.HEARING, Capacity.MOOD, Capacity.VITALITY)

private fun capName(c: Capacity) = when (c) {
    Capacity.MOBILITY -> R.string.cap_mobility
    Capacity.COGNITION -> R.string.cap_cognition
    Capacity.HEARING -> R.string.cap_hearing
    Capacity.VISION -> R.string.cap_vision
    Capacity.MOOD -> R.string.cap_mood
    Capacity.VITALITY -> R.string.cap_vitality
}

/** PRD §5.7: one tile per capacity with status, the change in plain words and the next step. */
@Composable
fun ResultsScreen(vm: ResultsViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    var preview by remember { mutableStateOf<String?>(null) }
    val asha = vm.mode == Mode.ASHA
    val d = s.decision
    val shouldShare = d != null && (if (asha) d.ashaReferral else d.familyAlert)

    val title = stringResource(R.string.results_title)
    val summary = when {
        !s.loaded -> ""
        s.history.isEmpty() -> stringResource(R.string.results_none)
        // Never say "all fine" without evidence: no assessments means nothing was scored yet.
        s.assessments.none { it.status != Status.NOT_DONE } && !shouldShare -> stringResource(R.string.results_not_scored)
        shouldShare -> stringResource(if (asha) R.string.results_refer else R.string.results_alert)
        s.assessments.any { it.status == Status.WATCH } -> stringResource(R.string.results_watch)
        else -> stringResource(R.string.results_ok)
    }
    ElderScreen(
        title = title,
        speak = if (s.loaded) "$title. $summary" else null,
        onBack = onBack,
        primary = if (shouldShare) stringResource(if (asha) R.string.results_share_asha else R.string.results_share_family) to {
            preview = AlertComposer(ctx).compose(vm.person.name, d!!, asha, isDemo = vm.person.isDemo)
        } else null,
    ) {
        Para(summary)
        shown.forEach { cap -> Tile(cap, s.assessments.firstOrNull { it.capacity == cap }) }
        Para(stringResource(R.string.screening_disclaimer))
    }

    preview?.let { text ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(stringResource(R.string.results_preview_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton({
                    ctx.startActivity(AlertComposer(ctx).shareIntent(text))
                    vm.logShared(text, d!!)
                    preview = null
                }) { Text(stringResource(R.string.results_send), style = MaterialTheme.typography.titleMedium) }
            },
            dismissButton = { TextButton({ preview = null }) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) } },
        )
    }
}

/** Scoring's reasonKey is "<capacity>_<kind>" (Neerav, 12-18); the kind picks the plain-words line. */
private fun reasonLine(reasonKey: String): Int? = when (reasonKey.substringAfter('_')) {
    "ok" -> R.string.reason_ok
    "watch_change" -> R.string.reason_watch_change
    "watch_who" -> R.string.reason_watch_who
    "sustained_change" -> R.string.reason_sustained_change
    "sustained_who" -> R.string.reason_sustained_who
    "not_done" -> R.string.reason_not_done
    "not_done_twice" -> R.string.reason_not_done_twice
    else -> null
}

@Composable
private fun Tile(cap: Capacity, a: CapacityAssessment?) {
    val (label, color, statusLine) = when (a?.status) {
        Status.OK -> Triple(R.string.status_ok, Brand.Ok, R.string.status_ok_line)
        Status.WATCH -> Triple(R.string.status_watch, Brand.Watch, R.string.status_watch_line)
        Status.NEEDS_ATTENTION -> Triple(R.string.status_attention, Brand.Attention, R.string.status_attention_line)
        Status.NOT_DONE -> Triple(R.string.status_not_done, Brand.Slate, R.string.status_not_done_line)
        null -> Triple(R.string.status_none, Brand.Slate, R.string.status_none_line)
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Brand.Glacier,
        border = BorderStroke(3.dp, color),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(capName(cap)), style = MaterialTheme.typography.titleLarge)
                StatusChip(stringResource(label), color)
            }
            Text(stringResource(a?.let { reasonLine(it.reasonKey) } ?: statusLine), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun StatusChip(text: String, color: Color) = Surface(color = color, contentColor = Brand.Snow, shape = RoundedCornerShape(12.dp)) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
}
