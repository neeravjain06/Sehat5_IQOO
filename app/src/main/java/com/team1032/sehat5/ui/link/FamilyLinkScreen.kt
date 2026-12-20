package com.team1032.sehat5.ui.link

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.LinkEntity
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.settings.Confirm
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Seals an update for [personId] and opens the share sheet with the `.s5` file. */
suspend fun shareUpdate(ctx: Context, c: AppContainer, personId: Long, sheetLang: String? = null) = try {
    val bytes = c.health.sealUpdate(personId, System.currentTimeMillis(), sheetLang)
    val file = withContext(Dispatchers.IO) {
        File(ctx.cacheDir, "export").apply { mkdirs() }.let { File(it, "sehat5-update.s5").apply { writeBytes(bytes) } }
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/octet-stream")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, ctx.getString(if (sheetLang != null) R.string.link_sheet_share_text else R.string.link_update_share_text))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
} catch (e: Exception) {
    // Called from a UI coroutine: a disk or DB error must not crash the elder's app.
    android.util.Log.e(com.team1032.sehat5.TAG, "link: update not shared", e)
}

/** Elder side: make the one-time code, send it and update files. The code lives only in this screen's state. */
@Composable
fun FamilyLinkScreen(c: AppContainer, personId: Long, name: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = LocalSpeaker.current
    var loaded by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf<LinkEntity?>(null) }
    var code by remember { mutableStateOf<String?>(null) }  // never persisted or logged
    var agreed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(personId) { link = c.health.outgoingLink(personId); loaded = true }
    if (!loaded) return

    fun makeCode() = scope.launch {
        code = c.health.createLink(personId, System.currentTimeMillis())
        link = c.health.outgoingLink(personId)
    }
    val title = stringResource(R.string.link_title)
    val l = link
    val shown = code
    when {
        l == null -> {
            val body = stringResource(R.string.link_notice_body)
            ElderScreen(
                title = title, speak = "$title. $body", onBack = onBack,
                primary = stringResource(R.string.link_make_code) to { makeCode() },
                primaryEnabled = agreed,
            ) {
                Para(body)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .toggleable(value = agreed, role = Role.Checkbox, onValueChange = { agreed = it }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = agreed, onCheckedChange = null)
                    Text(stringResource(R.string.link_agree_check), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        shown != null -> {
            val intro = stringResource(R.string.link_code_intro)
            val shareText = stringResource(R.string.link_code_share_text, name, shown)
            ElderScreen(
                title = title, speak = "$intro. ${shown.toCharArray().joinToString(" ")}", onBack = onBack,
                primary = stringResource(R.string.link_send_code) to {
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText), null))
                },
                secondary = stringResource(R.string.link_send_first) to { scope.launch { shareUpdate(ctx, c, personId) } },
            ) {
                Para(intro)
                Text(shown, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                Para(stringResource(R.string.link_code_note))
            }
        }
        else -> {
            val since = DateUtils.formatDateTime(ctx, l.createdAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR)
            val last = l.lastSentAt?.let { DateUtils.getRelativeTimeSpanString(it).toString() } ?: stringResource(R.string.link_never)
            val status = stringResource(R.string.link_linked_since, since, last)
            ElderScreen(
                title = title, speak = "$title. $status", onBack = onBack,
                primary = stringResource(R.string.link_send_now) to {
                    scope.launch { shareUpdate(ctx, c, personId); link = c.health.outgoingLink(personId) }
                },
            ) {
                Para(status)
                BigButton(stringResource(R.string.link_new_code), { confirm = "new" }, outlined = true)
                BigButton(stringResource(R.string.link_remove), { confirm = "remove" }, outlined = true)
            }
        }
    }

    val newBody = stringResource(R.string.link_new_code_confirm)
    val removeBody = stringResource(R.string.link_remove_confirm)
    when (confirm) {
        "new" -> Confirm(newBody, stringResource(R.string.link_new_code_yes),
            onConfirm = { confirm = null; makeCode() }, onDismiss = { confirm = null }, onShow = { speaker?.say(newBody) })
        "remove" -> Confirm(removeBody, stringResource(R.string.link_remove_yes),
            onConfirm = { confirm = null; scope.launch { c.health.unlink(personId); link = null; code = null; agreed = false } },
            onDismiss = { confirm = null }, onShow = { speaker?.say(removeBody) })
    }
}
