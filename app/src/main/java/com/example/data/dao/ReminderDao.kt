package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entities.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE khataId = :khataId AND completed = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) ORDER BY dateTime ASC")
    fun getPendingReminders(khataId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE customerId = :customerId ORDER BY dateTime DESC")
    fun getRemindersForCustomer(customerId: Long): Flow<List<ReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(reminders: List<ReminderEntity>)

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("UPDATE reminders SET completed = 1 WHERE id = :id")
    suspend fun markCompleted(id: Long)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)

    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersSync(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE customerId = :customerId AND completed = 0")
    suspend fun getPendingRemindersForCustomerSync(customerId: Long): List<ReminderEntity>

    @Query("DELETE FROM reminders WHERE customerId = :customerId")
    suspend fun deleteRemindersForCustomer(customerId: Long)
}
