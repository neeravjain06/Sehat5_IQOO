package com.team1032.sehat5.meds

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.team1032.sehat5.MainActivity
import com.team1032.sehat5.R
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.data.HealthRepo
import com.team1032.sehat5.core.data.SettingsRepo
import com.team1032.sehat5.core.model.Mode

/**
 * The weekly "time for this week's check" reminder (Family mode; ASHA checks happen at visits).
 * Same pattern as [Reminders]: one inexact alarm, rescheduled after every check, on boot and when
 * settings change. Tapping it opens Home; it never starts a check on its own.
 */
class CheckReminder(private val context: Context, private val health: () -> HealthRepo, private val settings: SettingsRepo, private val now: () -> Long = System::currentTimeMillis) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun createChannel() {
        val ch = NotificationChannel(CHANNEL, context.getString(R.string.check_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    suspend fun lastCheckAt(personId: Long): Long? = health().history(personId).maxOfOrNull { it.takenAt }

    suspend fun reschedule() {
        alarms.cancel(fire())
        val s = settings.current()
        if (s.viewer) return // alarm already cancelled above
        val pid = s.activePersonId ?: return
        if (!s.checkReminderOn || s.mode == Mode.ASHA) return
        val at = CheckDue.nextRing(lastCheckAt(pid), now())
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire())
        Log.i(TAG, "check: next weekly reminder at ${java.util.Date(at)}")
    }

    /** Called by [ReminderReceiver]. Rings only if a check really is due today (it may have been done since). */
    suspend fun notifyNow() {
        val s = settings.current()
        val pid = s.activePersonId
        if (pid != null && s.checkReminderOn && s.mode != Mode.ASHA) {
            val left = CheckDue.daysLeft(lastCheckAt(pid), now())
            if (left == null || left <= 0) {
                val person = health().person(pid)
                val title = context.getString(R.string.check_due_title)
                val text = context.getString(R.string.check_due_text, person?.name.orEmpty())
                val open = PendingIntent.getActivity(context, 11,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val n = NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_launcher_fg)
                    .setContentTitle(if (person?.isDemo == true) "[Demo] $title" else title)
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
                if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                    NotificationManagerCompat.from(context).notify(NOTIF_ID, n)
                }
            }
        }
        reschedule()
    }

    /** A check was just finished: the old reminder is no longer true. */
    suspend fun checkDone() {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
        reschedule()
    }

    private fun fire() = PendingIntent.getBroadcast(context, 10,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_CHECK_DUE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val CHANNEL = "check_reminders"
        const val NOTIF_ID = 6
        const val ACTION_CHECK_DUE = "com.team1032.sehat5.CHECK_DUE"
    }
}
