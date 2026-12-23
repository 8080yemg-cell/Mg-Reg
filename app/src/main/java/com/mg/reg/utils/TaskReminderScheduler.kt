package com.mg.reg.utils

import android.app.Activity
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

    private const val MAX_OFFSETS_PER_TASK = 10

    fun parseOffsets(offsetsCsv: String): List<Int> {
        return offsetsCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .distinct()
    }

    fun taskTargetMillis(tx: Transaction): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, tx.year)
            set(Calendar.MONTH, (tx.month - 1).coerceIn(0, 11))
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, tx.day.coerceIn(1, maxDay))

            if (!tx.isAllDay && tx.startTime.contains(":")) {
                val parts = tx.startTime.split(":")
                set(Calendar.HOUR_OF_DAY, (parts.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 23))
                set(Calendar.MINUTE, (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59))
            } else {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun scheduleForTask(context: Context, tx: Transaction): ScheduleResult {
        cancelForTask(context, tx.id)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val targetMillis = taskTargetMillis(tx)
        val customOffsets = parseOffsets(tx.reminderOffsetsMinutes)
        val offsets = if (tx.isAllDay && customOffsets.isEmpty()) listOf(0) else customOffsets
        val now = System.currentTimeMillis()

        var scheduledExact = 0
        var scheduledInexact = 0
        var skippedPast = 0

        offsets.take(MAX_OFFSETS_PER_TASK).forEachIndexed { index, offsetMinutes ->
            val triggerAt = if (tx.isAllDay && offsetMinutes == 0) {
                targetMillis
            } else {
                targetMillis - (offsetMinutes * 60_000L)
            }

            if (triggerAt <= now) {
                skippedPast++
                return@forEachIndexed
            }

            val requestCode = buildRequestCode(tx.id, index)
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                putExtra("task_id", tx.id)
                putExtra("task_title", tx.opType.ifBlank { "مهمة يومية" })
                putExtra("task_date", tx.operationDate)
                putExtra("task_time", if (tx.isAllDay) "00:00 (بداية اليوم)" else tx.startTime)
                putExtra("offset_minutes", offsetMinutes)
                putExtra("slot_index", index)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)

            val usedExact = scheduleAlarmSafely(alarmManager, triggerAt, pendingIntent)
            if (usedExact) scheduledExact++ else scheduledInexact++
        }

        return ScheduleResult(
            scheduledExact = scheduledExact,
            scheduledInexact = scheduledInexact,
            skippedPast = skippedPast
        )
    }

    private fun scheduleAlarmSafely(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                    true
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                    false
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                true
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            false
        }
    }

    fun launchSystemAlarm(context: Context, tx: Transaction): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = taskTargetMillis(tx) }
        val hasExplicitTime = !tx.isAllDay && tx.startTime.contains(":")
        val hour = if (hasExplicitTime) cal.get(Calendar.HOUR_OF_DAY) else 9
        val minute = if (hasExplicitTime) cal.get(Calendar.MINUTE) else 0
        val message = tx.opType.ifBlank { "مهمة Mg Reg" }

        fun startSafely(intent: Intent): Boolean {
            return try {
                if (context !is Activity) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        val setAlarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        if (startSafely(setAlarmIntent)) return true

        val showAlarmsIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        if (startSafely(showAlarmsIntent)) return true

        val knownClockPackages = listOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.transsion.deskclock",
            "com.miui.deskclock",
            "com.coloros.alarmclock",
            "com.huawei.deskclock"
        )
        for (pkg in knownClockPackages) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
            if (startSafely(launchIntent)) return true
        }
        return false
    }

    fun cancelForTask(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        for (index in 0 until MAX_OFFSETS_PER_TASK) {
            val requestCode = buildRequestCode(taskId, index)
            val intent = Intent(context, TaskReminderReceiver::class.java)
            PendingIntent.getBroadcast(context, requestCode, intent, flags)?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }

    private fun buildRequestCode(taskId: Long, index: Int): Int {
        val base = ((taskId xor (taskId ushr 32)) and 0x0FFF_FFFFL).toInt()
        return (base * MAX_OFFSETS_PER_TASK + index) and 0x7FFF_FFFF
    }

    data class ScheduleResult(
        val scheduledExact: Int,
        val scheduledInexact: Int,
        val skippedPast: Int
    ) {
        val totalScheduled: Int get() = scheduledExact + scheduledInexact
    }
}
```[cite: 6]

تذكّر أيضاً إضافة `<uses-permission android:name="com.android.alarm.permission.SET_ALARM" />` وكتلة `<queries>` الخاصة بـ `ACTION_SET_ALARM` و`ACTION_SHOW_ALARMS` في `AndroidManifest.xml` حتى لا يحجب النظام فتح تطبيق الساعة على أجهزة أندرويد الحديثة.
