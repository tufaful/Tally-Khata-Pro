package com.example.domain.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderNotificationScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val customerId = intent.getLongExtra(ReminderNotificationScheduler.EXTRA_CUSTOMER_ID, -1L)
        val customerName = intent.getStringExtra(ReminderNotificationScheduler.EXTRA_CUSTOMER_NAME).orEmpty()
        val note = intent.getStringExtra(ReminderNotificationScheduler.EXTRA_NOTE).orEmpty()
        val isBangla = intent.getBooleanExtra(ReminderNotificationScheduler.EXTRA_IS_BANGLA, true)

        ReminderNotificationScheduler.showReminderNotification(
            context = context,
            reminderId = reminderId,
            customerId = customerId,
            customerName = customerName,
            note = note,
            isBangla = isBangla
        )
    }
}
