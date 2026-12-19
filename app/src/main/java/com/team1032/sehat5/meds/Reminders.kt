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
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.model.Mode

/**
 * Medicine reminders (Family mode). One pending alarm at a time: the next due slot. Inexact
 * (`setAndAllowWhileIdle`), so no exact-alarm permission; a few minutes late is fine for a reminder.
 * Nothing here judges a medicine; it only reminds at the times the family set.
 */
class Reminders(private val context: Context, private val health: () -> HealthRepo, private val settings: SettingsRepo, private val now: () -> Long = System::currentTimeMillis) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    suspend fun createChannel() {
        val ch = NotificationChannel(CHANNEL, context.inAppLanguage(settings.current().language).getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Medicines due in [slot] for the active person. */
    suspend fun dueIn(personId: Long, slot: Int): List<MedicineEntity> = health().medicines(personId).filter { it.slots and slot != 0 }

    /** Who to remind, or null: not on a viewer or ASHA phone, not when switched off, never after consent was withdrawn. */
    private suspend fun remindFor(): PersonEntity? {
        val s = settings.current()
        if (s.viewer || !s.remindersOn || s.mode == Mode.ASHA) return null
        return s.activePersonId?.let { health().person(it) }?.takeIf { it.withdrawnAt == null }
    }

    /** Medicines of this slot not yet marked taken that day. */
    private suspend fun stillDue(personId: Long, slot: Int, day: Int): List<MedicineEntity> {
        val logged = health().dosesSince(personId, day).filter { it.day == day && it.slot == slot }.map { it.medicineId }.toSet()
        return dueIn(personId, slot).filter { it.id !in logged }
    }

    suspend fun reschedule() {
        alarms.cancel(fire(0, 0))
        val pid = remindFor()?.id ?: return
        val s = settings.current()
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

    /** Its own alarm, so re-planning the next slot (which happens at every app start) doesn't drop the snooze. */
    fun snooze(slot: Int, day: Int) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now() + SNOOZE_MS, fire(slot, day, snoozed = true))
        NotificationManagerCompat.from(context).cancel(NOTIF_BASE + slot)
    }

    suspend fun markTaken(personId: Long, slot: Int, day: Int) {
        stillDue(personId, slot, day).forEach { health().logDose(DoseLogEntity(medicineId = it.id, day = day, slot = slot, takenAt = now())) }
        NotificationManagerCompat.from(context).cancel(NOTIF_BASE + slot)
        reschedule()
    }

    /** Called by [ReminderReceiver] when an alarm fires. */
    suspend fun notifyNow(slot: Int, day: Int, snoozed: Boolean = false) {
        val person = remindFor() ?: return
        val used = health().medicines(person.id).fold(0) { a, m -> a or m.slots }
        val slots = if (snoozed) listOf(slot) else ReminderPlan.ringNow(slot, day, now(), used, ReminderPlan.decode(settings.current().slotTimes))
        slots.forEach { ring(person, it, day) }
        reschedule()
    }

    /** One notification per slot, so a later slot never replaces one that is still waiting. */
    private suspend fun ring(person: PersonEntity, slot: Int, day: Int) {
        val pid = person.id
        val meds = stillDue(pid, slot, day)
        if (meds.isNotEmpty()) {
            createChannel()  // names the channel in the app's language too
            val text = context.inAppLanguage(settings.current().language)
            val title = text.getString(R.string.reminder_title, text.getString(slotLabel(slot)))
            val takenLabel = text.getString(R.string.reminder_taken)
            val names = meds.joinToString(", ") { it.name }
            val open = PendingIntent.getActivity(context, 100 + slot,
                Intent(context, MainActivity::class.java).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_DAY, day)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val taken = PendingIntent.getBroadcast(context, 200 + slot,
                Intent(context, ReminderReceiver::class.java).setAction(ACTION_TAKEN).putExtra(EXTRA_PERSON, pid).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_DAY, day),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle(if (person.isDemo) "[Demo] $title" else title)
                .setContentText(names)
                .setStyle(NotificationCompat.BigTextStyle().bigText(names))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(0, takenLabel, taken)
                .build()
            if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                NotificationManagerCompat.from(context).notify(NOTIF_BASE + slot, n)
            }
        }
    }

    private fun fire(slot: Int, day: Int, snoozed: Boolean = false) = PendingIntent.getBroadcast(context, if (snoozed) 300 + slot else 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_SNOOZED, snoozed).putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_DAY, day),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val CHANNEL = "medicine_reminders"
        const val NOTIF_BASE = 50
        const val ACTION_FIRE = "com.team1032.sehat5.MED_FIRE"
        const val ACTION_TAKEN = "com.team1032.sehat5.MED_TAKEN"
        const val EXTRA_SLOT = "med_slot"
        const val EXTRA_PERSON = "med_person"
        const val EXTRA_SNOOZED = "med_snoozed"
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
