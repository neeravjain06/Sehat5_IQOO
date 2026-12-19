package com.team1032.sehat5.meds

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.team1032.sehat5.App
import com.team1032.sehat5.TAG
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
                    Reminders.ACTION_FIRE -> c.reminders.notifyNow(slot, day, intent.getBooleanExtra(Reminders.EXTRA_SNOOZED, false))
                    Reminders.ACTION_TAKEN -> {
                        // The person the notification was about, even if someone else is active by now.
                        val who = intent.getLongExtra(Reminders.EXTRA_PERSON, -1L).takeIf { it > 0 } ?: c.settings.current().activePersonId
                        who?.let { c.reminders.markTaken(it, slot, day) }
                    }
                    CheckReminder.ACTION_CHECK_DUE -> c.checkReminder.notifyNow()
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> { c.reminders.reschedule(); c.checkReminder.reschedule() }
                }
            } catch (e: Exception) {
                Log.e(TAG, "reminder: ${intent.action} failed", e)  // a broken reminder must not crash the app
            } finally {
                pending.finish()
            }
        }
    }
}
