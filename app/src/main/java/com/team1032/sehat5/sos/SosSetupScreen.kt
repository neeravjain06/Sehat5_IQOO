package com.team1032.sehat5.sos

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.components.TickBox
import com.team1032.sehat5.ui.theme.Sehat
import kotlinx.coroutines.launch

private enum class Step { NOTICE, NUMBERS, READY }

/**
 * SOS setup, usually done by the family: its own notice and unticked box (COMPLIANCE §1, because SOS is the
 * one message Sehat5 sends by itself), then the numbers, then the two permissions. [on]: already set up.
 */
@Composable
fun SosSetupScreen(sos: Sos, person: PersonEntity, on: Boolean, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(if (on) Step.READY else Step.NOTICE) }
    var agreed by remember { mutableStateOf(false) }
    val names = remember { List(SosPlan.MAX_CONTACTS) { mutableStateOf("") } }
    val phones = remember { List(SosPlan.MAX_CONTACTS) { mutableStateOf("") } }
    LaunchedEffect(person.id) {
        sos.suggested(person).forEachIndexed { i, c -> names[i].value = c.name; phones[i].value = c.phone }
    }
    when (step) {
        Step.NOTICE -> {
            val title = stringResource(R.string.sos_setup_title)
            val body = stringResource(R.string.sos_notice_body)
            val limits = stringResource(R.string.sos_notice_limits)
            ElderScreen(
                title = title, speak = "$title. $body $limits", onBack = onDone,
                primary = stringResource(R.string.next) to { step = Step.NUMBERS }, primaryEnabled = agreed,
            ) {
                Para(body)
                Para(limits)
                AgreeCard(agreed) { agreed = it }
            }
        }
        Step.NUMBERS -> {
            val back = { step = if (on) Step.READY else Step.NOTICE }
            BackHandler(onBack = back)
            val title = stringResource(R.string.sos_numbers_title)
            val body = stringResource(R.string.sos_numbers_body)
            // A half-typed number, or a name with no number, must not be dropped without a word.
            val typed = names.zip(phones) { n, p -> n.value to p.value }.filter { (n, p) -> n.isNotBlank() || p.isNotBlank() }
            val ok = typed.isNotEmpty() && typed.all { (_, p) -> SosPlan.cleanNumber(p) != null }
            ElderScreen(
                title = title, speak = "$title. $body", onBack = back,
                primary = stringResource(R.string.contact_save) to {
                    scope.launch {
                        sos.enable(person, names.zip(phones) { n, p -> SosContact(n.value, p.value) })
                        step = Step.READY
                    }
                },
                primaryEnabled = ok,
            ) {
                Para(body)
                repeat(SosPlan.MAX_CONTACTS) { i ->
                    Text(stringResource(if (i == 0) R.string.sos_first else R.string.sos_second), style = MaterialTheme.typography.titleLarge)
                    ElderTextField(names[i].value, { names[i].value = it }, stringResource(R.string.ob_contact_name))
                    ElderTextField(phones[i].value, { v -> phones[i].value = v.filter { it.isDigit() || it == '+' || it == ' ' }.take(18) }, stringResource(R.string.ob_contact_phone), KeyboardType.Phone)
                }
            }
        }
        Step.READY -> Ready(sos, onEdit = { step = Step.NUMBERS }, onOff = { scope.launch { sos.disable(person.id); onDone() } }, onDone = onDone)
    }
}

/** Says plainly whether SOS works by itself on this phone, or needs one more tap. */
@Composable
private fun Ready(sos: Sos, onEdit: () -> Unit, onOff: () -> Unit, onDone: () -> Unit) {
    var asked by remember { mutableIntStateOf(0) }  // bumps after the permission dialog, to read the result
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked++ }
    val auto = remember(asked) { sos.phone.canSms && sos.phone.canCall }
    val phone = sos.phone.telephony
    val title = stringResource(R.string.sos_ready_title)
    val body = stringResource(
        when {
            !phone -> R.string.sos_ready_no_phone
            auto -> R.string.sos_ready_auto
            asked > 0 -> R.string.sos_ready_refused
            else -> R.string.sos_ready_ask
        },
    )
    val done = stringResource(R.string.done) to onDone
    BackHandler(onBack = onDone)
    ElderScreen(
        title = title, speak = "$title. $body", onBack = onDone,
        primary = if (phone && !auto) stringResource(R.string.sos_allow) to { ask.launch(arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.CALL_PHONE)) } else done,
        secondary = if (phone && !auto) done else null,
    ) {
        Para(body)
        if (sos.phone.noDefaultSim) Para(stringResource(R.string.sos_pick_sim))
        BigButton(stringResource(R.string.sos_change_numbers), onEdit, outlined = true)
        BigButton(stringResource(R.string.sos_turn_off), onOff, outlined = true)
    }
}

/** Separate, unticked agreement (COMPLIANCE §1), drawn like the consent screen's opt-in: a card with a round tick box. */
@Composable
private fun AgreeCard(on: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Sehat.colors
    Surface(
        shape = RoundedCornerShape(24.dp), color = c.surface, contentColor = c.heading, border = BorderStroke(2.dp, c.outline),
        modifier = Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox, onValueChange = onToggle),
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TickBox(on)
            Text(stringResource(R.string.sos_agree), style = MaterialTheme.typography.titleLarge)
        }
    }
}
