package com.team1032.sehat5.sensing.grip

import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.TAG
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.theme.Sehat5Theme
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

/**
 * Developer screen, not in release builds: ten rounds of light, squeeze, light. Shows every number, the
 * verdict, and appends them to files/grip_trials.csv (numbers only).
 * adb shell am start -n com.team1032.sehat5/.sensing.grip.GripTrialActivity
 */
class GripTrialActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val sensor = GripSensor(this)
        setContent { Sehat5Theme { Surface(Modifier.fillMaxSize()) {
            var run by remember { mutableIntStateOf(0) }
            var cue by remember { mutableStateOf("Sit down. Hold the lower half of the phone in one hand, arm resting on your lap.") }
            val rounds = remember { mutableStateListOf<GripMath.Round>() }
            LaunchedEffect(run) {
                if (run == 0) return@LaunchedEffect
                rounds.clear()
                suspend fun step(text: String): GripHold? { cue = text; delay(1_500); return sensor.hold() }
                repeat(10) {
                    rounds += GripMath.Round(step("LIGHT"), step("SQUEEZE HARD"), step("LIGHT"))
                    cue = "Rest"; delay(1_000)
                }
                val ok = rounds.count { it.toldApart }
                cue = "$ok of 10 told apart: ${if (GripMath.passes(rounds)) "PASS" else "FAIL"}"
                val csv = rounds.mapIndexed { i, r -> listOf(Build.MODEL, run, i + 1, f(r.before?.rms), f(r.squeeze?.rms), f(r.after?.rms), f(r.index), f(r.control), r.toldApart, f(r.before?.hz)).joinToString(",") }
                File(filesDir, "grip_trials.csv").appendText(csv.joinToString("\n", postfix = "\n"))
                csv.forEach { Log.i(TAG, "griptrial: $it") }
                Log.i(TAG, "griptrial: $cue")
            }
            Column(Modifier.safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(cue, style = MaterialTheme.typography.headlineLarge)
                Text("${Build.MODEL}, supported: ${sensor.supported}")
                BigButton(if (run == 0) "Start 10 rounds" else "Start again", { run++ }, enabled = sensor.supported)
                rounds.forEachIndexed { i, r ->
                    Text("${i + 1}: light ${f(r.before?.rms)} squeeze ${f(r.squeeze?.rms)} light ${f(r.after?.rms)}  index ${f(r.index)} control ${f(r.control)} ${if (r.toldApart) "yes" else "NO"}")
                }
            }
        } } }
    }

    private fun f(v: Double?) = v?.let { String.format(Locale.US, "%.3f", it) } ?: "-"
}
