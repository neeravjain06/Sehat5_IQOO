package com.team1032.sehat5

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Load the Hindi speech model once, off the main thread (TECH_STACK §2). Taps work meanwhile.
        appScope.launch { container.voice.prepare() }
        container.reminders.createChannel()
        container.checkReminder.createChannel()
        appScope.launch { runCatching { container.reminders.reschedule() } }
        appScope.launch { runCatching { container.checkReminder.reschedule() } }
    }
}
