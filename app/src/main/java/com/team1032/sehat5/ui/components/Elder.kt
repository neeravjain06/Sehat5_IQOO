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
 * Pill button, 64dp tall. Filled = the one main action (coral, navy text); [outlined] = secondary.
 * [compact]: less side padding, for rows of several short buttons (e.g. the weight picker), so labels stay on one line.
 * [leading]: optional small icon drawn before the label (e.g. [PlayIcon]).
 */
@Composable
fun BigButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, outlined: Boolean = false,
    enabled: Boolean = true, compact: Boolean = false, leading: (@Composable () -> Unit)? = null,
    /** false: as wide as the label (small buttons inside card rows). */
    fill: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = Pill,
    /** Destructive action (withdraw, delete): red, white text. Red is used for nothing else but STOP. */
    danger: Boolean = false,
) {
    val c = Sehat.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val bg = when {
        danger -> if (pressed) c.stopPressed else c.stop
        outlined -> if (pressed) c.pressed else Color.Transparent
        !enabled -> c.chip
        pressed -> c.accentPressed
        else -> c.accent
    }
    val ink = when { danger -> Color.White; !enabled -> c.muted; outlined -> c.heading; else -> c.onAccent }
    Surface(
        onClick = onClick, enabled = enabled, interactionSource = src,
        modifier = modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier).heightIn(min = 56.dp).pressScale(pressed),
        shape = shape, color = bg, contentColor = ink,
        border = if (outlined) BorderStroke(2.dp, if (enabled) c.heading else c.outline) else null,
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 4.dp else 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            // One line only for compact rows (short labels like "−½"); normal buttons wrap so long Hindi labels are never cut.
            Text(label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = if (compact) 1 else Int.MAX_VALUE)
        }
    }
}

/** Tertiary action ("Not now", "Cancel"): bold underlined text, still a 56dp target. */
@Composable
fun ElderLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, underline: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Surface(
        onClick = onClick, interactionSource = src, shape = Pill,
        color = if (pressed) Sehat.colors.pressed else Color.Transparent, contentColor = Sehat.colors.heading,
        modifier = modifier.heightIn(min = 56.dp),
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
fun ChoiceTile(label: String, selected: Boolean, onClick: () -> Unit, sub: String? = null, modifier: Modifier = Modifier, chip: Boolean = false) {
    val c = Sehat.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Surface(
        onClick = onClick, interactionSource = src,
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp).pressScale(pressed)
            .semantics { this.selected = selected },
        shape = Card,
        color = when { selected -> c.accent; pressed -> c.pressed; else -> c.surface },
        contentColor = if (selected) c.onAccent else c.heading,
        border = BorderStroke(2.dp, if (selected) c.accent else c.outline),
    ) {
        // chip: short centred label in a row of several (e.g. Female / Male / Other).
        Column(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = if (chip) 4.dp else 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = if (chip) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Text(label, style = MaterialTheme.typography.titleLarge, textAlign = if (chip) TextAlign.Center else TextAlign.Start)
            sub?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = if (selected) c.onAccent else c.muted) }
        }
    }
}

/** Shown on every screen while demo data is on (COMPLIANCE §4). */
@Composable
fun DemoBanner(modifier: Modifier = Modifier) {
    // [modifier] goes inside the fill, so statusBarsPadding() keeps the banner colour behind the clock.
    Surface(color = Sehat.colors.chip, contentColor = Sehat.colors.heading, modifier = Modifier.fillMaxWidth()) {
        Box(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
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
