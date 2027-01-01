package com.gympr.app.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gympr.app.data.Reminder
import com.gympr.app.data.TokenStore
import kotlinx.serialization.json.Json

private const val CHANNEL_ID = "gympr_reminders"

/** Fired by AlarmManager: shows the notification, then schedules the next occurrence. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val account = intent.getStringExtra(ReminderScheduler.ACCOUNT) ?: return
        val handle = TokenStore.handle.value ?: return
        if (TokenStore.user(handle)?.id != account) return
        val raw = intent.getStringExtra(ReminderScheduler.EXTRA_JSON) ?: return
        val reminder = runCatching {
            Json.decodeFromString(Reminder.serializer(), raw)
        }.getOrNull() ?: return

        showNotification(context, reminder)
        if (reminder.enabled) ReminderScheduler.schedule(context, reminder, account)
    }

    @SuppressLint("MissingPermission") // checked just below
    private fun showNotification(context: Context, reminder: Reminder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )

        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val tapIntent = launch?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        val title = when (reminder.type) {
            "GYM" -> "Time to train"
            "WATER" -> "Drink some water"
            "FOOD" -> "Meal time"
            else -> "Reminder"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // swap for your own icon later
            .setContentTitle(title)
            .setContentText(reminder.label)
            .setContentIntent(tapIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(reminder.id.hashCode(), notification)
    }
}
