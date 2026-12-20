package com.team1032.sehat5.ui

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.team1032.sehat5.ui.guide.Guide
import com.team1032.sehat5.ui.guide.GuideHost
import com.team1032.sehat5.ui.guide.dialFamily
import com.team1032.sehat5.ui.guide.guideTo
import com.team1032.sehat5.ui.guide.rememberGuideFamily
import com.team1032.sehat5.App
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.MainActivity
import com.team1032.sehat5.R
import com.team1032.sehat5.check.CheckViewModel
import com.team1032.sehat5.core.data.toModel
import com.team1032.sehat5.ui.check.CheckScreen
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.DemoBanner
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.consent.ConsentScreen
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.ui.asha.FromPhoneConnectedScreen
import com.team1032.sehat5.ui.asha.FromPhoneListScreen
import com.team1032.sehat5.ui.asha.FromPhoneNoticeScreen
import com.team1032.sehat5.ui.asha.PeopleScreen
import com.team1032.sehat5.ui.asha.ReferralScreen
import com.team1032.sehat5.ui.asha.ReferralViewModel
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.ui.home.HomeScreen
import com.team1032.sehat5.ui.link.EnterCodeScreen
import com.team1032.sehat5.ui.link.FamilyLinkScreen
import com.team1032.sehat5.ui.link.ViewerViewModel
import com.team1032.sehat5.ui.link.shareUpdate
import com.team1032.sehat5.ui.meds.MedicineTimeScreen
import com.team1032.sehat5.ui.meds.MedicinesScreen
import com.team1032.sehat5.ui.meds.MedsViewModel
import com.team1032.sehat5.ui.meds.ReminderTimesScreen
import com.team1032.sehat5.ui.meds.ScanScreen
import com.team1032.sehat5.ui.meds.StripCheckScreen
import com.team1032.sehat5.ui.meds.TodayMeds
import com.team1032.sehat5.ui.results.ResultsScreen
import com.team1032.sehat5.ui.results.ResultsViewModel
import com.team1032.sehat5.ui.onboarding.OnboardingFlow
import com.team1032.sehat5.ui.onboarding.OnboardingViewModel
import com.team1032.sehat5.ui.settings.Confirm
import com.team1032.sehat5.ui.settings.ContactScreen
import com.team1032.sehat5.ui.settings.SettingsScreen
import com.team1032.sehat5.ui.settings.YourDataScreen
import com.team1032.sehat5.ui.settings.YourDataViewModel
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

@Composable
fun container(): AppContainer = (LocalContext.current.applicationContext as App).container

/** [pendingMed]: (slot, day) from a tapped medicine reminder; opens the medicine-time screen once. */
@Composable
fun AppNav(
    pendingMed: Pair<Int, Int>? = null, onMedHandled: () -> Unit = {},
    pendingUpdate: android.net.Uri? = null, onUpdateHandled: () -> Unit = {},
) {
    // Sunrise launch screen once per app start (kept across a language switch); a medicine reminder goes straight in.
    var launched by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(pendingMed != null || pendingUpdate != null) }
    androidx.compose.animation.Crossfade(launched, androidx.compose.ui.Modifier.fillMaxSize(), androidx.compose.animation.core.tween(400), label = "launch") { done ->
        if (!done) com.team1032.sehat5.ui.launch.LaunchScreen(onDone = { launched = true }) else AppMain(pendingMed, onMedHandled, pendingUpdate, onUpdateHandled)
    }
}

