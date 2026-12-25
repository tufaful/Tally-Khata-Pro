package com.example.domain.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.database.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TallyRepository
import com.example.domain.model.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(appContext)
                val repository = TallyRepository(db)
                val preferences = UserPreferences(appContext)

                val schedule = preferences.autoBackupSchedule.first()
                AutoBackupScheduler.scheduleAutoBackup(appContext, schedule)
                AutoBackupScheduler.runAutoBackupIfDue(appContext, repository, preferences)

                val isBangla = preferences.language.first() == AppLanguage.BANGLA
                val now = System.currentTimeMillis()
                val customersById = repository.getAllCustomersSync().associateBy { it.id }
                val reminders = repository.getAllRemindersSync()
                for (r in reminders) {
                    val customer = customersById[r.customerId]
                    if (customer != null && !customer.isDeleted && !r.completed && r.dateTime > now + 5_000L) {
                        ReminderNotificationScheduler.scheduleReminder(
                            context = appContext,
                            reminderId = r.id,
                            customerId = r.customerId,
                            customerName = customer.name,
                            note = r.note,
                            triggerAtMs = r.dateTime,
                            isBangla = isBangla
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
