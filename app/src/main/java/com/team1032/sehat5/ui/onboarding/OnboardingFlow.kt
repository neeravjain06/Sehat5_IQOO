package com.team1032.sehat5.ui.onboarding

import com.team1032.sehat5.ui.components.stepMotion
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.NoteBox
import com.team1032.sehat5.ui.theme.Sehat
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.team1032.sehat5.ui.consent.ConsentScreen

/** First-run flow: language, mode, who consents, consent, profile, contact. */
@Composable
fun OnboardingFlow(vm: OnboardingViewModel, onFinished: () -> Unit, onCancel: () -> Unit = {}) {
    val s by vm.state.collectAsState()
    // Adding a person starts at GUARDIAN: going back from there leaves the flow.
    val atStart = vm.addPerson && s.step == ObStep.GUARDIAN
    BackHandler(enabled = s.step.ordinal > 0 && s.step != ObStep.DONE || s.step == ObStep.VIEWER_NOTICE) { if (atStart) onCancel() else vm.back() }
    // Each step slides in (forward) or back; `s` is pinned to the step being drawn so the outgoing one keeps its own content.
    androidx.compose.animation.AnimatedContent(s.step, transitionSpec = { stepMotion() }, label = "onboarding") { step ->
    @Suppress("NAME_SHADOWING") val s = s.copy(step = step)
    when (s.step) {
        ObStep.LANGUAGE -> LanguageStep(s.language, s.declined) { tag ->
            vm.edit { it.copy(language = tag, declined = false) }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
            vm.go(ObStep.ROLE)
        }
        ObStep.ROLE -> ElderScreen(
            title = stringResource(R.string.ob_mode_title),
            subtitle = stringResource(R.string.ob_mode_sub),
            step = setupStep(s.step),
            onBack = vm::back,
        ) {
            ChoiceTile(stringResource(R.string.ob_mode_family), s.rolePicked && !s.viewer && s.mode == Mode.FAMILY, {
                vm.edit { it.copy(mode = Mode.FAMILY, viewer = false, rolePicked = true) }; vm.go(ObStep.GUARDIAN)
            }, sub = stringResource(R.string.ob_mode_family_sub))
            ChoiceTile(stringResource(R.string.ob_mode_asha), s.rolePicked && !s.viewer && s.mode == Mode.ASHA, {
                vm.edit { it.copy(mode = Mode.ASHA, viewer = false, rolePicked = true) }; vm.go(ObStep.GUARDIAN)
            }, sub = stringResource(R.string.ob_mode_asha_sub))
            ChoiceTile(stringResource(R.string.ob_mode_viewer), s.rolePicked && s.viewer, {
                vm.edit { it.copy(viewer = true, rolePicked = true) }; vm.go(ObStep.VIEWER_NOTICE)
            }, sub = stringResource(R.string.ob_mode_viewer_sub))
        }
        ObStep.GUARDIAN -> {
            val body = stringResource(R.string.ob_guardian_body)
            val title = stringResource(R.string.ob_guardian_title)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                subtitle = body,
                step = setupStep(s.step),
                onBack = { if (atStart) onCancel() else vm.back() },
                primary = stringResource(R.string.next) to { vm.go(ObStep.CONSENT) },
                primaryEnabled = s.guardianValid,
            ) {
                if (s.declined) NoteBox(null, stringResource(R.string.consent_declined))
                ChoiceTile(stringResource(R.string.ob_guardian_self), !s.guardianLegal, { vm.edit { it.copy(guardianLegal = false) } })
                ChoiceTile(stringResource(R.string.ob_guardian_legal), s.guardianLegal, { vm.edit { it.copy(guardianLegal = true) } })
                if (s.guardianLegal) {
                    ElderTextField(s.guardianName, { v -> vm.edit { it.copy(guardianName = v) } }, stringResource(R.string.ob_guardian_name))
                }
            }
        }
        ObStep.CONSENT -> ConsentScreen(
            asha = s.mode == Mode.ASHA,
            alertsOptIn = s.alertsOptIn,
            onToggleAlerts = { v -> vm.edit { it.copy(alertsOptIn = v) } },
            onAgree = vm::agree,
            onDecline = vm::decline,
            onBack = vm::back,
            step = setupStep(s.step),
        )
        ObStep.PROFILE, ObStep.BODY, ObStep.CHAIR, ObStep.CONTACT -> ProfileSteps(s, vm, onFinished)
        ObStep.VIEWER_NOTICE -> {
            val title = stringResource(R.string.viewer_notice_title)
            val body = stringResource(R.string.viewer_notice_body)
            ElderScreen(
                title = title,
                speak = "$title. $body",
                subtitle = body,
                onBack = vm::back,
                primary = stringResource(R.string.viewer_notice_ok) to { vm.finishViewer(); onFinished() },
            ) {}
        }
        ObStep.DONE -> {
            val title = if (s.name.isBlank()) stringResource(R.string.ob_done_title) else stringResource(R.string.ob_done_title_name, s.name.trim())
            val lead = stringResource(R.string.ob_done_lead)
            val time = stringResource(R.string.ob_done_time)
            val tip = stringResource(R.string.ob_done_tip)
            ElderScreen(
                title = title,
                speak = "$title. $lead $time. $tip",
                step = setupStep(s.step),
                scene = true,
                primary = stringResource(R.string.next) to onFinished,
            ) {
                Column {
                    Text(lead, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                    Text(time, style = MaterialTheme.typography.displayLarge, color = Sehat.colors.heading)
                    Text(tip, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                }
            }
        }
    }
    }
}

/** Setup counter (1..9) for the main path; the family-member notice has none. */
internal const val SETUP_STEPS = 9
internal fun setupStep(step: ObStep): Pair<Int, Int>? = if (step == ObStep.VIEWER_NOTICE) null else (step.ordinal + 1) to SETUP_STEPS

@Composable
private fun LanguageStep(current: String, declined: Boolean, onPick: (String) -> Unit) {
    val note = if (declined) stringResource(R.string.consent_declined) else null
    // Spoken in Hindi first, since most users will pick Hindi.
    ElderScreen(
        title = stringResource(R.string.ob_language_title),
        speak = listOfNotNull(note, "भाषा चुनें. Choose a language.").joinToString(" "),
        subtitle = stringResource(R.string.ob_language_sub),
        step = 1 to SETUP_STEPS,
        scene = true,
    ) {
        note?.let { NoteBox(null, it) }
        ChoiceTile(stringResource(R.string.ob_language_hi), current == "hi", { onPick("hi") })
        ChoiceTile(stringResource(R.string.ob_language_en), current == "en", { onPick("en") }, sub = stringResource(R.string.ob_language_en_note))
    }
}
