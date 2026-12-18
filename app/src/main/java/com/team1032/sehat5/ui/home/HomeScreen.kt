package com.team1032.sehat5.ui.home

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para

/** One main action: start the check. Results and settings are secondary. */
@Composable
fun HomeScreen(
    person: PersonEntity,
    lastCheckAt: Long?,
    asha: Boolean = false,
    /** Family mode: calendar days until the weekly check (0 today, negative overdue); null hides the line. */
    daysToCheck: Long? = null,
    onReferrals: () -> Unit = {},
    onPeople: () -> Unit = {},
    onMedicines: () -> Unit = {},
    today: @Composable () -> Unit = {},
    onStart: () -> Unit,
    onResults: () -> Unit,
    onSettings: () -> Unit,
) {
    val hello = stringResource(R.string.home_hello, person.name)
    ElderScreen(
        title = hello,
        speak = hello,
        primary = stringResource(R.string.home_start) to onStart,
        secondary = stringResource(R.string.home_results) to onResults,
    ) {
        Para(stringResource(R.string.home_tagline))
        Para(
            if (lastCheckAt == null) stringResource(R.string.home_last_never)
            else stringResource(R.string.home_last, DateUtils.getRelativeTimeSpanString(lastCheckAt).toString()),
        )
        daysToCheck?.let { d ->
            Para(if (d <= 0) stringResource(R.string.check_due_today) else pluralStringResource(R.plurals.check_due_in, d.toInt(), d.toInt()))
        }
        Para(stringResource(R.string.screening_disclaimer))
        today()
        BigButton(stringResource(R.string.home_medicines), onMedicines, outlined = true)
        if (asha) BigButton(stringResource(R.string.people_switch), onPeople, outlined = true)
        if (asha) BigButton(stringResource(R.string.referral_title), onReferrals, outlined = true)
        BigButton(stringResource(R.string.home_settings), onSettings, outlined = true)
    }
}
