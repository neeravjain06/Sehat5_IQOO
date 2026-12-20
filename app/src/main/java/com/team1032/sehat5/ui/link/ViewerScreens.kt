package com.team1032.sehat5.ui.link

import android.app.Activity
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.AppSettings
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.data.toModel
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.DemoBanner
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.results.ResultsScreen
import com.team1032.sehat5.ui.results.ResultsViewModel
import com.team1032.sehat5.ui.back
import com.team1032.sehat5.ui.go
import com.team1032.sehat5.ui.restartApp
import com.team1032.sehat5.ui.settings.Confirm
import com.team1032.sehat5.ui.settings.SettingsScreen
import com.team1032.sehat5.ui.settings.YourDataScreen
import com.team1032.sehat5.ui.settings.YourDataViewModel
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_FILE = 20 * 1024 * 1024

/** Reads at most [MAX_FILE] bytes; returns null (without loading the rest) if the stream is bigger. */
private fun readCapped(input: java.io.InputStream): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(64 * 1024)
    while (true) {
        val n = input.read(buf)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > MAX_FILE) return null
        out.write(buf, 0, n)
    }
}

/**
 * The family-member phone's whole app: home, enter code, read-only results, settings.
 * [incoming]: an update file tapped in WhatsApp/Files and opened with Sehat5; imported like a picked file.
 */
@Composable
fun ViewerNav(
    c: AppContainer, s: AppSettings, person: PersonEntity?,
    incoming: android.net.Uri? = null, onIncomingHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: ViewerViewModel = viewModel { ViewerViewModel(c) }
    val demo = person?.isDemo == true
    // Picker and "open with" take the same path: read on IO, then the VM asks for the code or imports.
    suspend fun importFrom(uri: android.net.Uri) {
        val bytes = withContext(Dispatchers.IO) {
            runCatching { ctx.contentResolver.openInputStream(uri)?.use { readCapped(it) } }.getOrNull()
        }
        vm.onFilePicked(bytes, onNeedCode = { nav.go("enter_code") }, onImported = {
            nav.popBackStack("viewer_home", inclusive = false)
        })
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { importFrom(uri) }
    }
    OpenSentSheet(c, vm)
    LaunchedEffect(incoming) {
        val uri = incoming ?: return@LaunchedEffect
        vm.clearMessage()
        nav.popBackStack("viewer_home", inclusive = false)  // start from home, whatever screen was open
        importFrom(uri)
        // Only now: clearing [incoming] re-keys this effect and cancels it. onFilePicked already runs in viewModelScope.
        onIncomingHandled()
    }
    val openFile = { vm.clearMessage(); pick.launch(arrayOf("*/*")) }
    Column(Modifier.fillMaxSize()) {
        if (demo) DemoBanner(Modifier.statusBarsPadding())
        NavHost(nav, startDestination = "viewer_home",
            modifier = Modifier.weight(1f).then(if (demo) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier),
        enterTransition = { com.team1032.sehat5.ui.components.NavMotion.enter }, exitTransition = { com.team1032.sehat5.ui.components.NavMotion.exit },
        popEnterTransition = { com.team1032.sehat5.ui.components.NavMotion.popEnter }, popExitTransition = { com.team1032.sehat5.ui.components.NavMotion.popExit }) {
            composable("viewer_home") {
                val msg by vm.message.collectAsState()
                val imports by vm.imports.collectAsState()
                ViewerHomeScreen(c, person, msg, imports, onOpen = openFile, onConnect = { t -> vm.onConnect(t) {} }, onResults = { nav.go("results") },
                    onSettings = { nav.go("settings") },
                    onRemove = { id -> scope.launch { c.health.deletePerson(id); c.settings.update { it.copy(activePersonId = null) } } })
            }
            composable("enter_code") {
                val msg by vm.message.collectAsState()
                EnterCodeScreen(msg, onNext = { t -> vm.onCode(t) { nav.popBackStack("viewer_home", inclusive = false) } },
                    onBack = { vm.clearMessage(); nav.back("enter_code") })
            }
            composable("results") {
                val p = person ?: return@composable
                val rvm: ResultsViewModel = viewModel { ResultsViewModel(c, p.toModel(), s.mode) }
                ResultsScreen(rvm, onBack = { nav.back("results") }, viewer = true)
            }
            composable("settings") {
                SettingsScreen(
                    demoOn = false, onDemo = {}, asha = false, onMode = {}, onResetBaseline = {}, onContact = {},
                    viewer = true,
                    onYourData = { nav.go("your_data") },
                    onBack = { nav.back("settings") },
                    onExport = { scope.launch { ctx.startActivity(c.dataRights.exportIntent(c.health, System.currentTimeMillis())) } },
                    onWithdraw = {},
                    onDeleteAll = { scope.launch { c.dataRights.deleteAll(); restartApp(ctx as Activity) } },
                )
            }
            composable("your_data") {
                val yvm: YourDataViewModel = viewModel { YourDataViewModel(c) }
                YourDataScreen(yvm,
                    onExport = { scope.launch { ctx.startActivity(c.dataRights.exportIntent(c.health, System.currentTimeMillis())) } },
                    onBack = { nav.back("your_data") })
            }
        }
    }
}

