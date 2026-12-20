package com.team1032.sehat5.ui.results

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.team1032.sehat5.core.model.Measurement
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
import com.team1032.sehat5.alerts.SendAlertDialog
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Brand

/** All six ICOPE capacities. */
private val shown = listOf(Capacity.MOBILITY, Capacity.COGNITION, Capacity.HEARING, Capacity.VISION, Capacity.MOOD, Capacity.VITALITY)

internal fun capName(c: Capacity) = when (c) {
    Capacity.MOBILITY -> R.string.cap_mobility
    Capacity.COGNITION -> R.string.cap_cognition
    Capacity.HEARING -> R.string.cap_hearing
    Capacity.VISION -> R.string.cap_vision
    Capacity.MOOD -> R.string.cap_mood
    Capacity.VITALITY -> R.string.cap_vitality
}

/** PRD §5.7: one tile per capacity with status, the change in plain words and the next step. */
@Composable
fun ResultsScreen(vm: ResultsViewModel, onBack: () -> Unit, onSendUpdate: (() -> Unit)? = null, viewer: Boolean = false) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    var preview by remember { mutableStateOf<String?>(null) }
    val asha = vm.mode == Mode.ASHA && !viewer
    val d = s.decision
    val shouldShare = d != null && (if (asha) d.ashaReferral else d.familyAlert)

    val title = stringResource(R.string.results_title)
    val summary = when {
        !s.loaded -> ""
        s.history.isEmpty() -> stringResource(if (viewer) R.string.results_none_v else R.string.results_none)
        // Never say "all fine" without evidence: no assessments means nothing was scored yet.
        s.assessments.none { it.status != Status.NOT_DONE } && !shouldShare ->
            stringResource(if (viewer) R.string.results_not_scored_v else R.string.results_not_scored)
        shouldShare && viewer -> stringResource(R.string.results_alert_viewer, vm.person.name)
        shouldShare -> stringResource(if (asha) R.string.results_refer else R.string.results_alert)
        s.assessments.any { it.status == Status.WATCH } -> stringResource(if (viewer) R.string.results_watch_v else R.string.results_watch)
        else -> stringResource(if (viewer) R.string.results_ok_v else R.string.results_ok)
    }
    ElderScreen(
        title = title,
        speak = if (s.loaded) "$title. $summary" else null,
        onBack = onBack,
        primary = if (shouldShare && !viewer) stringResource(if (asha) R.string.results_share_asha else R.string.results_share_family) to {
            preview = AlertComposer(ctx).compose(vm.person.name, d!!, asha, isDemo = vm.person.isDemo, medsReview = s.medsReview, medicines = s.medicineNames)
        } else null,
    ) {
        Para(summary)
        shown.forEach { cap -> Tile(cap, s.assessments.firstOrNull { it.capacity == cap }, s.history, viewer) }
        if (s.medsReview) com.team1032.sehat5.ui.meds.ReviewCard()
        s.medsWeek?.let { (taken, expected) -> Para(stringResource(R.string.meds_week, taken, expected)) }
        onSendUpdate?.let { BigButton(stringResource(R.string.link_send_update), it, outlined = true) }
        if (s.history.isNotEmpty()) com.team1032.sehat5.alerts.DoctorSheetButton(com.team1032.sehat5.ui.container(), vm.person.id)
        Para(stringResource(R.string.screening_disclaimer))
    }

    preview?.let { text ->
        SendAlertDialog(
            text = text,
            contact = s.contact,
            onSent = { vm.logShared(text, d!!); preview = null },
            onDismiss = { preview = null },
        )
    }
}

/**
 * Scoring's reasonKey is "<capacity>_<kind>" (Neerav, 12-18); the kind picks the plain-words line.
 * [v] = family member's phone: the "_v" lines speak about the elder ("their usual"), not to them.
 */
