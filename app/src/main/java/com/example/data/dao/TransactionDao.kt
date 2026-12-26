package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entities.TransactionEntity
import kotlinx.coroutines.flow.Flow

data class TransactionSummaryStats(
    val txnCount: Int = 0,
    val totalCredit: Long = 0L,
    val totalPayment: Long = 0L
)

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE khataId = :khataId AND isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) ORDER BY date DESC, id DESC")
    fun getTransactionsForKhata(khataId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE khataId = :khataId AND isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) ORDER BY date DESC, id DESC LIMIT :limit")
    fun getRecentTransactions(khataId: Long, limit: Int = 15): Flow<List<TransactionEntity>>

    @Query("""
        SELECT 
            COUNT(*) as txnCount,
            COALESCE(SUM(CASE WHEN type = 'CREDIT' THEN amount ELSE 0 END), 0) as totalCredit,
            COALESCE(SUM(CASE WHEN type = 'PAYMENT' THEN amount ELSE 0 END), 0) as totalPayment
        FROM transactions 
        WHERE khataId = :khataId AND isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) AND date >= :startDate
    """)
    fun getTransactionSummarySince(khataId: Long, startDate: Long): Flow<TransactionSummaryStats>

    @Query("SELECT * FROM transactions WHERE khataId = :khataId AND isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) AND date >= :startDate ORDER BY date ASC")
    fun getTransactionsSince(khataId: Long, startDate: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE customerId = :customerId AND isDeleted = 0 ORDER BY date DESC, id DESC")
    fun getTransactionsForCustomer(customerId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE customerId = :customerId AND isDeleted = 0 ORDER BY date ASC, id ASC")
    suspend fun getActiveTransactionsForCustomerSync(customerId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE khataId = :khataId AND isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) AND date >= :startDate AND date <= :endDate ORDER BY date DESC")
    fun getTransactionsInRange(khataId: Long, startDate: Long, endDate: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE khataId = :khataId AND isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) AND date >= :startDate AND date <= :endDate ORDER BY date DESC")
    suspend fun getTransactionsInRangeSync(khataId: Long, startDate: Long, endDate: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1 ORDER BY updatedAt DESC")
    fun getTrashTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) AND khataId IN (SELECT id FROM khatas WHERE isDeleted = 0)")
    suspend fun getTotalActiveTransactionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransactions(transactions: List<TransactionEntity>)

    @Query("UPDATE transactions SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteTransaction(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET isDeleted = 0, updatedAt = :timestamp WHERE id = :id")
    suspend fun restoreTransaction(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun permanentlyDeleteTransaction(id: Long)

    @Query("DELETE FROM transactions WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 AND customerId IN (SELECT id FROM customers WHERE isDeleted = 0) AND khataId IN (SELECT id FROM khatas WHERE isDeleted = 0)")
    suspend fun getAllActiveTransactionsSync(): List<TransactionEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsSync(): List<TransactionEntity>

    @Query("SELECT attachmentUri FROM transactions WHERE isDeleted = 1 AND attachmentUri IS NOT NULL")
    suspend fun getTrashAttachmentUris(): List<String>

    @Query("SELECT attachmentUri FROM transactions WHERE customerId = :customerId AND attachmentUri IS NOT NULL")
    suspend fun getAttachmentUrisForCustomerSync(customerId: Long): List<String>

    @Query("DELETE FROM transactions WHERE customerId = :customerId")
    suspend fun deleteTransactionsForCustomer(customerId: Long)
}