@Composable
fun ViewerHomeScreen(
    c: AppContainer, person: PersonEntity?, message: Int?, imports: Int,
    onOpen: () -> Unit, onConnect: (String) -> Unit, onResults: () -> Unit, onSettings: () -> Unit, onRemove: (Long) -> Unit,
) {
    val speaker = LocalSpeaker.current
    var confirm by remember { mutableStateOf(false) }
    val msg = message?.let { stringResource(it) }
    if (person == null) {
        var code by remember { mutableStateOf("") }
        val title = stringResource(R.string.viewer_connect_title)
        val body = stringResource(R.string.viewer_connect_body)
        ElderScreen(title = title, speak = "$title. $body", primary = stringResource(R.string.viewer_connect) to { onConnect(code) }) {
            Para(body)
            ElderTextField(code, { code = it }, stringResource(R.string.viewer_code_label))
            msg?.let { Para(it) }
            BigButton(stringResource(R.string.viewer_settings), onSettings, outlined = true)
            Para(stringResource(R.string.screening_disclaimer))
        }
        return
    }
    if (person.name.isBlank()) {
        val title = stringResource(R.string.viewer_connected_title)
        val body = stringResource(R.string.viewer_connected_body)
        ElderScreen(title = title, speak = "$title. $body", primary = stringResource(R.string.viewer_open_file) to onOpen) {
            Para(body)
            msg?.let { Para(it) }
            BigButton(stringResource(R.string.viewer_remove_short), { confirm = true }, outlined = true)
            BigButton(stringResource(R.string.viewer_settings), onSettings, outlined = true)
            Para(stringResource(R.string.screening_disclaimer))
        }
        if (confirm) {
            val cb = stringResource(R.string.viewer_remove_blank_confirm)
            Confirm(cb, stringResource(R.string.viewer_remove_yes),
                onConfirm = { confirm = false; onRemove(person.id) }, onDismiss = { confirm = false },
                onShow = { speaker?.say(cb) })
        }
        return
    }
    val link by produceState<com.team1032.sehat5.core.data.db.LinkEntity?>(null, person.id, message, imports) { value = c.health.incomingLink(person.id) }
    val ctx = LocalContext.current
    val none = stringResource(R.string.viewer_none)
    val lastCheck by produceState<Long?>(null, person.id, link) {
        value = c.health.history(person.id).maxOfOrNull { it.takenAt }
    }
    fun rel(t: Long?) = t?.let { DateUtils.getRelativeTimeSpanString(it).toString() } ?: none
    val checkLine = stringResource(R.string.viewer_last_check, rel(lastCheck))
    val gotLine = stringResource(R.string.viewer_received, rel(link?.lastImportedAt))
    ElderScreen(
        title = person.name, speak = "${person.name}. $checkLine. $gotLine",
        primary = stringResource(R.string.viewer_see_results) to onResults,
        secondary = stringResource(R.string.viewer_open_new) to onOpen,
    ) {
        Para(checkLine)
        Para(gotLine)
        msg?.let { Para(it) }
        BigButton(stringResource(R.string.viewer_remove, person.name), { confirm = true }, outlined = true)
        BigButton(stringResource(R.string.viewer_settings), onSettings, outlined = true)
        Para(stringResource(R.string.screening_disclaimer))
    }
    if (confirm) {
        val body = stringResource(R.string.viewer_remove_confirm, person.name)
        Confirm(body, stringResource(R.string.viewer_remove_yes),
            onConfirm = { confirm = false; onRemove(person.id) }, onDismiss = { confirm = false },
            onShow = { speaker?.say(body) })
    }
}

@Composable
fun EnterCodeScreen(message: Int?, onNext: (String) -> Unit, onBack: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val title = stringResource(R.string.viewer_code_title)
    ElderScreen(title = title, onBack = onBack, primary = stringResource(R.string.viewer_next) to { onNext(text) }) {
        ElderTextField(text, { text = it }, stringResource(R.string.viewer_code_label))
        message?.let { Para(stringResource(it)) }
    }
}
