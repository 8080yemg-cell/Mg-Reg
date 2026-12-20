package com.mg.reg.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import com.mg.reg.models.Transaction
import com.mg.reg.receivers.TaskReminderReceiver
import java.util.Calendar

object TaskReminderScheduler {

    fun parseOffsets(offsetsCsv: String): List<Int> {
        val parsed = offsetsCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .distinct()
        return parsed
    }

    fun taskTargetMillis(tx: Transaction): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, tx.year)
            set(Calendar.MONTH, (tx.month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, tx.day.coerceIn(1, 31))
            if (!tx.isAllDay && tx.startTime.contains(":")) {
                val parts = tx.startTime.split(":")
                set(Calendar.HOUR_OF_DAY, parts.getOrNull(0)?.toIntOrNull() ?: 0)
                set(Calendar.MINUTE, parts.getOrNull(1)?.toIntOrNull() ?: 0)
            } else {
                // الأصل عند عدم اختيار موعد: دخول اليوم 00:00 (12:00 منتصف الليل)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun scheduleForTask(context: Context, tx: Transaction) {
        cancelForTask(context, tx.id)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val targetMillis = taskTargetMillis(tx)
        val customOffsets = parseOffsets(tx.reminderOffsetsMinutes)
        val offsets = if (tx.isAllDay && customOffsets.isEmpty()) listOf(0) else customOffsets
        val now = System.currentTimeMillis()

        offsets.forEachIndexed { index, offsetMinutes ->
            val triggerAt = if (tx.isAllDay && offsetMinutes == 0) targetMillis else targetMillis - (offsetMinutes * 60_000L)
            if (triggerAt <= now) return@forEachIndexed

            val requestCode = ((tx.id % 100_000L) * 10L + index).toInt()
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                putExtra("task_id", tx.id)
                putExtra("task_title", tx.opType.ifBlank { "مهمة يومية" })
                putExtra("task_date", tx.operationDate)
                putExtra("task_time", if (tx.isAllDay) "00:00 (بداية اليوم)" else tx.startTime)
                putExtra("offset_minutes", offsetMinutes)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                    }
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    fun launchSystemAlarm(context: Context, tx: Transaction): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = taskTargetMillis(tx) }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, cal.get(Calendar.HOUR_OF_DAY))
            putExtra(AlarmClock.EXTRA_MINUTES, cal.get(Calendar.MINUTE))
            putExtra(AlarmClock.EXTRA_MESSAGE, tx.opType.ifBlank { "مهمة Mg Reg" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelForTask(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        for (index in 0..9) {
            val requestCode = ((taskId % 100_000L) * 10L + index).toInt()
            val intent = Intent(context, TaskReminderReceiver::class.java)
            PendingIntent.getBroadcast(context, requestCode, intent, flags)?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }
}