private fun reasonLine(reasonKey: String, v: Boolean): Int? = when (reasonKey.substringAfter('_')) {
    "ok" -> if (v) R.string.reason_ok_v else R.string.reason_ok
    "watch_change" -> if (v) R.string.reason_watch_change_v else R.string.reason_watch_change
    "watch_who" -> if (v) R.string.reason_watch_who_v else R.string.reason_watch_who
    "sustained_change" -> if (v) R.string.reason_sustained_change_v else R.string.reason_sustained_change
    "sustained_who" -> if (v) R.string.reason_sustained_who_v else R.string.reason_sustained_who
    "not_done" -> if (v) R.string.reason_not_done_v else R.string.reason_not_done
    "not_done_twice" -> if (v) R.string.reason_not_done_twice_v else R.string.reason_not_done_twice
    else -> null
}

@Composable
private fun Tile(cap: Capacity, a: CapacityAssessment?, history: List<Measurement>, v: Boolean) {
    val (label, color, statusLine) = when (a?.status) {
        Status.OK -> Triple(R.string.status_ok, Brand.Ok, if (v) R.string.status_ok_line_v else R.string.status_ok_line)
        Status.WATCH -> Triple(R.string.status_watch, Brand.Watch, if (v) R.string.status_watch_line_v else R.string.status_watch_line)
        Status.NEEDS_ATTENTION -> Triple(R.string.status_attention, Brand.Attention, if (v) R.string.status_attention_line_v else R.string.status_attention_line)
        Status.NOT_DONE -> Triple(R.string.status_not_done, Brand.Slate, if (v) R.string.status_not_done_line_v else R.string.status_not_done_line)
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
            Text(stringResource(a?.let { reasonLine(it.reasonKey, v) } ?: statusLine), style = MaterialTheme.typography.bodyLarge)
            TrendKind.of(cap)?.let { kind ->
                val points = trendPoints(history, kind.metric)
                if (points.size >= 2) TrendBlock(kind, points, a?.baseline, color, v)
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, color: Color) = Surface(color = color, contentColor = Brand.Snow, shape = RoundedCornerShape(12.dp)) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
}

/** "Your usual vs this time" and a small line of the last checks, with the usual level dashed. */
@Composable
private fun TrendBlock(kind: TrendKind, points: List<TrendPoint>, baseline: Double?, accent: Color, v: Boolean) {
    val latest = points.last().value
    if (kind.showNumber && baseline != null) {
        val unit = stringResource(if (kind == TrendKind.STANDING) R.string.unit_seconds else R.string.unit_words)
        Text(
            stringResource(if (v) R.string.trend_usual_vs_latest_v else R.string.trend_usual_vs_latest, formatValue(kind, baseline), formatValue(kind, latest), unit),
            style = MaterialTheme.typography.bodyLarge,
            color = Brand.Slate,
        )
    }
    val desc = stringResource(R.string.trend_desc, points.size)
    val base = Brand.Slate; val line = Brand.Steel
    Canvas(
        Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = desc },
    ) {
        val values = points.map { it.value } + listOfNotNull(baseline)
        val lo = values.min(); val hi = values.max()
        val span = (hi - lo).takeIf { it > 1e-6 } ?: 1.0
        val pad = 8.dp.toPx()
        fun x(i: Int) = pad + i * (size.width - 2 * pad) / (points.size - 1).coerceAtLeast(1)
        // Worse is always drawn lower, so a decline looks like a decline whatever the metric.
        fun y(v: Double): Float {
            val t = ((v - lo) / span).toFloat()
            return pad + (if (kind.higherIsWorse) t else 1f - t) * (size.height - 2 * pad)
        }
        baseline?.let {
            drawLine(base, Offset(pad, y(it)), Offset(size.width - pad, y(it)), strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }
        val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(p.value)) else lineTo(x(i), y(p.value)) } }
        drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEachIndexed { i, p -> drawCircle(line, 4.dp.toPx(), Offset(x(i), y(p.value))) }
        drawCircle(accent, 7.dp.toPx(), Offset(x(points.lastIndex), y(latest)))
    }
}
