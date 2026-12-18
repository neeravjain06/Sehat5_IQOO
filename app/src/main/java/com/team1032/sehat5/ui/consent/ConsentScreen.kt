package com.team1032.sehat5.ui.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Brand

/**
 * DPDP notice and consent (COMPLIANCE §1): every item with its purpose, what is never kept,
 * the rights, a clear "I agree" and a separate, unticked toggle for sharing alerts.
 * The whole notice is spoken, so a helper or ASHA doesn't have to read it.
 */
@Composable
fun ConsentScreen(
    asha: Boolean,
    alertsOptIn: Boolean,
    onToggleAlerts: (Boolean) -> Unit,
    onAgree: () -> Unit,
    onDecline: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val contact = stringResource(R.string.privacy_contact)
    val lines = listOf(
        stringResource(R.string.consent_intro),
        stringResource(R.string.consent_what_title),
        stringResource(R.string.consent_item_profile),
        stringResource(R.string.consent_item_results),
        stringResource(R.string.consent_item_contacts),
        stringResource(R.string.consent_never_title),
        stringResource(R.string.consent_never),
        stringResource(R.string.consent_rights_title),
        stringResource(R.string.consent_rights, contact),
    )
    val title = stringResource(R.string.consent_title)
    ElderScreen(
        title = title,
        speak = (listOf(title) + lines).joinToString(". "),
        onBack = onBack,
        primary = stringResource(R.string.consent_agree) to onAgree,
        secondary = stringResource(R.string.consent_not_now) to onDecline,
    ) {
        if (asha) Note(stringResource(R.string.consent_asha_note))
        Para(lines[0])
        Heading(lines[1])
        Bullet(lines[2]); Bullet(lines[3]); Bullet(lines[4])
        Heading(lines[5])
        Bullet(lines[6])
        Heading(lines[7])
        Para(lines[8])
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp)
                .toggleable(value = alertsOptIn, role = Role.Checkbox, onValueChange = onToggleAlerts),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = alertsOptIn, onCheckedChange = null)
            Text(stringResource(R.string.consent_share_toggle), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable private fun Heading(t: String) = Text(t, style = MaterialTheme.typography.titleLarge, color = Brand.Steel)

@Composable private fun Bullet(t: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("•", style = MaterialTheme.typography.bodyLarge)
    Text(t, style = MaterialTheme.typography.bodyLarge)
}

@Composable private fun Note(t: String) = Surface(color = Brand.Lemon, contentColor = Brand.Navy, shape = MaterialTheme.shapes.medium) {
    Text(t, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
}
