package com.team1032.sehat5.ui.link

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Sehat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_FILE = 20 * 1024 * 1024

/** The file's bytes, or null if it can't be read or is bigger than [MAX_FILE] (the rest is never loaded). */
internal fun readUpdateFile(ctx: Context, uri: Uri): ByteArray? = runCatching {
    ctx.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > MAX_FILE) return@use null
            out.write(buf, 0, n)
        }
        out.toByteArray()
    }
}.getOrNull()

private enum class Stage { IDLE, READING, CODE, DONE }

/**
 * ASHA phone: an update file from an elder's phone adds or refreshes that person on her list. Her own visit
 * checks stay (LinkMerge). A known code imports at once; an unknown one is asked for once. Drawn over the app
 * while it runs; nothing shows when idle. [onAdded] runs after a successful import, when the ASHA closes the
 * confirmation: true = she asked to see the (now active) person's results, false = done.
 */
@Composable
fun AshaIncoming(c: AppContainer, uri: Uri?, onHandled: () -> Unit, onAdded: (seeResults: Boolean) -> Unit = {}) {
    val vm: ViewerViewModel = viewModel(key = "asha_incoming") { ViewerViewModel(c, single = false) }
    val ctx = LocalContext.current
    var stage by remember { mutableStateOf(Stage.IDLE) }
    var doneId by remember { mutableStateOf<Long?>(null) }
    val msg by vm.message.collectAsState()
    val pending by vm.pending.collectAsState()
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        vm.clearMessage(); doneId = null; stage = Stage.READING
        val bytes = withContext(Dispatchers.IO) { readUpdateFile(ctx, uri) }
        vm.onFilePicked(bytes, onNeedCode = { stage = Stage.CODE }, onImported = { doneId = it; stage = Stage.DONE })
        onHandled()
    }
    OpenSentSheet(c, vm)
    if (stage == Stage.IDLE) return
    val close = { vm.clearMessage(); stage = Stage.IDLE }
    BackHandler { val added = stage == Stage.DONE; close(); if (added) onAdded(false) }
    when {
        // Not an update, wrong code, already have it, or this person stopped sharing here: say so once.
        msg != null && (stage == Stage.READING || (stage == Stage.CODE && pending == null)) -> MessageScreen(msg!!, close)
        stage == Stage.READING -> Box(Modifier.fillMaxSize().background(Sehat.colors.background))
        stage == Stage.CODE -> EnterCodeScreen(msg, onNext = { t -> vm.onCode(t) { doneId = it; stage = Stage.DONE } }, onBack = close)
        else -> AddedScreen(c, doneId, onResults = { close(); onAdded(true) }, onDone = { close(); onAdded(false) })
    }
}

@Composable
private fun MessageScreen(message: Int, onOk: () -> Unit) {
    val title = stringResource(R.string.asha_incoming_title)
    val body = stringResource(message)
    ElderScreen(title = title, speak = "$title. $body", onBack = onOk, primary = stringResource(R.string.done) to onOk) {
        Para(body)
    }
}

@Composable
private fun AddedScreen(c: AppContainer, personId: Long?, onResults: () -> Unit, onDone: () -> Unit) {
    val name by produceState<String?>(null, personId) { value = personId?.let { c.health.person(it)?.name } }
    val n = name ?: ""
    val title = stringResource(R.string.asha_added_title, n)
    val body = stringResource(R.string.asha_added_body, n)
    ElderScreen(
        title = title, speak = if (name != null) "$title. $body" else null, onBack = onDone,
        primary = stringResource(R.string.viewer_see_results) to onResults,
        secondary = stringResource(R.string.done) to onDone,
    ) {
        Para(body)
        Para(stringResource(R.string.screening_disclaimer))
    }
}
