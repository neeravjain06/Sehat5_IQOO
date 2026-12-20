package com.team1032.sehat5.ui.guide

import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R

/** What the popup's heading says, and what is read aloud with it. */
internal data class GuideLine(@StringRes val title: Int, @StringRes val body: Int? = null)

/** [note]: a choice that cannot be done right now, explained in place of the question. */
internal fun lineFor(s: GuideState.Open, note: GuideIntent?): GuideLine = when {
    note == GuideIntent.CALL_FAMILY -> GuideLine(R.string.guide_call, R.string.guide_demo_call)
    note == GuideIntent.DOCTOR_SHEET -> GuideLine(R.string.guide_doctor, R.string.guide_no_sheet_yet)
    s.listening -> GuideLine(R.string.guide_listen_title, R.string.guide_listen_hint)
    s.tapsOnly -> GuideLine(R.string.guide_taps_title)
    s.unsure -> GuideLine(R.string.guide_unsure_title, R.string.guide_unsure_body)
    s.more -> GuideLine(R.string.guide_more_question)
    else -> GuideLine(R.string.guide_question)
}

@StringRes
internal fun labelFor(i: GuideIntent): Int = when (i) {
    GuideIntent.CHECK -> R.string.guide_check
    GuideIntent.MEDICINES -> R.string.guide_medicines
    GuideIntent.RESULTS -> R.string.guide_results
    GuideIntent.CALL_FAMILY -> R.string.guide_call
    GuideIntent.STRIP_DATE -> R.string.guide_strip
    GuideIntent.REMINDER_TIMES -> R.string.guide_times
    GuideIntent.DOCTOR_SHEET -> R.string.guide_doctor
    GuideIntent.SETTINGS -> R.string.guide_settings
    GuideIntent.PEOPLE -> R.string.guide_people
    GuideIntent.REFERRALS -> R.string.guide_referrals
}

/**
 * The speech bubble with the choices. The heading and the mic stay put; only the choices scroll, so a large
 * font or a small phone never pushes Close or the mic off the screen.
 * [mic]: false in English, where the app is tap-only.
 */
@Composable
internal fun GuidePopup(
    state: GuideState.Open, choices: GuideChoices, line: GuideLine, mic: Boolean, tailFromEdge: Dp, onRight: Boolean,
    onChoose: (GuideIntent) -> Unit, onMore: (Boolean) -> Unit, onTalk: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
) {
    val c = LocalGuideColors.current
    val lipDepth = 7.dp
    Column(
        modifier.fillMaxWidth()
            .raised(RoundedCornerShape(34.dp), c.panel, c.panelLip, c.shade, c.edge, lipDepth, lift = 18.dp)
            .drawBehind {
                // The tail points at the bear: the lip first, then the panel over it.
                val x = tailFromEdge.toPx().let { if (onRight) size.width - it else it }
                fun tail(dy: Float, color: Color) = drawPath(Path().apply {
                    moveTo(x - 21.dp.toPx(), size.height - 6.dp.toPx() + dy)
                    lineTo(x + 21.dp.toPx(), size.height - 6.dp.toPx() + dy)
                    lineTo(x, size.height + 18.dp.toPx() + dy)
                    close()
                }, color)
                tail(lipDepth.toPx(), c.panelLip)
                tail(0f, c.panel)
            }
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 70.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite; heading() }) {
                Text(stringResource(line.title), style = GuideTitle, color = c.ink)
                line.body?.let { Text(stringResource(it), style = GuideBody, color = c.ink) }
            }
            val close = stringResource(R.string.guide_close)
            Pressable(onClose, RoundedCornerShape(20.dp), Modifier.size(64.dp).semantics { contentDescription = close }) {
                Icon(GuideIcons.Close, null, Modifier.size(28.dp), tint = c.ink)
            }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = if (mic) 6.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            (if (state.more) choices.more else choices.first).forEach { i -> ChoiceRow(GuideIcons.of(i), stringResource(labelFor(i))) { onChoose(i) } }
            if (state.more) LinkRow(GuideIcons.Back, stringResource(R.string.guide_back)) { onMore(false) }
            // While they are speaking or trying again, the mic matters more than further choices.
            else if (!state.listening && !(state.unsure && !state.tapsOnly)) LinkRow(GuideIcons.More, stringResource(R.string.guide_more)) { onMore(true) }
        }
        if (mic && !state.more && !state.tapsOnly) MicButton(state, onTalk)
    }
}

@Composable
private fun ChoiceRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalGuideColors.current
    Pressable(onClick, RoundedCornerShape(22.dp), Modifier.fillMaxWidth().heightIn(min = 66.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(c.chip, RoundedCornerShape(15.dp)), Alignment.Center) {
                Icon(icon, null, Modifier.size(28.dp), tint = Color.White)
            }
            Text(label, Modifier.weight(1f), style = GuideLabel, color = c.ink)
            Icon(GuideIcons.Go, null, Modifier.size(22.dp), tint = c.ink)
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalGuideColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = c.ink)
        Text(label, style = GuideLabel.copy(textDecoration = TextDecoration.Underline), color = c.ink)
    }
}

@Composable
private fun MicButton(state: GuideState.Open, onClick: () -> Unit) {
    val c = LocalGuideColors.current
    Pressable(onClick, CircleShape, Modifier.fillMaxWidth().heightIn(min = 70.dp), Brush.verticalGradient(listOf(c.coralTop, c.coral)), c.coralLip, Color.White.copy(alpha = 0.35f)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (state.listening) Bars(c.onCoral) else Icon(GuideIcons.Mic, null, Modifier.size(28.dp), tint = c.onCoral)
            Text(stringResource(if (state.listening) R.string.guide_listening else if (state.unsure) R.string.guide_talk_again else R.string.guide_talk), style = GuideLabel, color = c.onCoral)
        }
    }
}

/** Moving bars while the mic is open, so it is always visible that the phone is listening. */
@Composable
private fun Bars(color: Color) {
    val t = rememberInfiniteTransition(label = "bars")
    Row(Modifier.height(40.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        listOf(14, 28, 40, 24, 34, 16).forEachIndexed { i, h ->
            val s by t.animateFloat(1f, 0.45f, infiniteRepeatable(tween(330 + i * 40), RepeatMode.Reverse), label = "bar$i")
            Box(Modifier.width(8.dp).height(h.dp).graphicsLayer { scaleY = s }.background(color, CircleShape))
        }
    }
}

/** A raised button that sinks onto its lip when pressed. At least as big as [modifier] says (64dp or more, rule 7). */
@Composable
internal fun Pressable(
    onClick: () -> Unit, shape: Shape, modifier: Modifier = Modifier,
    fill: Brush? = null, lip: Color? = null, edge: Color? = null, content: @Composable RowScope.() -> Unit,
) {
    val c = LocalGuideColors.current
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val down by animateDpAsState(if (pressed) 4.dp else 0.dp, tween(90), label = "press")
    Row(
        modifier.offset(y = down)
            .raised(shape, fill ?: Brush.verticalGradient(listOf(c.card, c.card)), lip ?: c.cardLip, c.shade, edge ?: c.edge, depth = 5.dp - down, lift = 6.dp - down)
            .clickable(touch, indication = null, role = Role.Button, onClick = onClick),
        Arrangement.Center, Alignment.CenterVertically, content,
    )
}
