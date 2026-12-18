package com.team1032.sehat5.ui.asha

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.alerts.AlertComposer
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
    val toSend = s.rows.count { it.sentAt == null }
    val summary = when {
        s.rows.isEmpty() -> stringResource(R.string.referral_none)
        toSend == 0 -> stringResource(R.string.referral_all_sent)
        else -> pluralStringResource(R.plurals.referral_count, toSend, toSend)
    }

    ElderScreen(title = title, speak = if (s.loaded) "$title. $summary" else null, onBack = onBack) {
        Para(summary)
        s.rows.forEach { r ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Brand.Glacier,
                border = BorderStroke(3.dp, if (r.sentAt == null) Brand.Attention else Brand.Ok),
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
                    if (r.sentAt != null) {
                        Text(stringResource(R.string.referral_sent, ago(r.sentAt)),
                            style = MaterialTheme.typography.titleMedium, color = Brand.Ok)
                    } else {
                        BigButton(stringResource(R.string.results_share_asha), {
                            preview = r to AlertComposer(ctx).compose(r.person.name, r.decision, asha = true, isDemo = r.person.isDemo)
                        })
                    }
                }
            }
        }
        Para(stringResource(R.string.screening_disclaimer))
    }

    preview?.let { (r, text) ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(stringResource(R.string.results_preview_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton({
                    ctx.startActivity(AlertComposer(ctx).shareIntent(text))
                    vm.logSent(r, text)
                    preview = null
                }) { Text(stringResource(R.string.results_send), style = MaterialTheme.typography.titleMedium) }
            },
            dismissButton = { TextButton({ preview = null }) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) } },
        )
    }
}

/** "just now" under a minute, otherwise "7 hours ago" in the app's language. */
@Composable
private fun ago(t: Long): String =
    if (System.currentTimeMillis() - t < DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.just_now)
    else DateUtils.getRelativeTimeSpanString(t).toString()
