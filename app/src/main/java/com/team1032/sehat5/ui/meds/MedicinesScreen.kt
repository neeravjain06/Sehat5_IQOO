package com.team1032.sehat5.ui.meds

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.meds.MedicineReview
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Brand

fun slotName(slot: Int) = when (slot) {
    Slots.MORNING -> R.string.slot_morning
    Slots.NOON -> R.string.slot_noon
    Slots.EVENING -> R.string.slot_evening
    else -> R.string.slot_night
}

@Composable
fun MedicinesScreen(vm: MedsViewModel, onBack: () -> Unit, onScan: () -> Unit, onStrip: () -> Unit, onTimes: () -> Unit) {
    val p by vm.person.collectAsState()
    val meds by vm.medicines.collectAsState()
    val person = p ?: return
    if (person.medsConsentAt == null) {
        MedsNotice(onAgree = vm::agree, onBack = onBack)
        return
    }
    var name by remember { mutableStateOf("") }
    var slots by remember { mutableIntStateOf(0) }
    val title = stringResource(R.string.meds_title)
    ElderScreen(title = title, speak = title, onBack = onBack) {
        Para(stringResource(R.string.meds_who_sets))
        if (MedicineReview.needsReview(meds.size, person.medsCountBand)) ReviewCard()

        meds.forEach { m ->
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Glacier, border = BorderStroke(2.dp, Brand.GlacierDeep), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleLarge)
                        val labels = Slots.ALL.filter { m.slots and it != 0 }.map { stringResource(slotName(it)) }
                        Text(labels.joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = Brand.Slate)
                    }
                    BigButton(stringResource(R.string.meds_remove), { vm.remove(m.id) }, outlined = true, compact = true, modifier = Modifier.weight(0.6f))
                }
            }
        }

        Text(stringResource(R.string.meds_add_title), style = MaterialTheme.typography.titleLarge, color = Brand.Steel)
        ElderTextField(name, { name = it }, stringResource(R.string.meds_name))
        Text(stringResource(R.string.meds_when), style = MaterialTheme.typography.titleMedium)
        Slots.ALL.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { s ->
                    Column(Modifier.weight(1f)) { ChoiceTile(stringResource(slotName(s)), slots and s != 0, { slots = slots xor s }) }
                }
            }
        }
        BigButton(stringResource(R.string.meds_add), { vm.add(name, slots); name = ""; slots = 0 }, enabled = name.isNotBlank() && slots != 0)
        BigButton(stringResource(R.string.meds_scan_prescription), onScan, outlined = true)
        BigButton(stringResource(R.string.strip_check_title), onStrip, outlined = true)
        BigButton(stringResource(R.string.meds_times), onTimes, outlined = true)

        if (meds.isEmpty()) {
            Text(stringResource(R.string.meds_count_q), style = MaterialTheme.typography.titleMedium)
            MedicineReview.BANDS.forEach { b ->
                ChoiceTile(stringResource(bandLabel(b)), person.medsCountBand == b, { vm.setBand(b) })
            }
        }
        Para(stringResource(R.string.meds_no_advice))
    }
}

private fun bandLabel(b: Int) = when (b) { 0 -> R.string.meds_band_0; 1 -> R.string.meds_band_1; 3 -> R.string.meds_band_3; else -> R.string.meds_band_5 }

@Composable
fun ReviewCard() = Surface(color = Brand.Lemon, contentColor = Brand.Navy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
    Text(stringResource(R.string.meds_review), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
}

/** DPDP: a separate notice before any medicine is entered (new data item, new purpose). */
@Composable
private fun MedsNotice(onAgree: () -> Unit, onBack: () -> Unit) {
    val title = stringResource(R.string.meds_notice_title)
    val body = stringResource(R.string.meds_notice_body)
    ElderScreen(title = title, speak = "$title. $body", onBack = onBack, primary = stringResource(R.string.consent_agree) to onAgree) {
        Para(body)
    }
}
