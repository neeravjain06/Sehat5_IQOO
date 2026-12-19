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
import com.team1032.sehat5.App
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.MainActivity
import com.team1032.sehat5.R
import com.team1032.sehat5.check.CheckViewModel
import com.team1032.sehat5.core.data.toModel
import com.team1032.sehat5.ui.check.CheckScreen
import com.team1032.sehat5.ui.components.DemoBanner
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.consent.ConsentScreen
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.ui.asha.PeopleScreen
import com.team1032.sehat5.ui.asha.ReferralScreen
import com.team1032.sehat5.ui.asha.ReferralViewModel
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.ui.home.HomeScreen
import com.team1032.sehat5.ui.link.FamilyLinkScreen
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
import com.team1032.sehat5.ui.settings.ContactScreen
import com.team1032.sehat5.ui.settings.SettingsScreen
import com.team1032.sehat5.ui.settings.YourDataScreen
import com.team1032.sehat5.ui.settings.YourDataViewModel
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

@Composable
fun container(): AppContainer = (LocalContext.current.applicationContext as App).container

@Composable
/** [pendingMed]: (slot, day) from a tapped medicine reminder; opens the medicine-time screen once. */
fun AppNav(pendingMed: Pair<Int, Int>? = null, onMedHandled: () -> Unit = {}) {
    val c = container()
    val app: AppViewModel = viewModel { AppViewModel(c) }
    val settings by app.settings.collectAsState()
    val person by app.person.collectAsState()
    val lastCheckAt by app.lastCheckAt.collectAsState()
    val s = settings ?: return Box(Modifier.fillMaxSize())  // settings still loading

    if (!s.onboarded) {
        val ob: OnboardingViewModel = viewModel { OnboardingViewModel(c) }
        OnboardingFlow(ob, onFinished = { /* settings flow flips onboarded and recomposes */ })
        return
    }
    if (s.viewer) { com.team1032.sehat5.ui.link.ViewerNav(c, app, s, person); return }
    val p = person ?: return Box(Modifier.fillMaxSize())

    if (p.withdrawnAt != null) {
        WithdrawnFlow(onAgree = { optIn -> app.reconsent(optIn) }, asha = s.mode == Mode.ASHA)
        return
    }

    val nav = rememberNavController()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val demo = s.demoMode || p.isDemo
    LaunchedEffect(pendingMed) {
        pendingMed?.let { (slot, day) -> nav.navigate("medtime/$slot/$day"); onMedHandled() }
    }
    // COMPLIANCE §4: while demo data is on, every screen carries the banner, including the check.
    Column(Modifier.fillMaxSize()) {
    if (demo) DemoBanner(Modifier.statusBarsPadding())
    NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f).then(if (demo) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
        composable("home") {
            HomeScreen(
                person = p,
                lastCheckAt = lastCheckAt,
                asha = s.mode == Mode.ASHA,
                daysToCheck = if (s.mode == Mode.ASHA) null else com.team1032.sehat5.meds.CheckDue.daysLeft(lastCheckAt, System.currentTimeMillis()),
                onReferrals = { nav.navigate("referrals") },
                onPeople = { nav.navigate("people") },
                onMedicines = { nav.navigate("meds") },
                today = { if (s.mode != Mode.ASHA) TodayMeds(c, p.id) },
                onStart = { nav.navigate("check") },
                onResults = { nav.navigate("results") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("settings") {
            SettingsScreen(
                demoOn = s.demoMode,
                onDemo = { on -> app.setDemo(on); nav.popBackStack() },
                asha = s.mode == Mode.ASHA,
                onMode = { asha -> app.setMode(asha) },
                onResetBaseline = { app.resetBaseline() },
                onContact = { nav.navigate("contact") },
                onMedicines = { nav.navigate("meds") },
                onYourData = { nav.navigate("your_data") },
                elder = s.mode == Mode.FAMILY && !s.viewer,
                onFamilyLink = { nav.navigate("family_link") },
                checkReminderOn = s.checkReminderOn,
                onCheckReminder = { on -> app.setCheckReminder(on) },
                onBack = { nav.popBackStack() },
                onExport = { scope.launch { ctx.startActivity(c.dataRights.exportIntent(c.health, System.currentTimeMillis())) } },
                onWithdraw = { app.withdraw() },
                onDeleteAll = {
                    scope.launch {
                        c.dataRights.deleteAll()
                        restartApp(ctx as Activity)
                    }
                },
            )
        }
        composable("your_data") {
            val vm: YourDataViewModel = viewModel { YourDataViewModel(c) }
            YourDataScreen(
                vm,
                onExport = { scope.launch { ctx.startActivity(c.dataRights.exportIntent(c.health, System.currentTimeMillis())) } },
                onBack = { nav.popBackStack() },
            )
        }
        composable("check") {
            val person = p.toModel()
            val vm: CheckViewModel = viewModel { CheckViewModel(c, person, s) }
            CheckScreen(vm, onExit = { nav.popBackStack() }, onDone = {
                nav.navigate("results") { popUpTo("home") }
            })
        }
        composable("meds") {
            val vm: MedsViewModel = viewModel { MedsViewModel(c, p.id) }
            MedicinesScreen(vm, onBack = { nav.popBackStack() }, onScan = { nav.navigate("meds_scan") },
                onStrip = { nav.navigate("meds_strip") }, onTimes = { nav.navigate("meds_times") })
        }
        composable("meds_times") { ReminderTimesScreen(c, onBack = { nav.popBackStack() }) }
        composable("meds_strip") {
            val meds by c.health.observeMedicines(p.id).collectAsState(initial = emptyList())
            StripCheckScreen(meds, onBack = { nav.popBackStack() })
        }
        composable("meds_scan") {
            ScanScreen(onAdd = { names, slots ->
                scope.launch {
                    names.forEach { n -> c.health.addMedicine(MedicineEntity(personId = p.id, name = n.trim(), slots = slots, createdAt = System.currentTimeMillis())) }
                    c.reminders.reschedule()
                }
                nav.popBackStack()
            }, onBack = { nav.popBackStack() })
        }
        composable("medtime/{slot}/{day}") { e ->
            val slot = e.arguments?.getString("slot")?.toIntOrNull() ?: 0
            val day = e.arguments?.getString("day")?.toIntOrNull() ?: 0
            MedicineTimeScreen(c, p.id, p.name, slot, day, onDone = { nav.popBackStack("home", inclusive = false) })
        }
        composable("people") {
            PeopleScreen(c, p.id, onPick = { id -> app.setActive(id); nav.popBackStack() }, onAdd = { nav.navigate("add_person") }, onBack = { nav.popBackStack() })
        }
        composable("add_person") {
            val ob: OnboardingViewModel = viewModel { OnboardingViewModel(c, addPerson = true) }
            OnboardingFlow(ob, onFinished = { nav.popBackStack("home", inclusive = false) }, onCancel = { nav.popBackStack() })
        }
        composable("contact") {
            ContactScreen(c, p.id, asha = s.mode == Mode.ASHA, onDone = { nav.popBackStack() })
        }
        composable("referrals") {
            val vm: ReferralViewModel = viewModel { ReferralViewModel(c) }
            ReferralScreen(vm, onBack = { nav.popBackStack() })
        }
        composable("results") {
            val person = p.toModel()
            val vm: ResultsViewModel = viewModel { ResultsViewModel(c, person, s.mode) }
            val linked by produceState(false, p.id) { value = !s.viewer && c.health.outgoingLink(p.id) != null }
            ResultsScreen(vm, onBack = { nav.popBackStack() },
                onSendUpdate = if (linked) ({ scope.launch { shareUpdate(ctx, c, p.id) } }) else null)
        }
        composable("family_link") {
            FamilyLinkScreen(c, p.id, p.name, onBack = { nav.popBackStack() })
        }
    }
    }
}

/** After a withdrawal, nothing is collected until the person reads the notice and agrees again. */
@Composable
private fun WithdrawnFlow(onAgree: (Boolean) -> Unit, asha: Boolean) {
    var reading by remember { mutableStateOf(false) }
    var optIn by remember { mutableStateOf(false) }
    if (!reading) {
        val title = stringResource(R.string.withdrawn_title)
        val body = stringResource(R.string.withdrawn_body)
        ElderScreen(
            title = title,
            speak = "$title. $body",
            primary = stringResource(R.string.withdrawn_agree_again) to { reading = true },
        ) { Para(body) }
    } else {
        ConsentScreen(
            asha = asha,
            alertsOptIn = optIn,
            onToggleAlerts = { optIn = it },
            onAgree = { onAgree(optIn) },
            onDecline = { reading = false },
        )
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
