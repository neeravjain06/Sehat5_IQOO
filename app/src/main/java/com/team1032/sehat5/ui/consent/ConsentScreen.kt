package com.team1032.sehat5.ui.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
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
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.Card
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderRow
import com.team1032.sehat5.ui.components.NoteBox
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color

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
    step: Pair<Int, Int>? = null,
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
        subtitle = lines[0],
        step = step,
        primary = stringResource(R.string.consent_agree) to onAgree,
        secondary = stringResource(R.string.consent_not_now) to onDecline,
    ) {
        if (asha) NoteBox(null, stringResource(R.string.consent_asha_note))
        Heading(lines[1])
        ElderCard { listOf(lines[2], lines[3], lines[4]).forEachIndexed { i, t -> ElderRow(t, divider = i > 0) } }
        Heading(lines[5])
        ElderCard { ElderRow(lines[6], divider = false) }
        Heading(lines[7])
        Text(lines[8], style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        ShareToggle(alertsOptIn, onToggleAlerts)
    }
}

/** Separate, unticked opt-in (COMPLIANCE §1): a card with a round tick box. */
@Composable
private fun ShareToggle(on: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Sehat.colors
    Surface(
        shape = Card, color = c.surface, contentColor = c.heading, border = BorderStroke(2.dp, c.outline),
        modifier = Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox, onValueChange = onToggle),
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.size(32.dp).background(if (on) c.panel else Color.Transparent, CircleShape)
                    .border(2.dp, c.heading, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (on) Text("✓", color = c.onPanel, style = MaterialTheme.typography.labelLarge) }
            Text(stringResource(R.string.consent_share_toggle), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable private fun Heading(t: String) = Text(t, style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
