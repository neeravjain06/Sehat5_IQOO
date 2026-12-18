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
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.Para

/** Profile, optional height and weight, chair height, alert contact. Typing is fine here; never in the check. */
@Composable
fun ProfileSteps(s: ObState, vm: OnboardingViewModel, onFinished: () -> Unit) {
    when (s.step) {
        ObStep.PROFILE -> ElderScreen(
            title = stringResource(R.string.ob_profile_title),
            onBack = vm::back,
            primary = stringResource(R.string.next) to { vm.go(ObStep.BODY) },
            primaryEnabled = s.profileValid,
        ) {
            ElderTextField(s.name, { v -> vm.edit { it.copy(name = v) } }, stringResource(R.string.ob_name))
            ElderTextField(s.age, { v -> vm.edit { it.copy(age = v.filter(Char::isDigit).take(3)) } }, stringResource(R.string.ob_age), KeyboardType.Number)
            Text(stringResource(R.string.ob_sex), style = MaterialTheme.typography.titleMedium)
            listOf("F" to R.string.ob_sex_f, "M" to R.string.ob_sex_m, "O" to R.string.ob_sex_o).forEach { (code, label) ->
                ChoiceTile(stringResource(label), s.sex == code, { vm.edit { it.copy(sex = code) } })
            }
        }
        ObStep.BODY -> {
            val title = stringResource(R.string.ob_body_title)
            val body = stringResource(R.string.ob_body_body)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                onBack = vm::back,
                primary = stringResource(R.string.next) to { vm.go(ObStep.CHAIR) },
                secondary = stringResource(R.string.dont_know) to {
                    vm.edit { it.copy(heightCm = "", weightKg = "") }; vm.go(ObStep.CHAIR)
                },
            ) {
                Para(body)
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
                onBack = vm::back,
                primary = stringResource(R.string.next) to { vm.go(ObStep.CONTACT) },
            ) {
                Para(body)
                Text(stringResource(R.string.ob_chair_value, s.chairCm), style = MaterialTheme.typography.displayLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BigButton("−", { vm.edit { it.copy(chairCm = (it.chairCm - 1).coerceAtLeast(35)) } }, outlined = true, modifier = Modifier.weight(1f))
                    BigButton("+", { vm.edit { it.copy(chairCm = (it.chairCm + 1).coerceAtMost(60)) } }, outlined = true, modifier = Modifier.weight(1f))
                }
            }
        }
        ObStep.CONTACT -> {
            val title = stringResource(R.string.ob_contact_title)
            val body = stringResource(if (s.mode == Mode.ASHA) R.string.ob_contact_body_asha else R.string.ob_contact_body_family)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                onBack = vm::back,
                primary = stringResource(R.string.next) to { vm.finish(skipContact = false, onDone = {}) },
                primaryEnabled = s.contactValid && !s.saving,
                secondary = stringResource(R.string.skip) to { vm.finish(skipContact = true, onDone = {}) },
            ) {
                Para(body)
                ElderTextField(s.contactName, { v -> vm.edit { it.copy(contactName = v) } }, stringResource(R.string.ob_contact_name))
                ElderTextField(s.contactPhone, { v -> vm.edit { it.copy(contactPhone = v.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(16)) } }, stringResource(R.string.ob_contact_phone), KeyboardType.Phone)
            }
        }
        else -> Unit
    }
}
