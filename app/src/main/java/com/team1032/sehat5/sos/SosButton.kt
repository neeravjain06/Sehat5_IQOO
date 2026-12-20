package com.team1032.sehat5.sos

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R

/** The red SOS button. Uses the theme's error colour, so it follows any reskin. */
@Composable
fun SosButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = stringResource(R.string.sos_button)) {
    Button(
        onClick, modifier.fillMaxWidth().heightIn(min = 88.dp), shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
    ) { Text(label, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center) }
}
