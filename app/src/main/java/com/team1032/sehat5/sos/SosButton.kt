package com.team1032.sehat5.sos

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.Pill
import com.team1032.sehat5.ui.theme.Sehat

/** The SOS button: a red pill in the theme's STOP red (the handoff keeps red for STOP and emergencies only). */
@Composable
fun SosButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = stringResource(R.string.sos_button)) {
    val c = Sehat.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Surface(
        onClick = onClick, interactionSource = src, shape = Pill, color = if (pressed) c.stopPressed else c.stop, contentColor = Color.White,
        modifier = modifier.fillMaxWidth().heightIn(min = 88.dp).semantics { role = Role.Button },
    ) {
        Box(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
        }
    }
}
