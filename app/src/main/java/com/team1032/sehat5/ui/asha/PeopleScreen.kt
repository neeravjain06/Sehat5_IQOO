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
import com.team1032.sehat5.ui.theme.Brand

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
        Para(stringResource(R.string.people_body))
        people.forEach { p ->
            val active = p.id == activeId
            Surface(
                onClick = { onPick(p.id) },
                shape = RoundedCornerShape(20.dp),
                color = if (active) Brand.Navy else Brand.Glacier,
                contentColor = if (active) Brand.Snow else Brand.Navy,
                border = BorderStroke(2.dp, if (active) Brand.Navy else Brand.GlacierDeep),
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.referral_person, p.name, p.age) + if (p.isDemo) " · " + stringResource(R.string.people_demo) else "",
                        style = MaterialTheme.typography.titleLarge)
                    val t = last[p.id] ?: 0L
                    Text(
                        if (t == 0L) stringResource(R.string.people_never) else stringResource(R.string.referral_last_check, DateUtils.getRelativeTimeSpanString(t).toString()),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}
