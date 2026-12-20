package com.team1032.sehat5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.theme.Sehat

/** White card, 24dp corners, 2dp outline. Holds [ElderRow]s, which draw their own dividers. */
@Composable
fun ElderCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(), shape = Card, color = Sehat.colors.surface,
        contentColor = Sehat.colors.onBackground, border = BorderStroke(2.dp, Sehat.colors.outline),
    ) { Column(content = content) }
}

/**
 * One row of an [ElderCard], 72dp or taller. [divider]: draw the 2dp line above (false for the first row).
 * [onClick] makes the whole row tappable; [trailing] holds a status, a time or a small button.
 */
@Composable
fun ElderRow(
    label: String,
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    bold: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = Sehat.colors
    if (divider) HorizontalDivider(thickness = 2.dp, color = c.outline)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                label, Modifier.weight(1f),
                style = if (bold) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                color = if (bold) c.heading else c.onBackground,
            )
            trailing?.invoke(this)
        }
    }
    if (onClick == null) Box(modifier) { body() }
    else Surface(onClick = onClick, interactionSource = src, color = if (pressed) c.pressed else Color.Transparent, modifier = modifier) { body() }
}

/** Soft note (replaces the old lemon box): bold first line, plain body, no border. */
@Composable
fun NoteBox(title: String?, body: String? = null, modifier: Modifier = Modifier, extra: (@Composable ColumnScope.() -> Unit)? = null) {
    Surface(modifier.fillMaxWidth(), shape = Card, color = Sehat.colors.note, contentColor = Sehat.colors.onBackground) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = Sehat.colors.heading) }
            body?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            extra?.invoke(this)
        }
    }
}

/** Small filled badge (status line on Results). Max one "needs attention" badge per screen. */
@Composable
fun Badge(text: String, fill: Color, ink: Color = Color.White) {
    Surface(shape = Pill, color = fill, contentColor = ink) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 2.dp), style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * The frame around every check step: "Step n of N", segmented progress, the always-visible red STOP
 * pill for the helper (rule 3), the step heading and an optional "Hear again" pill.
 */
@Composable
fun StepFrame(index: Int, attempt: Int, total: Int, title: String, onStop: () -> Unit, onRepeat: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = Sehat.colors
    Surface(Modifier.fillMaxSize(), color = c.background, contentColor = c.onBackground) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.step_progress, index + 1, total), style = MaterialTheme.typography.titleMedium, color = c.muted)
                    Segments(done = index + 1, total = total)
                }
                StopPill(onStop)
            }
            // Each step starts at the top, and the second half of a double tap never answers the new step.
            val scroll = key(index, attempt) { rememberScrollState() }
            Column(
                Modifier.weight(1f).ignoreTouchesAtFirst(index, attempt).verticalScroll(scroll).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = c.heading, modifier = Modifier.semantics { heading() })
                if (onRepeat != null) BigButton(stringResource(R.string.hear_again), onRepeat, Modifier.widthIn(max = 260.dp), outlined = true)
                content()
                Box(Modifier.height(8.dp))
            }
        }
    }
}

/** N rounded 8dp segments: the first [done] in Progress, the rest in Outline. */
@Composable
fun Segments(done: Int, total: Int, modifier: Modifier = Modifier) {
    val on = Sehat.colors.progress; val off = Sehat.colors.outline
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val gap = 6.dp.toPx(); val w = (size.width - gap * (total - 1)) / total
        repeat(total) { i ->
            drawRoundRect(if (i < done) on else off, topLeft = androidx.compose.ui.geometry.Offset(i * (w + gap), 0f),
                size = androidx.compose.ui.geometry.Size(w, size.height), cornerRadius = CornerRadius(size.height / 2))
        }
    }
}

/** Red STOP pill, 128 x 72dp. Reserved for stopping the check (rule 3). */
@Composable
fun StopPill(onStop: () -> Unit) {
    val c = Sehat.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Surface(
        onClick = onStop, interactionSource = src, shape = Pill,
        color = if (pressed) c.stopPressed else c.stop, contentColor = Color.White,
        modifier = Modifier.widthIn(min = 128.dp).height(72.dp).pressScale(pressed),
    ) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            StopIcon()
            Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }
}

/** Rounded square, drawn so no icon library is needed. Uses the current content colour. */
@Composable
fun StopIcon(size: Dp = 20.dp) {
    val ink = androidx.compose.material3.LocalContentColor.current
    Box(Modifier.size(size).background(ink, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)))
}

/** Play triangle for "Start check". */
@Composable
fun PlayIcon(size: Dp = 22.dp) {
    val ink = androidx.compose.material3.LocalContentColor.current
    Canvas(Modifier.size(size)) {
        drawPath(Path().apply { moveTo(size.toPx() * 0.15f, 0f); lineTo(size.toPx(), size.toPx() / 2); lineTo(size.toPx() * 0.15f, size.toPx()); close() }, ink)
    }
}

