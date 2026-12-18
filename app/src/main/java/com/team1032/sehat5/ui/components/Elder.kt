package com.team1032.sehat5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.theme.Brand
import com.team1032.sehat5.ui.theme.LocalSpeaker

// Elder-friendly building blocks (CLAUDE.md rule 7): text 24sp or more, targets 64dp or more,
// one main action per screen, and every screen spoken aloud with a "hear again" button.

/**
 * One step on screen: a heading, a body, and up to two actions at the bottom.
 * [speak] is read aloud when the screen opens (pass null for screens that shouldn't talk).
 */
@Composable
fun ElderScreen(
    title: String,
    speak: String? = title,
    primary: Pair<String, () -> Unit>? = null,
    primaryEnabled: Boolean = true,
    secondary: Pair<String, () -> Unit>? = null,
    onBack: (() -> Unit)? = null,
    topBanner: (@Composable () -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    val speaker = LocalSpeaker.current
    LaunchedEffect(speak) { if (speak != null) speaker?.say(speak) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // imePadding: the action buttons ride above the keyboard instead of hiding behind it
        // (found on the emulator: "Next" was covered while typing the age).
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            topBanner?.invoke()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    TextButton(onBack, Modifier.heightIn(min = 64.dp)) {
                        Text(stringResource(R.string.back), style = MaterialTheme.typography.labelLarge)
                    }
                } else Spacer(Modifier)
                if (speak != null) {
                    TextButton({ speaker?.say(speak) }, Modifier.heightIn(min = 64.dp)) {
                        Text(stringResource(R.string.hear_again), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
                body()
                Spacer(Modifier.heightIn(min = 8.dp))
            }
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                primary?.let { (label, action) -> BigButton(label, action, enabled = primaryEnabled) }
                secondary?.let { (label, action) -> BigButton(label, action, outlined = true) }
            }
        }
    }
}

@Composable
/** [compact]: less side padding, for rows of several short buttons (e.g. the weight picker), so labels stay on one line. */
fun BigButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, outlined: Boolean = false, enabled: Boolean = true, compact: Boolean = false) {
    val m = modifier.fillMaxWidth().heightIn(min = 72.dp)
    val shape = RoundedCornerShape(20.dp)
    val pad = if (compact) androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp) else ButtonDefaults.ContentPadding
    if (outlined) {
        OutlinedButton(onClick, m, enabled = enabled, shape = shape, border = BorderStroke(2.dp, Brand.Steel), contentPadding = pad) {
            // One line only for compact rows (short labels like "−½"); normal buttons wrap so long Hindi labels are never cut.
            Text(label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = if (compact) 1 else Int.MAX_VALUE)
        }
    } else {
        Button(onClick, m, enabled = enabled, shape = shape, colors = ButtonDefaults.buttonColors(containerColor = Brand.Navy), contentPadding = pad) {
            Text(label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
    }
}

/** A large selectable tile for picking one of a few options (language, mode, yes/no). */
@Composable
fun ChoiceTile(label: String, selected: Boolean, onClick: () -> Unit, sub: String? = null) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Brand.Navy else Brand.Glacier,
        contentColor = if (selected) Brand.Snow else Brand.Navy,
        border = BorderStroke(2.dp, if (selected) Brand.Navy else Brand.GlacierDeep),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.Center) {
            Text(label, style = MaterialTheme.typography.titleLarge)
            sub?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** Shown on every screen while demo data is on (COMPLIANCE §4). */
@Composable
fun DemoBanner(modifier: Modifier = Modifier) {
    Box(Modifier.fillMaxWidth().background(Brand.Lemon).then(modifier)) {
        Surface(color = Brand.Lemon, contentColor = Brand.Navy, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.demo_banner),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}

@Composable
fun Para(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

/** Large text field, 24sp, for onboarding only (the check itself never asks for typing). */
@Composable
fun ElderTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
) {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        textStyle = MaterialTheme.typography.titleLarge,
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = keyboard,
            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    )
}
