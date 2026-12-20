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
import com.team1032.sehat5.ui.theme.Sehat
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextDecoration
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
    Surface(Modifier.fillMaxSize(), color = Sehat.colors.background, contentColor = Sehat.colors.onBackground) {
        // imePadding: the action buttons ride above the keyboard instead of hiding behind it
        // (found on the emulator: "Next" was covered while typing the age).
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            topBanner?.invoke()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) ElderLink(stringResource(R.string.back), onBack, underline = false) else Spacer(Modifier)
                if (speak != null) ElderLink(stringResource(R.string.hear_again), { speaker?.say(speak) }, underline = false)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Sehat.colors.heading,
                    modifier = Modifier.semantics { heading() },
                )
                body()
                Spacer(Modifier.heightIn(min = 8.dp))
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                primary?.let { (label, action) -> BigButton(label, action, enabled = primaryEnabled) }
                secondary?.let { (label, action) -> BigButton(label, action, outlined = true) }
            }
        }
    }
}

/**
 * Pill button, 64dp tall. Filled = the one main action (coral, navy text); [outlined] = secondary.
 * [compact]: less side padding, for rows of several short buttons (e.g. the weight picker), so labels stay on one line.
 * [leading]: optional small icon drawn before the label (e.g. [PlayIcon]).
 */
@Composable
fun BigButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, outlined: Boolean = false,
    enabled: Boolean = true, compact: Boolean = false, leading: (@Composable () -> Unit)? = null,
) {
    val c = Sehat.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val fill = when {
        outlined -> if (pressed) c.pressed else Color.Transparent
        !enabled -> c.chip
        pressed -> c.accentPressed
        else -> c.accent
    }
    val ink = when { !enabled -> c.muted; outlined -> c.heading; else -> c.onAccent }
    Surface(
        onClick = onClick, enabled = enabled, interactionSource = src,
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp).pressScale(pressed),
        shape = Pill, color = fill, contentColor = ink,
        border = if (outlined) BorderStroke(2.dp, if (enabled) c.heading else c.outline) else null,
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 4.dp else 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            // One line only for compact rows (short labels like "−½"); normal buttons wrap so long Hindi labels are never cut.
            Text(label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = if (compact) 1 else Int.MAX_VALUE)
        }
    }
}

/** Tertiary action ("Not now", "Cancel"): bold underlined text, still a 64dp target. */
@Composable
fun ElderLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, underline: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Surface(
        onClick = onClick, interactionSource = src, shape = Pill,
        color = if (pressed) Sehat.colors.pressed else Color.Transparent, contentColor = Sehat.colors.heading,
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                label, style = MaterialTheme.typography.labelLarge,
                textDecoration = if (underline) TextDecoration.Underline else null,
            )
        }
    }
}

/** A large selectable tile for picking one of a few options (language, mode, yes/no). Selected = coral. */
@Composable
fun ChoiceTile(label: String, selected: Boolean, onClick: () -> Unit, sub: String? = null) {
    val c = Sehat.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Surface(
        onClick = onClick, interactionSource = src,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).pressScale(pressed)
            .semantics { this.selected = selected },
        shape = Card,
        color = when { selected -> c.accent; pressed -> c.pressed; else -> c.surface },
        contentColor = if (selected) c.onAccent else c.heading,
        border = BorderStroke(2.dp, if (selected) c.accent else c.outline),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.Center) {
            Text(label, style = MaterialTheme.typography.titleLarge)
            sub?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = if (selected) c.onAccent else c.muted) }
        }
    }
}

/** Shown on every screen while demo data is on (COMPLIANCE §4). */
@Composable
fun DemoBanner(modifier: Modifier = Modifier) {
    Surface(color = Sehat.colors.chip, contentColor = Sehat.colors.heading, modifier = Modifier.fillMaxWidth().then(modifier)) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.demo_banner), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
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
    val c = Sehat.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.heading)
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onChange,
            textStyle = MaterialTheme.typography.bodyLarge,
            singleLine = true,
            shape = Card,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surface, unfocusedContainerColor = c.surface,
                focusedBorderColor = c.progress, unfocusedBorderColor = c.outline,
                focusedTextColor = c.onBackground, unfocusedTextColor = c.onBackground, cursorColor = c.heading,
            ),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = keyboard,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { contentDescription = label },
        )
    }
}

/** Pill for buttons, badges, chips and STOP; 24dp corners for cards, tiles and fields (UI_HANDOFF "Shape"). */
val Pill = RoundedCornerShape(50)
val Card = RoundedCornerShape(24.dp)

/** Pressed feedback on everything tappable: scale to 0.98. */
fun Modifier.pressScale(pressed: Boolean) = graphicsLayer { val k = if (pressed) 0.98f else 1f; scaleX = k; scaleY = k }