/** Blue panel with a mic while the app listens (room check, spoken answers). */
@Composable
fun ListeningPanel(text: String, modifier: Modifier = Modifier) {
    val c = Sehat.colors
    Surface(modifier.fillMaxWidth(), shape = Card, color = c.panel, contentColor = c.onPanel) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(80.dp).background(c.panelDeep, Card), contentAlignment = Alignment.Center) { MicIcon(c.onPanel) }
            Text(text, style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun MicIcon(ink: Color) = Canvas(Modifier.size(36.dp)) {
    val w = 3.dp.toPx(); val cx = size.width / 2
    drawRoundRect(ink, androidx.compose.ui.geometry.Offset(cx - size.width * 0.17f, 0f), androidx.compose.ui.geometry.Size(size.width * 0.34f, size.height * 0.6f),
        CornerRadius(size.width * 0.17f), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
    drawArc(ink, 0f, 180f, false, androidx.compose.ui.geometry.Offset(cx - size.width * 0.32f, size.height * 0.18f),
        androidx.compose.ui.geometry.Size(size.width * 0.64f, size.height * 0.6f), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
    drawLine(ink, androidx.compose.ui.geometry.Offset(cx, size.height * 0.78f), androidx.compose.ui.geometry.Offset(cx, size.height), w)
}

/** Round tick box (32dp) used in checklists and the consent opt-in. */
@Composable
fun TickBox(on: Boolean) {
    val c = Sehat.colors
    Box(
        Modifier.size(32.dp).background(if (on) c.panel else Color.Transparent, androidx.compose.foundation.shape.CircleShape)
            .border(2.dp, c.heading, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (on) Text("✓", color = c.onPanel, style = MaterialTheme.typography.labelLarge) }
}

/** A card row the helper ticks: label left, [TickBox] right; the whole row is the 72dp target. */
@Composable
fun CheckRow(label: String, on: Boolean, divider: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Sehat.colors
    if (divider) HorizontalDivider(thickness = 2.dp, color = c.outline)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .toggleable(value = on, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = c.onBackground)
        TickBox(on)
    }
}

/**
 * "−  45 cm  +" in a card: round 64dp buttons, big value, small unit. [desc] is what TalkBack reads for the value.
 * [extra]: optional row under it (e.g. half-kilo steps).
 */
@Composable
fun StepperCard(
    value: String, unit: String, desc: String, minusLabel: String, plusLabel: String,
    onMinus: () -> Unit, onPlus: () -> Unit, extra: (@Composable () -> Unit)? = null,
) {
    ElderCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RoundStepButton("−", minusLabel, onMinus)
            // Takes the space between the round buttons; on a narrow phone the unit wraps under the number.
            androidx.compose.foundation.layout.FlowRow(
                Modifier.weight(1f).padding(horizontal = 8.dp).semantics(mergeDescendants = true) { contentDescription = desc },
                horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.Bottom,
            ) {
                Text(value, style = MaterialTheme.typography.displayLarge, color = Sehat.colors.heading)
                Text(" $unit", style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted, modifier = Modifier.align(Alignment.Bottom).padding(bottom = 8.dp))
            }
            RoundStepButton("+", plusLabel, onPlus)
        }
        extra?.let { Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) { it() } }
    }
}

@Composable
fun RoundStepButton(sign: String, label: String, onClick: () -> Unit) = Surface(
    onClick = onClick, shape = androidx.compose.foundation.shape.CircleShape, color = Color.Transparent, contentColor = Sehat.colors.heading,
    border = BorderStroke(2.dp, Sehat.colors.heading), modifier = Modifier.size(64.dp).semantics { contentDescription = label },
) { Box(contentAlignment = Alignment.Center) { Text(sign, style = MaterialTheme.typography.headlineLarge) } }

/**
 * Bottom sheet over a scrim: heading, optional muted line, the actions, then "Cancel" as a link.
 * Back or a tap on the scrim cancels too. Scrolls if the content is taller than the screen.
 */
@Composable
fun ElderDialog(title: String, onDismiss: () -> Unit, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Sehat.colors
    androidx.compose.ui.window.Dialog(onDismiss, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                // Swallow taps on the sheet so only the scrim dismisses.
                Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null) {},
                shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = c.background, contentColor = c.onBackground,
            ) {
                Column(
                    Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).navigationBarsPadding().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.headlineLarge, color = c.heading, modifier = Modifier.semantics { heading() })
                    subtitle?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = c.muted) }
                    content()
                    ElderLink(stringResource(R.string.cancel), onDismiss, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Label left, switch right; the whole 72dp row is the target (the 32dp thumb is only a picture). */
@Composable
fun SwitchRow(label: String, on: Boolean, divider: Boolean = false, onToggle: () -> Unit) {
    val c = Sehat.colors
    if (divider) HorizontalDivider(thickness = 2.dp, color = c.outline)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .toggleable(on, role = androidx.compose.ui.semantics.Role.Switch) { onToggle() }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = c.heading)
        androidx.compose.material3.Switch(
            checked = on, onCheckedChange = null,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = c.accent,
                uncheckedTrackColor = c.chip, uncheckedThumbColor = c.muted, uncheckedBorderColor = c.outline,
            ),
        )
    }
}
