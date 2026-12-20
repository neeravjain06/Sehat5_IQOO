package com.team1032.sehat5.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.theme.Sehat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Profile, optional height and weight, chair height, alert contact. Typing is fine here; never in the check. */
@Composable
fun ProfileSteps(s: ObState, vm: OnboardingViewModel, onFinished: () -> Unit) {
    when (s.step) {
        ObStep.PROFILE -> ElderScreen(
            title = stringResource(R.string.ob_profile_title),
            step = setupStep(s.step),
            onBack = vm::back,
            primary = stringResource(R.string.next) to { vm.go(ObStep.BODY) },
            primaryEnabled = s.profileValid,
        ) {
            ElderTextField(s.name, { v -> vm.edit { it.copy(name = v) } }, stringResource(R.string.ob_name))
            ElderTextField(s.age, { v -> vm.edit { it.copy(age = v.filter(Char::isDigit).take(3)) } }, stringResource(R.string.ob_age), KeyboardType.Number)
            Text(stringResource(R.string.ob_sex), style = MaterialTheme.typography.labelLarge, color = Sehat.colors.heading)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("F" to R.string.ob_sex_f, "M" to R.string.ob_sex_m, "O" to R.string.ob_sex_o).forEach { (code, label) ->
                    ChoiceTile(stringResource(label), s.sex == code, { vm.edit { it.copy(sex = code) } }, modifier = Modifier.weight(1f), chip = true)
                }
            }
        }
        ObStep.BODY -> {
            val title = stringResource(R.string.ob_body_title)
            val body = stringResource(R.string.ob_body_body)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                subtitle = body,
                step = setupStep(s.step),
                onBack = vm::back,
                primary = stringResource(R.string.next) to { vm.go(ObStep.CHAIR) },
                secondary = stringResource(R.string.dont_know) to {
                    vm.edit { it.copy(heightCm = "", weightKg = "") }; vm.go(ObStep.CHAIR)
                },
            ) {
                ElderTextField(s.heightCm, { v -> vm.edit { it.copy(heightCm = v.filter(Char::isDigit).take(3)) } }, stringResource(R.string.ob_height), KeyboardType.Number)
                ElderTextField(s.weightKg, { v -> vm.edit { it.copy(weightKg = v.filter { c -> c.isDigit() || c == '.' }.take(5)) } }, stringResource(R.string.ob_weight), KeyboardType.Decimal)
            }
        }
        ObStep.CHAIR -> {
            val title = stringResource(R.string.ob_chair_title)
            val body = stringResource(R.string.ob_chair_body)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                subtitle = body,
                step = setupStep(s.step),
                onBack = vm::back,
                primary = stringResource(R.string.next) to { vm.afterChair() },
            ) {
                ChairPicker(s.chairCm) { d -> vm.edit { it.copy(chairCm = (it.chairCm + d).coerceIn(35, 60)) } }
            }
        }
        ObStep.CONTACT -> {
            val title = stringResource(R.string.ob_contact_title)
            val body = stringResource(if (s.mode == Mode.ASHA) R.string.ob_contact_body_asha else R.string.ob_contact_body_family)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                subtitle = body,
                step = setupStep(s.step),
                onBack = vm::back,
                primary = stringResource(R.string.next) to { vm.finish(skipContact = false, onDone = {}) },
                primaryEnabled = s.contactValid && !s.saving,
                secondary = stringResource(R.string.skip) to { vm.finish(skipContact = true, onDone = {}) },
            ) {
                ElderTextField(s.contactName, { v -> vm.edit { it.copy(contactName = v) } }, stringResource(R.string.ob_contact_name))
                ElderTextField(s.contactPhone, { v -> vm.edit { it.copy(contactPhone = v.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(16)) } }, stringResource(R.string.ob_contact_phone), KeyboardType.Phone)
            }
        }
        else -> Unit
    }
}

/** "−  45 cm  +" in a card. Round 64dp buttons; the value is announced as "45 cm". */
@Composable
private fun ChairPicker(cm: Int, onStep: (Int) -> Unit) {
    val desc = stringResource(R.string.ob_chair_value, cm)
    ElderCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RoundStep("−", stringResource(R.string.chair_less)) { onStep(-1) }
            Row(Modifier.semantics(mergeDescendants = true) { contentDescription = desc }, verticalAlignment = Alignment.Bottom) {
                Text("$cm", style = MaterialTheme.typography.displayLarge, color = Sehat.colors.heading)
                Text(" " + stringResource(R.string.unit_cm), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted, modifier = Modifier.padding(bottom = 8.dp))
            }
            RoundStep("+", stringResource(R.string.chair_more)) { onStep(1) }
        }
    }
}

@Composable
private fun RoundStep(sign: String, label: String, onClick: () -> Unit) = Surface(
    onClick = onClick, shape = CircleShape, color = Color.Transparent, contentColor = Sehat.colors.heading,
    border = BorderStroke(2.dp, Sehat.colors.heading), modifier = Modifier.size(64.dp).semantics { contentDescription = label },
) { Box(contentAlignment = Alignment.Center) { Text(sign, style = MaterialTheme.typography.headlineLarge) } }
