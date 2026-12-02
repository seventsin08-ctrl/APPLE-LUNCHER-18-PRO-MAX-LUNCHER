package com.ultimate.launcher.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ultimate.launcher.R

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("reminders", context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH))
        val n = NotificationCompat.Builder(context, "reminders").setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle("Reminder").setContentText(intent.getStringExtra("title") ?: "").setAutoCancel(true).build()
        runCatching { nm.notify(intent.getLongExtra("id", 0).toInt(), n) }
    }
}
