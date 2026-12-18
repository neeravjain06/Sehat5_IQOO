package com.team1032.sehat5.check

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Para

/**
 * Stand-in for a step that isn't wired yet. Shows "still being built" and a Skip, which ends the
 * step via onResult with NOT_DONE "skip" rows (convention 12-18), so it never counts as a decline.
 * The owner replaces it in AppContainer.stepTests.
 */
class PendingTest(override val id: String, private val owner: String, private val now: () -> Long = System::currentTimeMillis) : MeasurementTest {
    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        Para(stringResource(R.string.step_pending) + " ($owner)")
        BigButton(stringResource(R.string.skip), {
            val step = CheckPlan.steps.first { it.id == id }
            onResult(CheckPlan.notDone(step, "skip", person.id, sessionId = 0, now = now()))
        }, outlined = true)
    }
}
