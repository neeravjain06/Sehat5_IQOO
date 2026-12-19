package com.team1032.sehat5.perf

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.ElderScreen

/**
 * Diagnostics (TECH_STACK §7.8): the last check's numbers from [perf], for the README tables and the
 * airplane-mode video shot. Derived numbers only. Sahil routes it from Settings and About.
 */
@Composable
fun DiagnosticsScreen(perf: PerfLogger, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s = remember { perf.summary() }
    val json = remember { perf.sessionJson() }
    val airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    val internet = ctx.checkSelfPermission(Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED
    val none = stringResource(R.string.diag_none)
    fun n(v: Double?, unit: String, digits: Int = 1) = v?.let { "%.${digits}f %s".format(it, unit) } ?: none
    val shareTitle = stringResource(R.string.diag_export)

    ElderScreen(
        title = stringResource(R.string.diag_title),
        speak = null,
        onBack = onBack,
        primary = shareTitle to {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, json)
            ctx.startActivity(Intent.createChooser(send, shareTitle))
        },
    ) {
        Row2(stringResource(R.string.diag_device), "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        Row2(stringResource(R.string.diag_airplane), stringResource(if (airplane) R.string.diag_on else R.string.diag_off))
        Row2(stringResource(R.string.diag_internet), stringResource(if (internet) R.string.diag_yes else R.string.diag_no_internet))
        if (s.checkS == null) {
            Text(stringResource(R.string.diag_no_check), style = MaterialTheme.typography.bodyLarge)
            return@ElderScreen
        }
        Row2(stringResource(R.string.diag_check_time), n(s.checkS, "s", 0))
        s.stepS.forEach { (step, sec) -> Row2("  $step", n(sec, "s", 0)) }
        Row2(stringResource(R.string.diag_fps), if (s.fpsMean == null) none else "%.1f (min %.1f)".format(s.fpsMean, s.fpsMin))
        Row2(stringResource(R.string.diag_infer), n(s.inferMsMean, "ms", 0))
        Row2(stringResource(R.string.diag_asr), n(s.asrMsMean, "ms", 0))
        Row2(stringResource(R.string.diag_battery), s.batteryDropPct?.let { "$it %" } ?: none)
        Row2(stringResource(R.string.diag_temp), n(s.maxTempC, "°C"))
        Row2(stringResource(R.string.diag_thermal), s.maxThermal?.let { thermalName(it) } ?: none)
        Row2(stringResource(R.string.diag_memory), n(s.peakPssMb, "MB", 0))
    }
}

/** PowerManager.THERMAL_STATUS_* names; PRD §7 target is LIGHT or below. */
private fun thermalName(t: Int) = listOf("NONE", "LIGHT", "MODERATE", "SEVERE", "CRITICAL", "EMERGENCY", "SHUTDOWN").getOrElse(t) { "$t" }

@Composable
private fun Row2(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}
