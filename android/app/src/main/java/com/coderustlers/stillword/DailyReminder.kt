package com.coderustlers.stillword

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

@Composable
internal fun rememberDailyReminder(hour: Int, minute: Int, finished: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback = rememberUpdatedState(finished)
    val currentHour = rememberUpdatedState(hour)
    val currentMinute = rememberUpdatedState(minute)
    fun enable() {
        val allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (allowed) {
            context.getSharedPreferences("onboarding_4_1", Context.MODE_PRIVATE).edit()
                .putBoolean("reminder_enabled", true).putInt("reminder_hour", currentHour.value)
                .putInt("reminder_minute", currentMinute.value).apply()
            DailyReminderReceiver.schedule(context)
        }
        callback.value(allowed)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable() else callback.value(false)
    }
    return {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else enable()
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("onboarding_4_1", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("reminder_enabled", false)) return
        if (intent.action == ACTION) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Daily Scripture", NotificationManager.IMPORTANCE_DEFAULT))
            if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                manager.notify(41, NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_launcher_foreground).setContentTitle("A little Scripture, every day")
                    .setContentText("Take a quiet moment for Scripture and prayer with Stillword.")
                    .setContentIntent(open).setAutoCancel(true).build())
            }
        }
        schedule(context)
    }

    companion object {
        private const val ACTION = "com.coderustlers.stillword.DAILY_REMINDER"
        private const val CHANNEL = "daily_scripture"
        fun cancel(context: Context) {
            val pending=PendingIntent.getBroadcast(context,41,Intent(context,DailyReminderReceiver::class.java).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            context.getSystemService(AlarmManager::class.java).cancel(pending)
            context.getSystemService(NotificationManager::class.java).cancel(41)
        }
        fun schedule(context: Context) {
            val prefs = context.getSharedPreferences("onboarding_4_1", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("reminder_enabled", false)) return
            val time = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, prefs.getInt("reminder_hour", 9))
                set(Calendar.MINUTE, prefs.getInt("reminder_minute", 0))
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            val pending = PendingIntent.getBroadcast(context, 41,
                Intent(context, DailyReminderReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            // Inexact by design: no exact-alarm permission required.
            context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.timeInMillis, pending)
        }
    }
}
