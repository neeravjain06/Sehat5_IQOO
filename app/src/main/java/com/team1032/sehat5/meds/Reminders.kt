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
import com.team1032.sehat5.core.data.db.DoseLogEntity
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.model.Mode

/**
 * Medicine reminders (Family mode). One pending alarm at a time: the next due slot. Inexact
 * (`setAndAllowWhileIdle`), so no exact-alarm permission; a few minutes late is fine for a reminder.
 * Nothing here judges a medicine; it only reminds at the times the family set.
 */
class Reminders(private val context: Context, private val health: () -> HealthRepo, private val settings: SettingsRepo, private val now: () -> Long = System::currentTimeMillis) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun createChannel() {
        val ch = NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Medicines due in [slot] for the active person. */
    suspend fun dueIn(personId: Long, slot: Int): List<MedicineEntity> = health().medicines(personId).filter { it.slots and slot != 0 }

    suspend fun reschedule() {
        alarms.cancel(fire(0, 0))
        val s = settings.current()
        if (s.viewer) return // alarm already cancelled above
        val pid = s.activePersonId ?: return
        if (!s.remindersOn || s.mode == Mode.ASHA) return
        val meds = health().medicines(pid)
        val used = meds.fold(0) { a, m -> a or m.slots }
        val today = ReminderPlan.dayKey(now())
        val logged = health().dosesSince(pid, today).filter { it.day == today }
        val done = Slots.ALL.filter { slot -> meds.filter { it.slots and slot != 0 }.all { m -> logged.any { it.medicineId == m.id && it.slot == slot } } }
            .fold(0) { a, b -> a or b } and used
        val next = ReminderPlan.next(now(), used, ReminderPlan.decode(s.slotTimes), doneToday = done) ?: return
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, fire(next.slot, next.day))
        Log.i(TAG, "meds: next reminder slot ${next.slot} at ${java.util.Date(next.at)}")
    }

    fun snooze(slot: Int, day: Int) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now() + SNOOZE_MS, fire(slot, day))
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
    }

    suspend fun markTaken(personId: Long, slot: Int, day: Int) {
        val logged = health().dosesSince(personId, day).filter { it.day == day && it.slot == slot }.map { it.medicineId }.toSet()
        dueIn(personId, slot).filter { it.id !in logged }.forEach { health().logDose(DoseLogEntity(medicineId = it.id, day = day, slot = slot, takenAt = now())) }
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
        reschedule()
    }

    /** Called by [ReminderReceiver] when an alarm fires. */
    suspend fun notifyNow(slot: Int, day: Int) {
        val s = settings.current()
        val pid = s.activePersonId ?: return
        val meds = dueIn(pid, slot)
        if (meds.isNotEmpty() && s.remindersOn) {
            val person = health().person(pid)
            val title = context.getString(R.string.reminder_title, context.getString(slotLabel(slot)))
            val text = meds.joinToString(", ") { it.name }
            val open = PendingIntent.getActivity(context, 1,
                Intent(context, MainActivity::class.java).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_DAY, day)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val taken = PendingIntent.getBroadcast(context, 2,
                Intent(context, ReminderReceiver::class.java).setAction(ACTION_TAKEN).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_DAY, day),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle(if (person?.isDemo == true) "[Demo] $title" else title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.reminder_taken), taken)
                .build()
            if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                NotificationManagerCompat.from(context).notify(NOTIF_ID, n)
            }
        }
        reschedule()
    }

    private fun fire(slot: Int, day: Int) = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_DAY, day),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val CHANNEL = "medicine_reminders"
        const val NOTIF_ID = 5
        const val ACTION_FIRE = "com.team1032.sehat5.MED_FIRE"
        const val ACTION_TAKEN = "com.team1032.sehat5.MED_TAKEN"
        const val EXTRA_SLOT = "med_slot"
        const val EXTRA_DAY = "med_day"
        const val SNOOZE_MS = 15 * 60 * 1000L

        fun slotLabel(slot: Int) = when (slot) {
            Slots.MORNING -> R.string.slot_morning
            Slots.NOON -> R.string.slot_noon
            Slots.EVENING -> R.string.slot_evening
            else -> R.string.slot_night
        }
    }
}
