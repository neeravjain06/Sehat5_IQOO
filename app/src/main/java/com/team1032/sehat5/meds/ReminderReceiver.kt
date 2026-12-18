package com.team1032.sehat5.meds

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.team1032.sehat5.App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Weekly check due → notification. Medicine alarm fired → notification; "ले ली" on the notification → doses logged; phone restarted → reschedule. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = (context.applicationContext as App).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val slot = intent.getIntExtra(Reminders.EXTRA_SLOT, 0)
                val day = intent.getIntExtra(Reminders.EXTRA_DAY, 0)
                when (intent.action) {
                    Reminders.ACTION_FIRE -> c.reminders.notifyNow(slot, day)
                    Reminders.ACTION_TAKEN -> c.settings.current().activePersonId?.let { c.reminders.markTaken(it, slot, day) }
                    CheckReminder.ACTION_CHECK_DUE -> c.checkReminder.notifyNow()
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> { c.reminders.reschedule(); c.checkReminder.reschedule() }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
