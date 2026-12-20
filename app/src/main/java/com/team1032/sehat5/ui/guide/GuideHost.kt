package com.team1032.sehat5.ui.guide

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.ui.theme.LocalSpeaker
import com.team1032.sehat5.ui.theme.Sehat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

private const val LISTEN_MS = 7_000L
/** Screens fade in over about this long; pointing or placing the bear earlier would use the old positions. */
private const val SETTLE_MS = 450L

/**
 * The floating helper, laid over [content] (the app's screens). It works on its own state only: it opens
 * screens through [onGo], points at a button, or opens the dialler through [onCall]. It is off ([visible])
 * on every screen not in [Guide.SCREENS], so it can never disturb a test or sit near STOP.
 * [mic]: the app hears Hindi only, so English gets taps alone. [hasChecks]: the doctor sheet exists only after a check.
 */
@Composable
fun GuideHost(
    route: String?, visible: Boolean, asha: Boolean, family: GuideFamily, asr: Asr, mic: Boolean,
    onGo: (String) -> Unit, onCall: (String) -> Unit, modifier: Modifier = Modifier, hasChecks: Boolean = true,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val speaker = LocalSpeaker.current
    val targets = remember { GuideTargets() }
    var state by remember { mutableStateOf<GuideState>(GuideState.Closed) }
    var note by remember { mutableStateOf<GuideIntent?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var scrolls by remember { mutableIntStateOf(0) }
    val choices = remember(asha, family) { Guide.choices(asha, family != GuideFamily.None) }
    val open = state as? GuideState.Open

    fun close() { if (state != GuideState.Closed) { state = GuideState.Closed; note = null; speaker?.stop() } }
    fun choose(i: GuideIntent) {
        // Explain instead of going nowhere: no real call on demo data, no sheet before the first check.
        if ((i == GuideIntent.CALL_FAMILY && family == GuideFamily.Demo) || (i == GuideIntent.DOCTOR_SHEET && !hasChecks)) { state = GuideState.Open(); note = i; return }
        val (next, action) = state.choose(i)
        state = next; note = null
        if (action != null) speaker?.stop()
        when (action) {
            is GuideAction.Go -> onGo(action.route)
            GuideAction.CallFamily -> (family as? GuideFamily.Number)?.let { onCall(it.phone) }
            null -> Unit
        }
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> state = if (ok) state.listen() else state.micRefused() }
    fun talk() {
        note = null
        speaker?.stop()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) state = state.listen()
        else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    val chooseNow by rememberUpdatedState(::choose)
    LaunchedEffect(open?.listening) {
        if (open?.listening != true) return@LaunchedEffect
        val hit = GuideWords.match(asr.listen(GuideWords.GRAMMAR, LISTEN_MS).text, choices.all)
        if (hit != null) chooseNow(hit) else state = state.notUnderstood()
    }
    LaunchedEffect(route, visible) { if (!visible) close() else state = state.movedTo(route) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { close() }  // never listen or wait open in the background
    targets.onPressed = { if ((state as? GuideState.Pointing)?.target == it) close() }

    // Read the heading aloud whenever it changes, but never over an open mic.
    val line = open?.let { lineFor(it, note) }
    val spoken = line?.let { listOfNotNull(stringResource(it.title), it.body?.let { b -> stringResource(b) }).joinToString(". ") }
    LaunchedEffect(line) { if (line != null && open?.listening == false && spoken != null) speaker?.say(spoken) }

    CompositionLocalProvider(LocalGuideTargets provides targets, LocalGuideColors provides guideColors(Sehat.colors)) {
        val scrolled = remember { object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { if (consumed.y != 0f) scrolls++; return Offset.Zero }
        } }
        BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
            // While the popup is open, TalkBack reads only the popup.
            Box(Modifier.fillMaxSize().nestedScroll(scrolled).then(if (open != null) Modifier.clearAndSetSemantics { } else Modifier)) { content() }
            if (!visible) return@BoxWithConstraints

            val density = LocalDensity.current
            val typing = WindowInsets.ime.getBottom(density) > 0
            val pointing = state as? GuideState.Pointing
            val lit = litTarget(targets, pointing?.takeIf { it.route == route }?.target)
            val insets = WindowInsets.safeDrawing
            val place = rememberBearPlace(
                width = constraints.maxWidth.toFloat(), height = constraints.maxHeight.toFloat(),
                topInset = insets.getTop(density).toFloat(), bottomInset = insets.getBottom(density).toFloat(), origin = origin,
                route = route, scrolls = scrolls, resting = open == null && lit == null && !typing,
            )

            AnimatedVisibility(open != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
                Box(Modifier.fillMaxSize().background(LocalGuideColors.current.scrim).clickable(remember { MutableInteractionSource() }, null) { close() }.guideOwn().clearAndSetSemantics { })
            }
            var shown by remember { mutableStateOf(GuideState.Open()) }
            if (open != null) shown = open
            val corner = TransformOrigin(if (place.onRight) 0.84f else 0.16f, 1.06f)
            AnimatedVisibility(
                open != null, Modifier.align(Alignment.BottomCenter).guideOwn(),
                enter = scaleIn(tween(380, easing = Pop), 0.12f, corner) + fadeIn(tween(160)), exit = scaleOut(tween(200), 0.12f, corner) + fadeOut(tween(180)),
            ) {
                GuidePopup(
                    shown, choices, lineFor(shown, note), mic, tailFromEdge = 53.dp, onRight = place.onRight,
                    onChoose = ::choose, onMore = { note = null; state = state.showMore(it) }, onTalk = ::talk, onClose = ::close,
                    modifier = Modifier.windowInsetsPadding(insets).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = BEAR_OPEN + 34.dp),
                )
            }
            if (lit == null && !typing) FloatingBear(place, faceFor(state), open != null) { if (open != null) close() else state = state.open() }

            if (pointing != null && lit != null) {
                val text = stringResource(pointLine(pointing.target))
                LaunchedEffect(pointing) { speaker?.say(text) }
                GuidePointer(lit.translate(-origin.x, -origin.y), text, onHear = { speaker?.say(text) }, onClose = ::close, modifier = Modifier.guideOwn())
            }
            BackHandler(open != null || lit != null) { close() }
        }
    }
}

/**
 * The button to light up, once it is on screen, scrolled clear and no longer moving. Null until then, for
 * example while the medicines screen still shows its own notice first.
 */
@Composable
private fun litTarget(targets: GuideTargets, target: GuideTarget?): Rect? {
    val spot = target?.let { targets.spots[it] }
    var ready by remember(spot) { mutableStateOf(false) }
    val density = LocalDensity.current
    LaunchedEffect(spot) {
        if (spot == null) return@LaunchedEffect
        delay(SETTLE_MS)
        val b = snapshotFlow { spot.bounds }.first { it != null }!!
        // Ask for room above (the bubble) and below (the buttons), not just the button itself.
        with(density) { spot.bring.bringIntoView(Rect(0f, -190.dp.toPx(), b.width, b.height + 110.dp.toPx())) }
        snapshotFlow { spot.bounds }.collectLatest { delay(120); ready = true }
    }
    return if (ready) spot?.bounds else null
}
