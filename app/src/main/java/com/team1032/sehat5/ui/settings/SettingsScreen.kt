package com.team1032.sehat5.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.LocalSpeaker

/** DPDP rights in at most 2 taps each: withdraw, delete all, export. Plus language and About. */
@Composable
fun SettingsScreen(
    demoOn: Boolean,
    onDemo: (Boolean) -> Unit,
    asha: Boolean,
    onMode: (Boolean) -> Unit,
    onResetBaseline: () -> Unit,
    onContact: () -> Unit,
    onMedicines: () -> Unit = {},
    onYourData: () -> Unit = {},
    viewer: Boolean = false,
    elder: Boolean = false,
    onFamilyLink: () -> Unit = {},
    checkReminderOn: Boolean = true,
    onCheckReminder: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onExport: () -> Unit,
    onWithdraw: () -> Unit,
    onDeleteAll: () -> Unit,
    onPerformance: (() -> Unit)? = null,
) {
    var confirm by remember { mutableStateOf<String?>(null) }
    val speaker = LocalSpeaker.current
    val isEnglish = AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en")

    ElderScreen(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
    ) {
        Para(stringResource(R.string.settings_language))
        BigButton(stringResource(R.string.settings_switch_language), {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (isEnglish) "hi" else "en"))
        }, outlined = true)
        if (!viewer) {
            Para(stringResource(if (asha) R.string.settings_mode_asha else R.string.settings_mode_family))
            BigButton(stringResource(if (asha) R.string.settings_switch_family else R.string.settings_switch_asha), { onMode(!asha) }, outlined = true)
        }
        if (!asha && !viewer) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val ask = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            ) { onCheckReminder(true) }
            Para(stringResource(if (checkReminderOn) R.string.check_reminder_is_on else R.string.check_reminder_is_off))
            BigButton(stringResource(if (checkReminderOn) R.string.check_reminder_turn_off else R.string.check_reminder_turn_on), {
                val needAsk = !checkReminderOn && android.os.Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                if (needAsk) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else onCheckReminder(!checkReminderOn)
            }, outlined = true)
        }
        if (elder) BigButton(stringResource(R.string.link_settings_button), onFamilyLink, outlined = true)
        if (!viewer) {
            BigButton(stringResource(R.string.settings_contact), onContact, outlined = true)
            BigButton(stringResource(R.string.home_medicines), onMedicines, outlined = true)
        }
        BigButton(stringResource(R.string.settings_your_data), onYourData, outlined = true)
        BigButton(stringResource(R.string.settings_export), onExport, outlined = true)
        if (!viewer) {
            BigButton(stringResource(R.string.settings_reset_baseline), { confirm = "reset" }, outlined = true)
            BigButton(stringResource(R.string.settings_withdraw), { confirm = "withdraw" }, outlined = true)
        }
        BigButton(stringResource(R.string.settings_delete), { confirm = "delete" })
        if (!viewer) BigButton(stringResource(if (demoOn) R.string.settings_demo_off else R.string.settings_demo_on), { onDemo(!demoOn) }, outlined = true)
        if (onPerformance != null) BigButton(stringResource(R.string.diag_title), onPerformance, outlined = true)
        Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleLarge)
        Para(stringResource(R.string.about_body, stringResource(R.string.privacy_contact)))
    }

    val withdrawBody = stringResource(R.string.settings_withdraw_body)
    val deleteBody = stringResource(R.string.settings_delete_body)
    val resetBody = stringResource(R.string.settings_reset_body)
    when (confirm) {
        "withdraw" -> Confirm(
            body = withdrawBody,
            confirmLabel = stringResource(R.string.settings_withdraw_confirm),
            onConfirm = { confirm = null; onWithdraw() },
            onDismiss = { confirm = null },
            onShow = { speaker?.say(withdrawBody) },
        )
        "reset" -> Confirm(
            body = resetBody,
            confirmLabel = stringResource(R.string.settings_reset_confirm),
            onConfirm = { confirm = null; onResetBaseline() },
            onDismiss = { confirm = null },
            onShow = { speaker?.say(resetBody) },
        )
        "delete" -> Confirm(
            body = deleteBody,
            confirmLabel = stringResource(R.string.settings_delete_confirm),
            onConfirm = { confirm = null; onDeleteAll() },
            onDismiss = { confirm = null },
            onShow = { speaker?.say(deleteBody) },
        )
    }
}

@Composable
internal fun Confirm(body: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit, onShow: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(body) { onShow() }
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(body, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onConfirm) { Text(confirmLabel, style = MaterialTheme.typography.titleMedium) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) } },
    )
}
