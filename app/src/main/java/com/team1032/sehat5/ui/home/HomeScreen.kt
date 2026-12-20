package com.team1032.sehat5.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Buddy
import com.team1032.sehat5.ui.components.BuddyKind
import com.team1032.sehat5.ui.components.Card
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.MountainHeader
import com.team1032.sehat5.ui.components.PlayIcon
import com.team1032.sehat5.ui.components.ThemeCord
import com.team1032.sehat5.ui.theme.Sehat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One main action: start the check. Results and settings are secondary. */
@Composable
fun HomeScreen(
    person: PersonEntity,
    lastCheckAt: Long?,
    asha: Boolean = false,
    /** Family mode: calendar days until the weekly check (0 today, negative overdue); null hides the card. */
    daysToCheck: Long? = null,
    onReferrals: () -> Unit = {},
    onPeople: () -> Unit = {},
    onMedicines: () -> Unit = {},
    today: @Composable () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onStart: () -> Unit,
    onResults: () -> Unit,
    onSettings: () -> Unit,
) {
    // ASHA mode greets plainly: the app stores the elders' names, not the ASHA's.
    val hello = if (asha) stringResource(R.string.home_hello_plain) else stringResource(R.string.home_hello, person.name)
    val next = if (asha) null else nextCheck(lastCheckAt, daysToCheck)
    ElderScreen(
        title = hello,
        speak = listOfNotNull(hello, next?.let { "${it.label} ${it.key}. ${it.sub}" }).joinToString(". "),
        headerExtra = { ThemeCord(onToggleTheme) },
        titleLeading = { Buddy(BuddyKind.Blob, 72.dp) },
        primary = stringResource(R.string.home_start) to onStart,
        secondary = stringResource(R.string.home_results) to onResults,
    ) {
        Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        if (asha) CheckingNow(person.name, lastCheckAt) else next?.let { NextCheckCard(it) }
        today()
        BigButton(stringResource(R.string.home_medicines), onMedicines, outlined = true)
        if (asha) BigButton(stringResource(R.string.people_switch), onPeople, outlined = true)
        if (asha) BigButton(stringResource(R.string.referral_title), onReferrals, outlined = true)
        BigButton(stringResource(R.string.home_settings), onSettings, outlined = true)
        Text(
            stringResource(R.string.screening_disclaimer), Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted, textAlign = TextAlign.Center,
        )
    }
}

private class NextCheck(val label: String, val key: String, val sub: String)

@Composable
private fun nextCheck(lastCheckAt: Long?, daysToCheck: Long?): NextCheck {
    if (lastCheckAt == null || daysToCheck == null) return NextCheck(
        stringResource(R.string.home_next_label), stringResource(R.string.home_today_key), stringResource(R.string.home_last_never),
    )
    val zone = ZoneId.systemDefault()
    val since = ChronoUnit.DAYS.between(Instant.ofEpochMilli(lastCheckAt).atZone(zone).toLocalDate(), LocalDate.now(zone)).toInt()
    val sub = if (since <= 0) stringResource(R.string.home_since_today) else pluralStringResource(R.plurals.home_since, since, since)
    return if (daysToCheck <= 0) NextCheck(stringResource(R.string.home_next_label), stringResource(R.string.home_today_key), sub)
    else NextCheck(stringResource(R.string.home_next_in), pluralStringResource(R.plurals.home_days_key, daysToCheck.toInt(), daysToCheck.toInt()), sub)
}

/** Scene on top, deep panel below with the key number; the sun and all text stay inside the card. */
@Composable
private fun NextCheckCard(n: NextCheck) {
    val c = Sehat.colors
    Column(Modifier.fillMaxWidth().clip(Card).semantics(mergeDescendants = true) {}) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(140.dp).clipToBounds()) {
            val sceneH = maxWidth * (300f / 390f)
            // Show the band from the sun and peaks down to the near hills (scene y 40..210 of 300).
            MountainHeader(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).offset(y = -sceneH * 0.13f), ground = false)
        }
        Box(Modifier.fillMaxWidth().background(c.panelDeep)) {
            Column(Modifier.padding(start = 20.dp, end = 100.dp, top = 16.dp, bottom = 20.dp)) {
                Text(n.label, style = MaterialTheme.typography.bodyLarge, color = c.onPanelMuted)
                Text(n.key, style = MaterialTheme.typography.displayLarge, color = c.onPanel)
                Text(n.sub, style = MaterialTheme.typography.bodyLarge, color = c.onPanelMuted)
            }
            Buddy(BuddyKind.Sun, 72.dp, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp))
        }
    }
}

/** ASHA: who the next check is for. */
@Composable
private fun CheckingNow(name: String, lastCheckAt: Long?) {
    val c = Sehat.colors
    ElderCard(Modifier.semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(stringResource(R.string.home_checking_now), style = MaterialTheme.typography.bodyLarge, color = c.muted)
            Text(name, style = MaterialTheme.typography.titleLarge, color = c.heading)
            Text(
                if (lastCheckAt == null) stringResource(R.string.home_never_short)
                else stringResource(R.string.home_last, DateUtils.getRelativeTimeSpanString(lastCheckAt).toString()),
                style = MaterialTheme.typography.bodyLarge, color = c.muted,
            )
        }
    }
}
