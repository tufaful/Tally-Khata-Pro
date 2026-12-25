package com.example.domain.scheduler

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ReminderNotificationScheduler {

    const val CHANNEL_ID = "tally_reminders"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_CUSTOMER_ID = "extra_customer_id"
    const val EXTRA_CUSTOMER_NAME = "extra_customer_name"
    const val EXTRA_NOTE = "extra_note"
    const val EXTRA_IS_BANGLA = "extra_is_bangla"

    fun ensureChannel(context: Context, isBangla: Boolean = true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val name = if (isBangla) "পেমেন্ট রিমাইন্ডার" else "Payment Reminders"
            val desc = if (isBangla) {
                "কাস্টমারের বকেয়া তাগাদার নির্ধারিত রিমাইন্ডার"
            } else {
                "Scheduled reminders for customer due follow-ups"
            }
            val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH).apply {
                description = desc
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleReminder(
        context: Context,
        reminderId: Long,
        customerId: Long,
        customerName: String,
        note: String,
        triggerAtMs: Long,
        isBangla: Boolean
    ) {
        if (reminderId <= 0L) return
        val now = System.currentTimeMillis()
        if (triggerAtMs <= now + 5_000L) return

        ensureChannel(context, isBangla)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = "com.example.ACTION_REMINDER_ALARM"
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_CUSTOMER_ID, customerId)
            putExtra(EXTRA_CUSTOMER_NAME, customerName)
            putExtra(EXTRA_NOTE, note)
            putExtra(EXTRA_IS_BANGLA, isBangla)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMs,
                pendingIntent
            )
        } catch (_: Exception) {
            // Gracefully ignore if OEM restricts background alarms
        }
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = "com.example.ACTION_REMINDER_ALARM"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        try {
            NotificationManagerCompat.from(context).cancel(reminderId.toInt())
        } catch (_: Exception) { }
    }

    fun showReminderNotification(
        context: Context,
        reminderId: Long,
        customerId: Long,
        customerName: String,
        note: String,
        isBangla: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context, isBangla)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_customer_id", customerId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            reminderId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isBangla) {
            "তাগাদার রিমাইন্ডার: $customerName"
        } else {
            "Payment Reminder: $customerName"
        }
        val body = note.ifBlank {
            if (isBangla) "বকেয়া টাকা আদায়ের সময় হয়েছে।" else "Scheduled follow-up for customer balance."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(reminderId.toInt(), notification)
        } catch (_: SecurityException) { }
    }
}
