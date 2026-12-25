package com.example.domain.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.database.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TallyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AutoBackupAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(appContext)
                val repository = TallyRepository(db)
                val preferences = UserPreferences(appContext)
                AutoBackupScheduler.runAutoBackupIfDue(appContext, repository, preferences)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
