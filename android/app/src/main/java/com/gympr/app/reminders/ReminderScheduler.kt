package com.gympr.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.gympr.app.data.Reminder
import kotlinx.serialization.json.Json
import java.util.Calendar

/**
 * Turns saved reminders into real alarms.
 *
 * Each reminder gets ONE pending alarm at a time. When it fires,
 * [ReminderReceiver] shows the notification and calls [schedule] again to set
 * the next occurrence, so a "daily" reminder keeps repeating without any
 * background service.
 *
 * Alarms use setAndAllowWhileIdle, which needs no special permission but may
 * fire a few minutes late when the phone is in battery saver / Doze.
 */
object ReminderScheduler {

    const val ACCOUNT = "account_id"
    const val EXTRA_JSON = "reminder_json"
    private val json = Json { ignoreUnknownKeys = true }

    /** Earliest hour/last hour water-style (interval) reminders may fire. */
    private const val INTERVAL_START_HOUR = 7
    private const val INTERVAL_END_HOUR = 22

    fun scheduleAll(context: Context, reminders: List<Reminder>, accountId: String) {
        reminders.filter { it.enabled }.forEach { schedule(context, it, accountId) }
    }

    fun schedule(context: Context, reminder: Reminder, accountId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = nextTriggerMillis(reminder)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(context, reminder, accountId))
    }

    fun cancel(context: Context, reminder: Reminder) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(context, reminder))
    }

    private fun pendingIntent(context: Context, reminder: Reminder, accountId: String? = null): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ACCOUNT, accountId)
            putExtra(EXTRA_JSON, json.encodeToString(Reminder.serializer(), reminder))
        }
        // The request code identifies the alarm (same id -> same alarm), so
        // cancel() and schedule() always address the same one.
        return PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** When this reminder should next fire, as epoch milliseconds. */
    fun nextTriggerMillis(reminder: Reminder, nowMillis: Long = System.currentTimeMillis()): Long {
        if (reminder.intervalMinutes > 0) {
            val next = Calendar.getInstance().apply {
                timeInMillis = nowMillis + reminder.intervalMinutes * 60_000L
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val hour = next.get(Calendar.HOUR_OF_DAY)
            if (hour < INTERVAL_START_HOUR) {
                next.set(Calendar.HOUR_OF_DAY, INTERVAL_START_HOUR)
                next.set(Calendar.MINUTE, 0)
            } else if (hour >= INTERVAL_END_HOUR) {
                next.add(Calendar.DAY_OF_YEAR, 1)
                next.set(Calendar.HOUR_OF_DAY, INTERVAL_START_HOUR)
                next.set(Calendar.MINUTE, 0)
            }
            return next.timeInMillis
        }

        // At a set time: first matching day (today included) whose time is still ahead.
        for (offset in 0..7) {
            val candidate = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, reminder.hour)
                set(Calendar.MINUTE, reminder.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayAllowed = reminder.days.isEmpty() || candidate.get(Calendar.DAY_OF_WEEK) in reminder.days
            if (dayAllowed && candidate.timeInMillis > nowMillis + 1_000L) return candidate.timeInMillis
        }
        return nowMillis + 24 * 60 * 60 * 1000L
    }
}