@Composable
private fun AppMain(pendingMed: Pair<Int, Int>?, onMedHandled: () -> Unit, pendingUpdate: android.net.Uri?, onUpdateHandled: () -> Unit) {
    val c = container()
    val app: AppViewModel = viewModel { AppViewModel(c) }
    val settings by app.settings.collectAsState()
    val person by app.person.collectAsState()
    val lastCheckAt by app.lastCheckAt.collectAsState()
    val s = settings ?: return Box(Modifier.fillMaxSize())  // settings still loading

    // finish() saves and flips `onboarded` at once; the flow stays up until "All set" is dismissed (found 20 Dec:
    // the Done screen never showed on first run).
    val ob: OnboardingViewModel = viewModel { OnboardingViewModel(c) }
    val obState by ob.state.collectAsState()
    if (!s.onboarded || obState.step == com.team1032.sehat5.ui.onboarding.ObStep.DONE) {
        OnboardingFlow(ob, onFinished = ob::closeDone)
        return
    }
    // An update file opened from another app waits through onboarding, then goes to whoever can take it.
    if (s.viewer) { com.team1032.sehat5.ui.link.ViewerNav(c, s, person, incoming = pendingUpdate, onIncomingHandled = onUpdateHandled); return }
    if (s.mode != Mode.ASHA) com.team1032.sehat5.ui.link.ElderPhoneIncoming(pendingUpdate, onUpdateHandled)
    val p = person ?: return Box(Modifier.fillMaxSize())
    // ASHA phone: an update file picked inside the app goes the same way as one opened from WhatsApp/Files.
    var pickedUpdate by remember { mutableStateOf<android.net.Uri?>(null) }

    val nav = rememberNavController()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val demo = s.demoMode || p.isDemo
    val withdrawn = p.withdrawnAt != null
    val export: () -> Unit = { scope.launch { ctx.startActivity(c.dataRights.exportIntent(c.health, System.currentTimeMillis())) } }
    val deleteAll: () -> Unit = { scope.launch { c.dataRights.deleteAll(); restartApp(ctx as Activity) } }
    LaunchedEffect(pendingMed, withdrawn) {
        // After "stop using my data" only the withdrawn home is left; no check, results or medicine screen stays open.
        if (withdrawn) nav.popBackStack("home", inclusive = false)
        pendingMed?.let { (slot, day) -> if (!withdrawn) nav.go("medtime/$slot/$day"); onMedHandled() }
    }
    // COMPLIANCE §4: while demo data is on, every screen carries the banner, including the check.
    Column(Modifier.fillMaxSize()) {
    if (demo) DemoBanner(Modifier.statusBarsPadding())
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val family by rememberGuideFamily(c.health, p.id, demo, route)
    Box(Modifier.weight(1f).then(if (demo) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
    GuideHost(
        route = route, visible = Guide.visibleOn(route, withdrawn), asha = s.mode == Mode.ASHA, family = family,
        asr = c.asr, mic = s.language != "en", hasChecks = lastCheckAt != null,
        onGo = nav::guideTo, onCall = { dialFamily(ctx, it) },
        modifier = Modifier.fillMaxSize(),
    ) {
    NavHost(nav, startDestination = "home",
        enterTransition = { com.team1032.sehat5.ui.components.NavMotion.enter }, exitTransition = { com.team1032.sehat5.ui.components.NavMotion.exit },
        popEnterTransition = { com.team1032.sehat5.ui.components.NavMotion.popEnter }, popExitTransition = { com.team1032.sehat5.ui.components.NavMotion.popExit }) {
        composable("home") {
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            if (withdrawn) WithdrawnHome(
                asha = s.mode == Mode.ASHA,
                onAgree = { optIn -> app.reconsent(optIn) },
                onPeople = { nav.go("people") },
                demoOn = s.demoMode, onDemoOff = { app.setDemo(false) },
                onExport = export, onDeleteAll = deleteAll,
            ) else HomeScreen(
                person = p,
                lastCheckAt = lastCheckAt,
                asha = s.mode == Mode.ASHA,
                daysToCheck = if (s.mode == Mode.ASHA) null else com.team1032.sehat5.meds.CheckDue.daysLeft(lastCheckAt, System.currentTimeMillis()),
                onReferrals = { nav.go("referrals") },
                onPeople = { nav.go("people") },
                onMedicines = { nav.go("meds") },
                today = { if (s.mode != Mode.ASHA) TodayMeds(c, p.id) },
                onToggleTheme = {
                    // The cord saves the opposite of what is showing now (system default or an earlier pull).
                    val darkNow = s.darkTheme ?: isSystemDark
                    scope.launch { c.settings.update { it.copy(darkTheme = !darkNow) } }
                },
                onStart = { nav.go("check") },
                onResults = { nav.go("results") },
                onSettings = { nav.go("settings") },
            )
        }
        composable("settings") {
            SettingsScreen(
                demoOn = s.demoMode,
                onDemo = { on -> app.setDemo(on); nav.back("settings") },
                asha = s.mode == Mode.ASHA,
                onMode = { asha -> app.setMode(asha) },
                onResetBaseline = { app.resetBaseline() },
                onContact = { nav.go("contact") },
                onMedicines = { nav.go("meds") },
                onYourData = { nav.go("your_data") },
                elder = s.mode == Mode.FAMILY && !s.viewer,
                onFamilyLink = { nav.go("family_link") },
                checkReminderOn = s.checkReminderOn,
                onCheckReminder = { on -> app.setCheckReminder(on) },
                onBack = { nav.back("settings") },
                onExport = export,
                onWithdraw = { app.withdraw() },
                onDeleteAll = deleteAll,
                onPerformance = { nav.go("performance") },
            )
        }
        composable("your_data") {
            val vm: YourDataViewModel = viewModel { YourDataViewModel(c) }
            YourDataScreen(
                vm,
                onExport = export,
                onBack = { nav.back("your_data") },
            )
        }
        composable("performance") { com.team1032.sehat5.perf.DiagnosticsScreen(c.perf, onBack = { nav.back("performance") }) }
        composable("check") {
            val person = p.toModel()
            val vm: CheckViewModel = viewModel { CheckViewModel(c, person, s) }
            CheckScreen(vm, onExit = { nav.back("check") }, onDone = {
                nav.navigate("results") { popUpTo("home"); launchSingleTop = true }
            })
        }
        composable("meds") {
            val vm: MedsViewModel = viewModel { MedsViewModel(c, p.id) }
            MedicinesScreen(vm, onBack = { nav.back("meds") }, onScan = { nav.go("meds_scan") },
                onStrip = { nav.go("meds_strip") }, onTimes = { nav.go("meds_times") })
        }
        composable("meds_times") { ReminderTimesScreen(c, onBack = { nav.back("meds_times") }) }
        composable("meds_strip") {
            val meds by c.health.observeMedicines(p.id).collectAsState(initial = emptyList())
            StripCheckScreen(meds, onBack = { nav.back("meds_strip") })
        }
        composable("meds_scan") {
            ScanScreen(onAdd = { names, slots ->
                // Only the first tap adds: the second would list every medicine twice.
                if (nav.back("meds_scan")) scope.launch {
                    names.forEach { n -> c.health.addMedicine(MedicineEntity(personId = p.id, name = n.trim(), slots = slots, createdAt = System.currentTimeMillis())) }
                    c.reminders.reschedule()
                }
            }, onBack = { nav.back("meds_scan") })
        }
        composable("medtime/{slot}/{day}") { e ->
            val slot = e.arguments?.getString("slot")?.toIntOrNull() ?: 0
            val day = e.arguments?.getString("day")?.toIntOrNull() ?: 0
            MedicineTimeScreen(c, p.id, p.name, slot, day, onDone = { nav.back("medtime/{slot}/{day}") })
        }
        composable("people") {
            PeopleScreen(c, p.id, onPick = { id -> app.setActive(id); nav.back("people") }, onAdd = { nav.go("add_person") }, onBack = { nav.back("people") },
                onAddFromPhone = { nav.go("from_phone_notice") }, onFromPhone = { nav.go("from_phone") })
        }
        // ASHA: elders who check at home and send updates from their own phone (family link).
        composable("from_phone") {
            FromPhoneListScreen(c, onAdd = { nav.go("from_phone_notice") }, onOpenFile = { pickedUpdate = it }, onBack = { nav.back("from_phone") })
        }
        composable("from_phone_notice") {
            FromPhoneNoticeScreen(onAgree = { nav.go("from_phone_code") }, onBack = { nav.back("from_phone_notice") })
        }
        composable("from_phone_code") {
            val vm: ViewerViewModel = viewModel { ViewerViewModel(c, single = false) }
            val msg by vm.message.collectAsState()
            EnterCodeScreen(msg, onNext = { t -> vm.onConnect(t) { nav.navigate("from_phone_done") { popUpTo("from_phone_notice") { inclusive = true } } } },
                onBack = { nav.back("from_phone_code") })
        }
        composable("from_phone_done") { FromPhoneConnectedScreen(onDone = { nav.back("from_phone_done") }) }
        composable("add_person") {
            val ob: OnboardingViewModel = viewModel { OnboardingViewModel(c, addPerson = true) }
            OnboardingFlow(ob, onFinished = { nav.popBackStack("home", inclusive = false) }, onCancel = { nav.back("add_person") })
        }
        composable("contact") {
            ContactScreen(c, p.id, asha = s.mode == Mode.ASHA, onDone = { nav.back("contact") })
        }
        composable("referrals") {
            val vm: ReferralViewModel = viewModel { ReferralViewModel(c) }
            ReferralScreen(vm, onBack = { nav.back("referrals") })
        }
        composable("results") {
            val person = p.toModel()
            val vm: ResultsViewModel = viewModel { ResultsViewModel(c, person, s.mode) }
            // Re-read the link after each send, so "send these results?" turns back into the plain button.
            var sends by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            val link by produceState<com.team1032.sehat5.core.data.db.LinkEntity?>(null, p.id, sends) { value = if (s.viewer) null else c.health.outgoingLink(p.id) }
            val linked = link != null
            ResultsScreen(vm, onBack = { nav.back("results") },
                onSendUpdate = if (linked) ({ scope.launch { shareUpdate(ctx, c, p.id); sends++ } }) else null,
                onSendSheet = if (linked) ({ lang -> scope.launch { shareUpdate(ctx, c, p.id, sheetLang = lang); sends++ } }) else null,
                updateUnsent = com.team1032.sehat5.link.updateUnsent(lastCheckAt, link?.lastSentAt, linked))
        }
        composable("family_link") {
            FamilyLinkScreen(c, p.id, p.name, onBack = { nav.back("family_link") })
        }
    }
    }
    // Drawn over the app (guide included) while an elder's update is being added; nothing when idle.
    if (s.mode == Mode.ASHA) com.team1032.sehat5.ui.link.AshaIncoming(
        c, pendingUpdate ?: pickedUpdate,
        onHandled = { if (pendingUpdate != null) onUpdateHandled() else pickedUpdate = null },
        // The active person is now the elder whose update came in: any screen about someone else is stale.
        onAdded = { results -> nav.popBackStack("home", inclusive = false); if (results) nav.go("results") },
    )
    }
    }
}

/**
 * After a withdrawal nothing is collected until the person reads the notice and agrees again. The other
 * data rights stay one tap away (copy, delete), and an ASHA can go on to the next person.
 */
@Composable
private fun WithdrawnHome(
    asha: Boolean, onAgree: (Boolean) -> Unit, onPeople: () -> Unit,
    demoOn: Boolean, onDemoOff: () -> Unit, onExport: () -> Unit, onDeleteAll: () -> Unit,
) {
    var reading by remember { mutableStateOf(false) }
    var optIn by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (reading) {
        androidx.activity.compose.BackHandler { reading = false }
        ConsentScreen(
            asha = asha,
            alertsOptIn = optIn,
            onToggleAlerts = { optIn = it },
            onAgree = { onAgree(optIn) },
            onDecline = { reading = false },
        )
        return
    }
    val title = stringResource(R.string.withdrawn_title)
    val body = stringResource(R.string.withdrawn_body)
    ElderScreen(
        title = title, speak = "$title. $body", subtitle = body,
        scene = true,
        primary = stringResource(R.string.withdrawn_agree_again) to { reading = true },
    ) {
        if (asha) BigButton(stringResource(R.string.people_switch), onPeople, outlined = true)
        if (demoOn) BigButton(stringResource(R.string.settings_demo_off), onDemoOff, outlined = true)
        BigButton(stringResource(R.string.settings_export), onExport, outlined = true)
        BigButton(stringResource(R.string.settings_delete), { confirmDelete = true }, outlined = true)
    }
    if (confirmDelete) {
        val speaker = LocalSpeaker.current
        val text = stringResource(R.string.settings_delete_body)
        Confirm(text, stringResource(R.string.settings_delete_confirm), onConfirm = { confirmDelete = false; onDeleteAll() },
            onDismiss = { confirmDelete = false }, onShow = { speaker?.say(text) })
    }
}

/** Delete-all leaves the DB closed and the key gone, so start a fresh process at onboarding. */
internal fun restartApp(activity: Activity) {
    activity.startActivity(
        Intent(activity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )
    activity.finishAffinity()
    exitProcess(0)
}
