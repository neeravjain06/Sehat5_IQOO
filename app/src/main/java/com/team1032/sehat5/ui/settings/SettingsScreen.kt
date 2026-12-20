package com.team1032.sehat5.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.ui.components.ChevronRight
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderDialog
import com.team1032.sehat5.ui.components.ElderRow
import com.team1032.sehat5.ui.components.SwitchRow
import com.team1032.sehat5.ui.theme.Sehat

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
    var about by remember { mutableStateOf(false) }
    val speaker = LocalSpeaker.current
    val isEnglish = AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en")

    ElderScreen(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
    ) {
        val c = Sehat.colors
        // Group 1: how the app is set up.
        ElderCard {
            ElderRow(stringResource(R.string.settings_lang_label), bold = true, divider = false, onClick = {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (isEnglish) "hi" else "en"))
            }, trailing = { RowValue(stringResource(if (isEnglish) R.string.lang_name_en else R.string.lang_name_hi)) })
            if (!viewer) ElderRow(stringResource(R.string.settings_mode_label), bold = true, onClick = { onMode(!asha) },
                trailing = { RowValue(stringResource(if (asha) R.string.mode_short_asha else R.string.mode_short_family)) })
            if (!asha && !viewer) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val ask = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                ) { onCheckReminder(true) }
                SwitchRow(stringResource(R.string.settings_check_reminder_label), checkReminderOn, divider = true) {
                    val needAsk = !checkReminderOn && android.os.Build.VERSION.SDK_INT >= 33 &&
                        androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (needAsk) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else onCheckReminder(!checkReminderOn)
                }
            }
            if (elder) ElderRow(stringResource(R.string.link_settings_button), bold = true, onClick = onFamilyLink, trailing = { ChevronRight() })
            if (!viewer) {
                ElderRow(stringResource(R.string.settings_contact), bold = true, onClick = onContact, trailing = { ChevronRight() })
                ElderRow(stringResource(R.string.home_medicines), bold = true, onClick = onMedicines, trailing = { ChevronRight() })
            }
            ElderRow(stringResource(R.string.settings_your_data), bold = true, onClick = onYourData, trailing = { ChevronRight() })
        }
        // Group 2: your rights. Delete is the only red row.
        ElderCard {
            ElderRow(stringResource(R.string.settings_export), bold = true, divider = false, onClick = onExport, trailing = { ChevronRight() })
            if (!viewer) {
                ElderRow(stringResource(R.string.settings_reset_baseline), bold = true, onClick = { confirm = "reset" }, trailing = { ChevronRight() })
                ElderRow(stringResource(R.string.settings_withdraw), bold = true, onClick = { confirm = "withdraw" }, trailing = { ChevronRight() })
            }
            HorizontalDivider(thickness = 2.dp, color = c.outline)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable { confirm = "delete" }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.settings_delete), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = c.stop)
                ChevronRight(c.stop)
            }
        }
        // Group 3: for testing and information.
        ElderCard {
            if (!viewer) SwitchRow(stringResource(R.string.settings_demo_label), demoOn) { onDemo(!demoOn) }
            if (onPerformance != null) ElderRow(stringResource(R.string.diag_title), bold = true, divider = !viewer, onClick = onPerformance, trailing = { ChevronRight() })
            ElderRow(stringResource(R.string.settings_about), bold = true, divider = !viewer || onPerformance != null, onClick = { about = true }, trailing = { ChevronRight() })
        }
        Text(stringResource(R.string.settings_privacy_line, stringResource(R.string.privacy_contact)), style = MaterialTheme.typography.bodyLarge, color = c.muted)
    }

    if (about) ElderDialog(stringResource(R.string.settings_about), { about = false }) {
        Text(stringResource(R.string.about_body, stringResource(R.string.privacy_contact)), style = MaterialTheme.typography.bodyLarge)
    }

    val withdrawBody = stringResource(R.string.settings_withdraw_body)
    val deleteBody = stringResource(R.string.settings_delete_body)
    val resetBody = stringResource(R.string.settings_reset_body)
    when (confirm) {
        "withdraw" -> Confirm(
            title = stringResource(R.string.settings_withdraw), danger = true,
            body = withdrawBody,
            confirmLabel = stringResource(R.string.settings_withdraw_confirm),
            onConfirm = { confirm = null; onWithdraw() },
            onDismiss = { confirm = null },
            onShow = { speaker?.say(withdrawBody) },
        )
        "reset" -> Confirm(
            title = stringResource(R.string.settings_reset_baseline),
            body = resetBody,
            confirmLabel = stringResource(R.string.settings_reset_confirm),
            onConfirm = { confirm = null; onResetBaseline() },
            onDismiss = { confirm = null },
            onShow = { speaker?.say(resetBody) },
        )
        "delete" -> Confirm(
            title = stringResource(R.string.settings_delete), danger = true,
            body = deleteBody,
            confirmLabel = stringResource(R.string.settings_delete_confirm),
            onConfirm = { confirm = null; onDeleteAll() },
            onDismiss = { confirm = null },
            onShow = { speaker?.say(deleteBody) },
        )
    }
}

/** Bottom-sheet confirmation. [danger]: the confirm button is red (withdraw, delete). Back or Cancel keeps things as they are. */
@Composable
internal fun Confirm(
    body: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit, onShow: () -> Unit,
    title: String = confirmLabel, danger: Boolean = false,
) {
    androidx.compose.runtime.LaunchedEffect(body) { onShow() }
    ElderDialog(title, onDismiss, subtitle = body) {
        BigButton(confirmLabel, onConfirm, danger = danger)
    }
}

/** Right-aligned current value in a settings row ("English", "Family"). */
@Composable
private fun RowValue(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
    ChevronRight()
}
