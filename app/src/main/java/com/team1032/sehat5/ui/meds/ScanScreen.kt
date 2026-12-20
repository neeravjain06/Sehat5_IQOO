package com.team1032.sehat5.ui.meds

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.Badge
import com.team1032.sehat5.ui.components.CheckRow
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para

/**
 * Experimental, for the family or ASHA: read a printed prescription, tick the medicine names, pick the
 * times, add. Lines that are only numbers/dates are hidden. The image is never stored.
 */
@Composable
fun ScanScreen(onAdd: (names: List<String>, slots: Int) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    var live by remember { mutableStateOf<List<String>>(emptyList()) }
    var frozen by remember { mutableStateOf<List<String>?>(null) }
    var ticked by remember { mutableStateOf(setOf<String>()) }
    var slots by remember { mutableIntStateOf(0) }
    val title = stringResource(R.string.meds_scan_prescription)
    ElderScreen(
        title = title, speak = null, onBack = onBack,
        primary = if (frozen == null) stringResource(R.string.scan_read) to { frozen = live.filter { l -> l.count { it.isLetter() } >= 3 }.distinct() }
        else stringResource(R.string.meds_add) to { onAdd(ticked.toList(), slots) },
        primaryEnabled = if (frozen == null) live.isNotEmpty() else ticked.isNotEmpty() && slots != 0,
        secondary = frozen?.let { stringResource(R.string.strip_again) to { frozen = null; ticked = emptySet() } },
    ) {
        Badge(stringResource(R.string.experimental), Sehat.colors.panel, Sehat.colors.onPanel)
        Text(stringResource(R.string.scan_note), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        val lines = frozen
        if (lines == null) {
            if (granted) TextCamera(onText = { live = it })
            Text(stringResource(R.string.scan_seen, live.size), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        } else {
            Text(stringResource(R.string.scan_tick), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
            ElderCard {
                lines.forEachIndexed { i, l -> CheckRow(l, l in ticked, divider = i > 0) { on -> ticked = if (on) ticked + l else ticked - l } }
            }
            Text(stringResource(R.string.meds_when), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
            SlotPicker(slots) { slots = it }
        }
    }
}
