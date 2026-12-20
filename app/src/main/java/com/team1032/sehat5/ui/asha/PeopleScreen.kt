package com.team1032.sehat5.ui.asha

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.Badge
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import com.team1032.sehat5.ui.components.ChevronRight
import com.team1032.sehat5.ui.components.ElderCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Color

/** ASHA mode (P1 multi-profile): everyone on this phone. Tap to check that person; or add someone new. */
@Composable
fun PeopleScreen(c: AppContainer, activeId: Long, onPick: (Long) -> Unit, onAdd: () -> Unit, onBack: () -> Unit) {
    val people by c.health.observePeople().collectAsState(initial = emptyList())
    var last by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    LaunchedEffect(people) {
        last = people.associate { p -> p.id to (com.team1032.sehat5.meds.CheckDue.lastDone(c.health.history(p.id)) ?: 0L) }
    }
    val title = stringResource(R.string.people_title)
    ElderScreen(
        title = title,
        speak = title,
        onBack = onBack,
        primary = stringResource(R.string.people_add) to onAdd,
    ) {
        Text(stringResource(R.string.people_body), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
        ElderCard {
            people.forEachIndexed { i, p ->
                val active = p.id == activeId
                val t = last[p.id] ?: 0L
                val sub = if (t == 0L) stringResource(R.string.people_never)
                else stringResource(R.string.referral_last_check, DateUtils.getRelativeTimeSpanString(t).toString())
                if (i > 0) HorizontalDivider(thickness = 2.dp, color = Sehat.colors.outline)
                Surface(
                    onClick = { onPick(p.id) },
                    color = if (active) Sehat.colors.chip else Color.Transparent,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                ) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.referral_person, p.name, p.age), style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading)
                            Text(sub, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                        }
                        if (p.isDemo) Badge(stringResource(R.string.people_demo), Sehat.colors.panel, Sehat.colors.onPanel)
                        ChevronRight()
                    }
                }
            }
        }
    }
}
