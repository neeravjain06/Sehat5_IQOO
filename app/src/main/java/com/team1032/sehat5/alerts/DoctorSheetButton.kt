package com.team1032.sehat5.alerts

import android.content.Intent
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.data.db.AlertKinds
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.scoring.applyResets
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.ElderDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * "Sheet for the doctor": asks the language (English first, since most doctors read it), builds
 * the PDF on a background thread and opens the share sheet. Nothing is sent unless the user picks
 * an app; the share is logged so "Your data" and the export list it.
 */
@Composable
fun DoctorSheetButton(
    c: AppContainer, personId: Long, compact: Boolean = false, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    /** Elder phone with a family link: send the sheet as a locked update instead ("en"/"hi"); the family phone opens it. */
    onSendToFamily: ((String) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    BigButton(stringResource(if (busy) R.string.sheet_making else R.string.sheet_button), { asking = true }, modifier,
        outlined = true, compact = compact, enabled = !busy)

    if (asking) {
        var en by remember { mutableStateOf(true) }
        ElderDialog(stringResource(R.string.sheet_language_q), { asking = false }, subtitle = stringResource(R.string.sheet_language_sub)) {
            ChoiceTile(stringResource(R.string.sheet_lang_en), en, { en = true }, sub = stringResource(R.string.sheet_lang_en_sub))
            ChoiceTile(stringResource(R.string.sheet_lang_hi), !en, { en = false }, sub = stringResource(R.string.sheet_lang_hi_sub))
            BigButton(stringResource(R.string.sheet_make), {
                val loc = if (en) Locale("en", "IN") else Locale("hi", "IN")
                asking = false; busy = true
                scope.launch {
                    runCatching {
                        val file = withContext(Dispatchers.IO) { make(c, personId, loc) }
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
                        val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
                            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, null))
                        c.health.logAlert(AlertLogEntity(personId = personId, at = System.currentTimeMillis(),
                            kind = AlertKinds.DOCTOR_SHEET, capacities = "", text = file.name))
                    }.onFailure { Log.e(TAG, "sheet: failed", it) }
                    busy = false
                }
            })
            onSendToFamily?.let { send ->
                BigButton(stringResource(R.string.sheet_send_family), { asking = false; send(if (en) "en" else "hi") }, outlined = true)
            }
        }
    }
}

/**
 * Family or ASHA phone: the elder sent this update to show the doctor sheet. Builds it from the data just
 * imported and opens it in a PDF viewer (from there it can be shared on); the share sheet if none is installed.
 */
suspend fun openDoctorSheet(ctx: android.content.Context, c: AppContainer, personId: Long, lang: String) {
    runCatching {
        val file = withContext(Dispatchers.IO) { make(c, personId, if (lang == "hi") Locale("hi", "IN") else Locale("en", "IN")) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { ctx.startActivity(view) } catch (e: android.content.ActivityNotFoundException) {
            val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(Intent.createChooser(send, null))
        }
    }.onFailure { Log.e(TAG, "sheet: could not open the one sent by the elder", it) }
}

private suspend fun make(c: AppContainer, personId: Long, locale: Locale): File {
    val p = c.health.person(personId) ?: error("no person $personId")
    val now = System.currentTimeMillis()
    val resets = c.health.baselineResets(personId).groupBy { it.metric }.mapValues { (_, r) -> r.maxOf { it.at } }
    val history = applyResets(c.health.history(personId), resets)
    val model = DoctorSheet.build(
        name = p.name, age = p.age, sex = p.sex, isDemo = p.isDemo,
        history = history, assessments = c.scoring.assess(history, now),
        medicines = c.health.medicines(personId), medsCountBand = p.medsCountBand, now = now,
    )
    return DoctorSheetPdf(c.context, locale).write(model, File(c.context.cacheDir, "export"))
}
