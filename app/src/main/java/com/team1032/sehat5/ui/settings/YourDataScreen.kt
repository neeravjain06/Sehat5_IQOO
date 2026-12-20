package com.team1032.sehat5.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.DataInventory
import com.team1032.sehat5.core.data.PermissionReason
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.Card
import com.team1032.sehat5.ui.components.ElderCard
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment

/**
 * "Your data" (COMPLIANCE §1): what is kept, where, what is never kept, what the app may do, and who
 * sees it. Every number is read live from the phone, so the screen can't drift from the truth.
 */
@Composable
fun YourDataScreen(vm: YourDataViewModel, onExport: () -> Unit, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    val title = stringResource(R.string.data_title)
    val intro = stringResource(R.string.data_intro)
    ElderScreen(title = title, speak = "$title. $intro", onBack = onBack, subtitle = intro, primary = stringResource(R.string.settings_export) to onExport) {
        if (!s.loaded) return@ElderScreen
        val c = Sehat.colors
        // The one number that matters most: how much the internet was used (never, in this app).
        Surface(Modifier.fillMaxWidth(), shape = Card, color = if (s.internet) c.stop else c.panel, contentColor = c.onPanel) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.data_internet_title), style = MaterialTheme.typography.bodyLarge, color = c.onPanelMuted)
                Text(stringResource(if (s.internet) R.string.data_internet_yes else R.string.data_internet_no), style = MaterialTheme.typography.titleLarge)
            }
        }
        Section(stringResource(R.string.data_kept_title)) {
            val k = s.counts
            Count(R.string.data_count_people, k.people, first = true)
            Count(R.string.data_count_checks, k.checks)
            Count(R.string.data_count_measurements, k.measurements)
            Count(R.string.data_count_medicines, k.medicines)
            Count(R.string.data_count_taps, k.medicineTaps)
            Count(R.string.data_count_contacts, k.contacts)
            Count(R.string.data_count_sent, k.messagesSent)
            Count(R.string.data_count_links, k.links)
            Text(stringResource(R.string.data_size, DataInventory.size(s.dbBytes)), style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
        Section(stringResource(R.string.data_where_title)) { Line(stringResource(R.string.data_where_body)) }
        Section(stringResource(R.string.data_never_title)) { Line(stringResource(R.string.data_never_body)) }
        Section(stringResource(R.string.data_perms_title)) {
            s.permissions.forEachIndexed { i, p ->
                val state = stringResource(if (p.granted) R.string.data_perm_on else R.string.data_perm_off)
                Pair(p.reason?.let { stringResource(reasonText(it)) } ?: p.name.substringAfterLast('.'), state).let { (label, v) ->
                    KeyValue(label, v, first = i == 0)
                }
            }
        }
        Text(stringResource(R.string.data_who_title), style = MaterialTheme.typography.titleLarge, color = c.heading)
        Text(stringResource(R.string.data_who_body), style = MaterialTheme.typography.bodyLarge, color = c.muted)
    }
}

private fun reasonText(r: PermissionReason) = when (r) {
    PermissionReason.CAMERA -> R.string.data_perm_camera
    PermissionReason.MIC -> R.string.data_perm_mic
    PermissionReason.VIBRATE -> R.string.data_perm_vibrate
    PermissionReason.SENSORS -> R.string.data_perm_sensors
    PermissionReason.NOTIFY -> R.string.data_perm_notify
    PermissionReason.BOOT -> R.string.data_perm_boot
}

/** Heading above a card (the card holds the rows). */
@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
    ElderCard(content = content)
}

@Composable
private fun Count(label: Int, n: Int, first: Boolean = false) = KeyValue(stringResource(label), "$n", first)

@Composable
private fun KeyValue(label: String, value: String, first: Boolean = false) {
    if (!first) HorizontalDivider(thickness = 2.dp, color = Sehat.colors.outline)
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
    }
}

@Composable
private fun Line(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
