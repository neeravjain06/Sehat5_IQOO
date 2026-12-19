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
import com.team1032.sehat5.ui.theme.Brand

/**
 * "Your data" (COMPLIANCE §1): what is kept, where, what is never kept, what the app may do, and who
 * sees it. Every number is read live from the phone, so the screen can't drift from the truth.
 */
@Composable
fun YourDataScreen(vm: YourDataViewModel, onExport: () -> Unit, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    val title = stringResource(R.string.data_title)
    val intro = stringResource(R.string.data_intro)
    ElderScreen(title = title, speak = "$title. $intro", onBack = onBack) {
        Para(intro)
        if (!s.loaded) return@ElderScreen

        Section(stringResource(R.string.data_kept_title)) {
            val c = s.counts
            Count(R.string.data_count_people, c.people)
            Count(R.string.data_count_checks, c.checks)
            Count(R.string.data_count_measurements, c.measurements)
            Count(R.string.data_count_medicines, c.medicines)
            Count(R.string.data_count_taps, c.medicineTaps)
            Count(R.string.data_count_contacts, c.contacts)
            Count(R.string.data_count_sent, c.messagesSent)
            Count(R.string.data_count_links, c.links)
            Line(stringResource(R.string.data_size, DataInventory.size(s.dbBytes)))
        }
        Section(stringResource(R.string.data_where_title)) { Line(stringResource(R.string.data_where_body)) }
        Section(stringResource(R.string.data_never_title)) { Line(stringResource(R.string.data_never_body)) }
        Section(stringResource(R.string.data_internet_title)) {
            Text(
                stringResource(if (s.internet) R.string.data_internet_yes else R.string.data_internet_no),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (s.internet) MaterialTheme.colorScheme.error else Brand.Steel,
            )
        }
        Section(stringResource(R.string.data_perms_title)) {
            s.permissions.forEach { p ->
                val state = stringResource(if (p.granted) R.string.data_perm_on else R.string.data_perm_off)
                Line("${p.reason?.let { stringResource(reasonText(it)) } ?: p.name.substringAfterLast('.')}: $state")
            }
        }
        Section(stringResource(R.string.data_who_title)) { Line(stringResource(R.string.data_who_body)) }
        BigButton(stringResource(R.string.settings_export), onExport, outlined = true)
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

@Composable
private fun Section(title: String, content: @Composable () -> Unit) = Surface(
    shape = RoundedCornerShape(20.dp), color = Brand.Glacier, border = BorderStroke(2.dp, Brand.GlacierDeep),
    modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Brand.Navy)
        content()
    }
}

@Composable
private fun Count(label: Int, n: Int) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    Text("$n", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun Line(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)
