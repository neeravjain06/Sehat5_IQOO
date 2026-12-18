package com.team1032.sehat5.alerts

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.ui.components.BigButton

/**
 * Preview an alert or referral, then the user sends it themselves (COMPLIANCE §1: nothing is sent
 * silently). If a contact was saved for this purpose, "SMS to <name>" goes straight to the SMS app
 * with the number and text filled in (SMS works without internet). "Other app" opens the share sheet.
 * [onSent] is called with the channel once an app was opened.
 */
@Composable
fun SendAlertDialog(text: String, contact: ContactEntity?, onSent: (channel: String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.results_preview_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text, style = MaterialTheme.typography.bodyLarge)
                if (contact != null) {
                    BigButton(stringResource(R.string.send_sms_to, contact.name.ifBlank { contact.phone }), {
                        val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + contact.phone.filter { it.isDigit() || it == '+' }))
                            .putExtra("sms_body", text)
                        try {
                            ctx.startActivity(sms); onSent("sms")
                        } catch (_: ActivityNotFoundException) {
                            ctx.startActivity(AlertComposer(ctx).shareIntent(text)); onSent("share")
                        }
                    })
                }
                BigButton(stringResource(R.string.send_other_app), {
                    ctx.startActivity(AlertComposer(ctx).shareIntent(text)); onSent("share")
                }, outlined = contact != null)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) } },
    )
}
