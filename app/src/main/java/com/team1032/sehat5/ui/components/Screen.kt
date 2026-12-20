package com.team1032.sehat5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.theme.LocalSpeaker
import com.team1032.sehat5.ui.theme.Sehat

// Elder-friendly building blocks (CLAUDE.md rule 7): text 24sp or more, targets 64dp or more,
// one main action per screen, and every screen spoken aloud with a "hear again" button.

/**
 * One screen: header row (back, "Setup n of N", hear again), heading, optional muted [subtitle],
 * a scrolling body and up to two actions pinned at the bottom.
 * [speak] is read aloud when the screen opens (pass null for screens that shouldn't talk).
 * [scene]: draw the mountain scene behind the top.
 * [step]: (n, total) for the setup counter.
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
    subtitle: String? = null,
    step: Pair<Int, Int>? = null,
    /** Draw the mountain scene even without a character (Saving). */
    scene: Boolean = false,
    /** Home only: the theme pull cord. Its presence also moves the title up into the header row. */
    headerExtra: (@Composable () -> Unit)? = null,
    /** Drawn left of the heading (Home: the blob). */
    titleLeading: (@Composable () -> Unit)? = null,
    /** Extra modifier for the main button (the helper marks Start check with it). */
    primaryModifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit,
) {
    val speaker = LocalSpeaker.current
    LaunchedEffect(speak) { if (speak != null) speaker?.say(speak) }
    val c = Sehat.colors
    Surface(Modifier.fillMaxSize(), color = c.background, contentColor = c.onBackground) {
        // imePadding: the action buttons ride above the keyboard instead of hiding behind it
        // (found on the emulator: "Next" was covered while typing the age).
        // Hero screens draw the sky behind the status bar; the rest keep it as a fixed gap so text never scrolls under the clock.
        Column(Modifier.fillMaxSize().then(if (!scene) Modifier.statusBarsPadding() else Modifier).navigationBarsPadding().imePadding()) {
            topBanner?.invoke()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val head: @Composable () -> Unit = {
                    Column(
                        Modifier.then(if (scene && topBanner == null) Modifier.statusBarsPadding() else Modifier)
                            .padding(start = 20.dp, end = 20.dp, top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (headerExtra != null) {
                            // Home: the title shares the top row with the cord and speaker instead of dropping below the cord.
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.weight(1f).padding(top = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    titleLeading?.invoke()
                                    Text(title, style = MaterialTheme.typography.headlineLarge, color = c.heading, modifier = Modifier.semantics { heading() })
                                }
                                if (speak != null) SpeakButton(speak)
                                headerExtra()
                            }
                        } else {
                            HeaderRow(onBack, step, speak)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                titleLeading?.invoke()
                                Text(title, style = MaterialTheme.typography.headlineLarge, color = c.heading, modifier = Modifier.semantics { heading() })
                            }
                        }
                    }
                }
                if (scene) {
                    Box(Modifier.fillMaxWidth()) {
                        MountainHeader()
                        head()
                    }
                    Spacer(Modifier.height(8.dp))
                } else head()
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    subtitle?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = c.muted) }
                    body()
                }
            }
            if (primary != null || secondary != null) Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                primary?.let { (label, action) -> BigButton(label, action, primaryModifier, enabled = primaryEnabled) }
                secondary?.let { (label, action) -> BigButton(label, action, outlined = true) }
            }
        }
    }
}

/** Back square, setup counter, and a speaker square that repeats the screen (rule 7: every screen speakable). */
@Composable
private fun HeaderRow(onBack: (() -> Unit)?, step: Pair<Int, Int>?, speak: String?) {
    if (onBack == null && step == null && speak == null) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (onBack != null) SquareButton(stringResource(R.string.back), onBack) { Chevron() }
        Text(
            step?.let { stringResource(R.string.setup_step, it.first, it.second) } ?: "",
            Modifier.weight(1f).align(Alignment.CenterVertically), style = MaterialTheme.typography.titleMedium, color = Sehat.colors.muted,
        )
        if (speak != null) SpeakButton(speak)
    }
}

/** "Hear again": a smaller square than Back, since it sits beside the title. */
@Composable
private fun SpeakButton(speak: String) {
    val speaker = LocalSpeaker.current
    SquareButton(stringResource(R.string.hear_again), { speaker?.say(speak) }, size = 48.dp) { SpeakerIcon() }
}

/** 64dp outlined square for icon-only actions; [label] is what TalkBack reads. */
@Composable
fun SquareButton(label: String, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 52.dp, icon: @Composable () -> Unit) {
    Surface(
        onClick = onClick, shape = Card, color = Sehat.colors.surface, contentColor = Sehat.colors.heading,
        border = BorderStroke(2.dp, Sehat.colors.outline),
        modifier = Modifier.size(size).semantics { contentDescription = label },
    ) { Box(contentAlignment = Alignment.Center) { icon() } }
}

@Composable
private fun Chevron() {
    val ink = Sehat.colors.heading
    Canvas(Modifier.size(20.dp)) {
        val w = 3.dp.toPx()
        drawLine(ink, Offset(size.width * 0.65f, size.height * 0.1f), Offset(size.width * 0.3f, size.height / 2), w, StrokeCap.Round)
        drawLine(ink, Offset(size.width * 0.3f, size.height / 2), Offset(size.width * 0.65f, size.height * 0.9f), w, StrokeCap.Round)
    }
}

/** Points right (row "opens"): the back chevron mirrored. */
@Composable
fun ChevronRight(ink: androidx.compose.ui.graphics.Color = Sehat.colors.heading) {
    Canvas(Modifier.size(20.dp)) {
        val w = 3.dp.toPx()
        drawLine(ink, Offset(size.width * 0.35f, size.height * 0.1f), Offset(size.width * 0.7f, size.height / 2), w, StrokeCap.Round)
        drawLine(ink, Offset(size.width * 0.7f, size.height / 2), Offset(size.width * 0.35f, size.height * 0.9f), w, StrokeCap.Round)
    }
}
