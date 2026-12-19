package com.team1032.sehat5.ui.asha

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.alerts.AlertComposer
import com.team1032.sehat5.alerts.SendAlertDialog
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.results.capName
import com.team1032.sehat5.ui.theme.Brand

@Composable
fun ReferralScreen(vm: ReferralViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    val res = LocalResources.current
    var preview by remember { mutableStateOf<Pair<Referral, String>?>(null) }
    val title = stringResource(R.string.referral_title)
    val toSend = s.rows.count { it.sentAt == null && it.doneAt == null }
    val summary = when {
        s.rows.isEmpty() -> stringResource(R.string.referral_none)
        toSend == 0 -> stringResource(R.string.referral_all_sent)
        else -> pluralStringResource(R.plurals.referral_count, toSend, toSend)
    }

    ElderScreen(title = title, speak = if (s.loaded) "$title. $summary" else null, onBack = onBack) {
        if (s.loaded) ImpactCard(s)
        Para(summary)
        s.rows.forEach { r ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Brand.Glacier,
                border = BorderStroke(3.dp, if (r.sentAt == null && r.doneAt == null) Brand.Attention else Brand.Ok),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.referral_person, r.person.name, r.person.age), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.referral_flagged, r.decision.capacities.joinToString(", ") { res.getString(capName(it)) }),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        stringResource(R.string.referral_last_check, ago(r.lastCheckAt)),
                        style = MaterialTheme.typography.bodyLarge, color = Brand.Slate,
                    )
                    when {
                        r.doneAt != null -> Text(stringResource(R.string.referral_done_at, ago(r.doneAt)),
                            style = MaterialTheme.typography.titleMedium, color = Brand.Ok)
                        r.sentAt != null -> Text(stringResource(R.string.referral_sent, ago(r.sentAt)),
                            style = MaterialTheme.typography.titleMedium, color = Brand.Ok)
                        else -> BigButton(stringResource(R.string.results_share_asha), {
                            preview = r to AlertComposer(ctx).compose(r.person.name, r.decision, asha = true, isDemo = r.person.isDemo,
                                medsReview = r.medsReview, medicines = r.medicines)
                        })
                    }
                    com.team1032.sehat5.alerts.DoctorSheetButton(com.team1032.sehat5.ui.container(), r.person.id, compact = true)
                    if (r.doneAt == null) BigButton(stringResource(R.string.referral_mark_done), { vm.markDone(r) }, outlined = true, compact = true)
                }
            }
        }
        Para(stringResource(R.string.screening_disclaimer))
    }

    preview?.let { (r, text) ->
        SendAlertDialog(
            text = text,
            contact = r.contact,
            onSent = { vm.logSent(r, text); preview = null },
            onDismiss = { preview = null },
        )
    }
}

/** This phone's own numbers, last 30 days next to all time. Demo people are never counted. */
@Composable
private fun ImpactCard(s: ReferralState) = Surface(
    shape = RoundedCornerShape(20.dp), color = Brand.Snow, border = BorderStroke(2.dp, Brand.GlacierDeep),
    modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.impact_title), style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
        ImpactRow("", stringResource(R.string.impact_30d), stringResource(R.string.impact_all), header = true)
        ImpactRow(stringResource(R.string.impact_elders), "${s.last30.eldersScreened}", "${s.allTime.eldersScreened}")
        ImpactRow(stringResource(R.string.impact_checks), "${s.last30.checks}", "${s.allTime.checks}")
        ImpactRow(stringResource(R.string.impact_minutes), minutes(s.last30.medianMinutes), minutes(s.allTime.medianMinutes))
        ImpactRow(stringResource(R.string.impact_referred), "${s.last30.referralsSent}", "${s.allTime.referralsSent}")
        ImpactRow(stringResource(R.string.impact_saw_doctor), "${s.last30.sawDoctor}", "${s.allTime.sawDoctor}")
        if (s.anyDemo) Text(stringResource(R.string.impact_demo_note), style = MaterialTheme.typography.bodyMedium, color = Brand.Slate)
    }
}

@Composable
private fun ImpactRow(label: String, a: String, b: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyLarge
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = style, modifier = Modifier.weight(1f))
        Text(a, style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(96.dp))
        Text(b, style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(96.dp))
    }
}

private fun minutes(m: Double?) = m?.let { String.format(java.util.Locale.getDefault(), "%.1f", it) } ?: "–"

/** "just now" under a minute, otherwise "7 hours ago" in the app's language. */
@Composable
private fun ago(t: Long): String =
    if (System.currentTimeMillis() - t < DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.just_now)
    else DateUtils.getRelativeTimeSpanString(t).toString()
