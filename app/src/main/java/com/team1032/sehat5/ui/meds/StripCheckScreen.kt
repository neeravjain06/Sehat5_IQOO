package com.team1032.sehat5.ui.meds

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.meds.ExpiryParser
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Brand
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.delay
import java.time.YearMonth

/**
 * Hold the back of a strip in front of the camera; the printed expiry is read aloud. No buttons to press.
 * Only the date (COMPLIANCE §2): never "safe" or "right for you". A date must read the same on two frames.
 */
@Composable
fun StripCheckScreen(medicines: List<MedicineEntity>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    var candidate by remember { mutableStateOf<YearMonth?>(null) }
    var found by remember { mutableStateOf<YearMonth?>(null) }
    var matched by remember { mutableStateOf<MedicineEntity?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var timedOut by remember { mutableStateOf(false) }
    val speaker = LocalSpeaker.current
    val months = stringArrayResource(R.array.months)

    LaunchedEffect(attempt) { timedOut = false; delay(12_000); if (found == null) timedOut = true }

    val title = stringResource(R.string.strip_check_title)
    val result: String? = found?.let { ym ->
        val when_ = "${months[ym.monthValue - 1]} ${ym.year}"
        when (ExpiryParser.status(ym, YearMonth.now())) {
            ExpiryParser.Status.OK -> stringResource(R.string.strip_ok, when_)
            ExpiryParser.Status.SOON -> stringResource(R.string.strip_soon, when_)
            ExpiryParser.Status.EXPIRED -> stringResource(R.string.strip_expired, when_)
        }
    }
    val match = matched?.let { stringResource(R.string.strip_matches, it.name) }
    val noRead = stringResource(R.string.strip_no_read)
    LaunchedEffect(result) { result?.let { speaker?.say(listOfNotNull(it, match).joinToString(" ")) } }
    LaunchedEffect(timedOut) { if (timedOut) speaker?.say(noRead) }

    ElderScreen(title = title, speak = stringResource(R.string.strip_hold), onBack = onBack,
        primary = if (found != null || timedOut) stringResource(R.string.strip_again) to { found = null; candidate = null; matched = null; attempt++ } else null) {
        if (result != null) {
            val expired = ExpiryParser.status(found!!, YearMonth.now()) == ExpiryParser.Status.EXPIRED
            Surface(color = if (expired) Brand.Attention else Brand.Glacier, contentColor = if (expired) Brand.Snow else Brand.Navy,
                shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Text(listOfNotNull(result, match).joinToString("\n"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(20.dp))
            }
        } else {
            Para(if (timedOut) noRead else stringResource(R.string.strip_hold))
            if (granted) TextCamera(onText = { lines ->
                val text = lines.joinToString("\n")
                val ym = ExpiryParser.parse(text) ?: return@TextCamera
                if (ym == candidate && found == null) {
                    found = ym
                    matched = medicines.firstOrNull { m -> m.name.split(" ").first().length >= 4 && text.contains(m.name.split(" ").first(), ignoreCase = true) }
                } else candidate = ym
            })
        }
        Para(stringResource(R.string.strip_only_date))
    }
}
