package com.mg.reg.receivers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.mg.reg.MainActivity
import com.mg.reg.R

class TaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra("task_id", 0L)
        val title = intent.getStringExtra("task_title") ?: "مهمة يومية"
        val dateText = intent.getStringExtra("task_date") ?: ""
        val timeText = intent.getStringExtra("task_time") ?: ""
        val offsetMinutes = intent.getIntExtra("offset_minutes", 0)

        val channelId = "mg_reg_tasks_channel"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "تذكيرات المهام اليومية",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val offsetLabel = when {
            offsetMinutes == 1440 -> "تذكير قبل الموعد بيوم"
            offsetMinutes >= 60 && offsetMinutes % 60 == 0 -> "تذكير قبل الموعد بـ ${offsetMinutes / 60} ساعة"
            offsetMinutes > 0 -> "تذكير قبل الموعد بـ $offsetMinutes دقيقة"
            else -> "موعد المهمة الآن"
        }

        val body = buildString {
            append(offsetLabel)
            if (dateText.isNotBlank()) append(" • $dateText")
            if (timeText.isNotBlank()) append(" • $timeText")
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        val notifId = ((taskId % 100_000L) * 100L + (offsetMinutes % 99)).toInt()
        manager.notify(notifId, notification)
    }
}
