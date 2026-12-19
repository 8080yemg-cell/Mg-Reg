package com.mg.reg.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mg.reg.data.LedgerRepository
import com.mg.reg.utils.TaskReminderScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val repo = LedgerRepository(context)
            repo.getAllTransactions().forEach { tx ->
                TaskReminderScheduler.scheduleForTask(context, tx)
            }
        }
    }
}
