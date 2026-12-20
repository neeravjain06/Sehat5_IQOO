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
import com.team1032.sehat5.ui.guide.GuideTarget
import com.team1032.sehat5.ui.guide.guideTarget
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderLink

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
        Text(stringResource(R.string.meds_who_sets), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        if (MedicineReview.needsReview(meds.size, person.medsCountBand)) ReviewCard()

        if (meds.isNotEmpty()) ElderCard {
            meds.forEachIndexed { i, m ->
                val labels = Slots.ALL.filter { m.slots and it != 0 }.map { stringResource(slotName(it)) }
                if (i > 0) androidx.compose.material3.HorizontalDivider(thickness = 2.dp, color = Sehat.colors.outline)
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
                        Text(labels.joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                    }
                    ElderLink(stringResource(R.string.meds_remove), { vm.remove(m.id) })
                }
            }
        }

        Text(stringResource(R.string.meds_add_title), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
        ElderTextField(name, { name = it }, stringResource(R.string.meds_name))
        Text(stringResource(R.string.meds_when), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
        SlotPicker(slots) { slots = it }
        BigButton(stringResource(R.string.meds_add), { vm.add(name, slots); name = ""; slots = 0 }, enabled = name.isNotBlank() && slots != 0)
        BigButton(stringResource(R.string.meds_scan_prescription), onScan, outlined = true)
        BigButton(stringResource(R.string.strip_check_title), onStrip, Modifier.guideTarget(GuideTarget.STRIP_DATE), outlined = true)
        BigButton(stringResource(R.string.meds_times), onTimes, Modifier.guideTarget(GuideTarget.REMINDER_TIMES), outlined = true)

        if (meds.isEmpty()) {
            Text(stringResource(R.string.meds_count_q), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MedicineReview.BANDS.forEach { b ->
                    ChoiceTile(stringResource(bandLabel(b)), person.medsCountBand == b, { vm.setBand(b) }, modifier = Modifier.weight(1f), chip = true)
                }
            }
        }
        Text(stringResource(R.string.meds_no_advice), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
    }
}

/** Morning / Noon / Evening / Night as two columns of toggle tiles; [slots] is the Slots bit mask. */
@Composable
internal fun SlotPicker(slots: Int, onChange: (Int) -> Unit) {
    Slots.ALL.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { s -> ChoiceTile(stringResource(slotName(s)), slots and s != 0, { onChange(slots xor s) }, modifier = Modifier.weight(1f), chip = true) }
        }
    }
}

private fun bandLabel(b: Int) = when (b) { 0 -> R.string.meds_band_0; 1 -> R.string.meds_band_1; 3 -> R.string.meds_band_3; else -> R.string.meds_band_5 }

@Composable
fun ReviewCard() = com.team1032.sehat5.ui.components.NoteBox(null, stringResource(R.string.meds_review))

/** DPDP: a separate notice before any medicine is entered (new data item, new purpose). */
@Composable
private fun MedsNotice(onAgree: () -> Unit, onBack: () -> Unit) {
    val title = stringResource(R.string.meds_notice_title)
    val body = stringResource(R.string.meds_notice_body)
    ElderScreen(title = title, speak = "$title. $body", onBack = onBack, scene = true, primary = stringResource(R.string.consent_agree) to onAgree) {
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        Text(stringResource(R.string.meds_no_advice), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
    }
}
