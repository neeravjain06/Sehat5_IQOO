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
fun DoctorSheetButton(c: AppContainer, personId: Long, compact: Boolean = false) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    BigButton(stringResource(if (busy) R.string.sheet_making else R.string.sheet_button), { asking = true },
        outlined = true, compact = compact, enabled = !busy)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.sheet_language_q), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Locale("en", "IN") to R.string.sheet_lang_en, Locale("hi", "IN") to R.string.sheet_lang_hi).forEach { (loc, label) ->
                    BigButton(stringResource(label), {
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
                    }, outlined = loc.language == "hi")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) } },
    )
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
