package com.example.domain.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TallyRepository
import com.example.domain.backup.LocalBackupManager
import com.example.domain.model.AutoBackupSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

object AutoBackupScheduler {

    private const val REQUEST_CODE_AUTO_BACKUP = 910_001
    private const val ACTION_AUTO_BACKUP = "com.example.ACTION_AUTO_BACKUP"

    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    private const val SEVEN_DAYS_MS = 7L * ONE_DAY_MS
    private const val THIRTY_DAYS_MS = 30L * ONE_DAY_MS

    fun intervalMs(schedule: AutoBackupSchedule): Long? = when (schedule) {
        AutoBackupSchedule.DAILY -> ONE_DAY_MS
        AutoBackupSchedule.WEEKLY -> SEVEN_DAYS_MS
        AutoBackupSchedule.MONTHLY -> THIRTY_DAYS_MS
        AutoBackupSchedule.OFF -> null
    }

    fun isAutoBackupDue(
        schedule: AutoBackupSchedule,
        lastRunMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val interval = intervalMs(schedule) ?: return false
        if (lastRunMs <= 0L) return true
        return (nowMs - lastRunMs) >= interval
    }

    fun scheduleAutoBackup(context: Context, schedule: AutoBackupSchedule) {
        val interval = intervalMs(schedule)
        if (interval == null) {
            cancelAutoBackup(context)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AutoBackupAlarmReceiver::class.java).apply {
            action = ACTION_AUTO_BACKUP
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_AUTO_BACKUP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val firstTrigger = System.currentTimeMillis() + interval
        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                firstTrigger,
                interval,
                pendingIntent
            )
        } catch (_: Exception) { }
    }

    fun cancelAutoBackup(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AutoBackupAlarmReceiver::class.java).apply {
            action = ACTION_AUTO_BACKUP
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_AUTO_BACKUP,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    suspend fun runAutoBackupIfDue(
        context: Context,
        repository: TallyRepository,
        preferences: UserPreferences
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val schedule = preferences.autoBackupSchedule.first()
            if (schedule == AutoBackupSchedule.OFF) return@withContext false

            val lastRun = preferences.lastAutoBackupAt.first()
            val now = System.currentTimeMillis()
            if (!isAutoBackupDue(schedule, lastRun, now)) return@withContext false

            if (repository.isDatabaseEmpty()) {
                return@withContext false
            }

            val result = LocalBackupManager.createBackup(context, repository)
            if (result != null) {
                preferences.setLastAutoBackupAt(now)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
