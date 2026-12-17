package com.mgreg.app.receiver;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.mgreg.app.R;
import com.mgreg.app.ui.daily.DailyEntryFragment;

public class ReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "mg_reg_reminders_channel";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;

        String title = intent.getStringExtra(DailyEntryFragment.EXTRA_REMINDER_TITLE);
        String note = intent.getStringExtra(DailyEntryFragment.EXTRA_REMINDER_NOTE);
        double amount = intent.getDoubleExtra(DailyEntryFragment.EXTRA_REMINDER_AMOUNT, 0.0);

        if (title == null || title.isEmpty()) {
            title = "تذكير MG Reg";
        }

        StringBuilder body = new StringBuilder();
        if (note != null && !note.isEmpty()) {
            body.append(note);
        }
        if (amount != 0.0) {
            if (body.length() > 0) body.append(" — ");
            body.append("القيمة: ").append(amount);
        }
        if (body.length() == 0) {
            body.append("موعد متابعة القيد المحاسبي.");
        }

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "تذكيرات القيود اليومية",
                    NotificationManager.IMPORTANCE_HIGH
            );
            manager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_mg_reminder)
                .setContentTitle(title)
                .setContentText(body.toString())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body.toString()))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        int notifId = (int) (System.currentTimeMillis() % Integer.MAX_VALUE);
        manager.notify(notifId, builder.build());
    }
}
