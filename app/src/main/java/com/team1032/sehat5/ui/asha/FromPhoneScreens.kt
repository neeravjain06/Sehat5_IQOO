package com.team1032.sehat5.ui.asha

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.LinkEntity
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.settings.Confirm
import com.team1032.sehat5.ui.theme.LocalSpeaker
import com.team1032.sehat5.ui.theme.Sehat
import kotlinx.coroutines.launch

// ASHA phone: elders who check at home and send their results from their own phone (family link, PRD §7).

/** COMPLIANCE §1 notice, read before the ASHA types an elder's code. */
@Composable
fun FromPhoneNoticeScreen(onAgree: () -> Unit, onBack: () -> Unit) {
    val title = stringResource(R.string.asha_from_phone_add)
    val body = stringResource(R.string.asha_from_phone_notice)
    ElderScreen(title = title, speak = "$title. $body", onBack = onBack, primary = stringResource(R.string.viewer_notice_ok) to onAgree) {
        Para(body)
        Para(stringResource(R.string.screening_disclaimer))
    }
}

/** After the code: the person waits on the list until the first update file is opened. */
@Composable
fun FromPhoneConnectedScreen(onDone: () -> Unit) {
    val title = stringResource(R.string.viewer_connected_title)
    val body = stringResource(R.string.asha_connected_body)
    ElderScreen(title = title, speak = "$title. $body", onBack = onDone, primary = stringResource(R.string.done) to onDone) {
        Para(body)
    }
}

/** Everyone who sends from their own phone, with when the last file came, and a way to remove each. */
@Composable
fun FromPhoneListScreen(c: AppContainer, onAdd: () -> Unit, onOpenFile: (Uri) -> Unit, onBack: () -> Unit) {
    val people by c.health.observePeople().collectAsState(initial = emptyList())
    val links by produceState(emptyList<LinkEntity>(), people) { value = c.health.incomingLinks() }
    val linked = people.mapNotNull { p -> links.firstOrNull { it.personId == p.id }?.let { p to it } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onOpenFile(uri) }
    val scope = rememberCoroutineScope()
    val speaker = LocalSpeaker.current
    var confirm by remember { mutableStateOf<Person?>(null) }
    val title = stringResource(R.string.asha_linked_title)
    val body = stringResource(R.string.asha_linked_body)
    ElderScreen(
        title = title, speak = "$title. $body", onBack = onBack,
        primary = stringResource(R.string.asha_from_phone_add) to onAdd,
        secondary = stringResource(R.string.viewer_open_file) to { pick.launch(arrayOf("*/*")) },
    ) {
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        if (linked.isNotEmpty()) ElderCard {
            linked.forEachIndexed { i, (p, l) ->
                if (i > 0) HorizontalDivider(thickness = 2.dp, color = Sehat.colors.outline)
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(displayName(p), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
                    val got = l.lastImportedAt?.let { DateUtils.getRelativeTimeSpanString(it).toString() }
                    Text(got?.let { stringResource(R.string.viewer_received, it) } ?: stringResource(R.string.asha_waiting),
                        style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                    BigButton(stringResource(R.string.viewer_remove_short), { confirm = p }, outlined = true, fill = false)
                }
            }
        }
    }
    confirm?.let { p ->
        val text = if (p.name.isBlank()) stringResource(R.string.viewer_remove_blank_confirm) else stringResource(R.string.viewer_remove_confirm, p.name)
        // Deleting the person cascades to their link, checks, medicines and messages; the active person is re-picked by AppViewModel.
        Confirm(text, stringResource(R.string.viewer_remove_yes),
            onConfirm = { confirm = null; scope.launch { c.health.deletePerson(p.id) } },
            onDismiss = { confirm = null }, onShow = { speaker?.say(text) }, danger = true)
    }
}

/** "Name, age", or "New connection" for someone whose first update hasn't come yet. */
@Composable
internal fun displayName(p: Person): String =
    if (p.name.isBlank()) stringResource(R.string.asha_waiting_name) else stringResource(R.string.referral_person, p.name, p.age)
