package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entities.CustomerEntity
import kotlinx.coroutines.flow.Flow

data class CustomerBalanceSummary(
    val totalCustomers: Int = 0,
    val totalReceivable: Long = 0L,
    val totalPayable: Long = 0L
)

data class KhataStatsRow(
    val khataId: Long,
    val customerCount: Int = 0,
    val totalReceivable: Long = 0L,
    val totalPayable: Long = 0L
)

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE khataId = :khataId AND isDeleted = 0 ORDER BY lastTransactionDate DESC, name ASC")
    fun getCustomersByKhata(khataId: Long): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    fun getCustomerByIdFlow(id: Long): Flow<CustomerEntity?>

    @Query("""
        SELECT * FROM customers 
        WHERE khataId = :khataId AND isDeleted = 0 AND 
        (name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%' OR businessName LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%')
        ORDER BY name ASC
    """)
    fun searchCustomers(khataId: Long, query: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE isDeleted = 1 ORDER BY updatedAt DESC")
    fun getTrashCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT COUNT(*) FROM customers WHERE khataId = :khataId AND isDeleted = 0")
    fun getCustomerCountByKhata(khataId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM customers WHERE isDeleted = 0 AND khataId IN (SELECT id FROM khatas WHERE isDeleted = 0)")
    suspend fun getTotalActiveCustomerCount(): Int

    @Query("SELECT SUM(currentBalance) FROM customers WHERE khataId = :khataId AND isDeleted = 0 AND currentBalance > 0")
    fun getTotalReceivable(khataId: Long): Flow<Long?>

    @Query("SELECT SUM(ABS(currentBalance)) FROM customers WHERE khataId = :khataId AND isDeleted = 0 AND currentBalance < 0")
    fun getTotalPayable(khataId: Long): Flow<Long?>

    @Query("""
        SELECT 
            COUNT(*) as totalCustomers,
            COALESCE(SUM(CASE WHEN currentBalance > 0 THEN currentBalance ELSE 0 END), 0) as totalReceivable,
            COALESCE(SUM(CASE WHEN currentBalance < 0 THEN ABS(currentBalance) ELSE 0 END), 0) as totalPayable
        FROM customers 
        WHERE khataId = :khataId AND isDeleted = 0
    """)
    fun getCustomerBalanceSummary(khataId: Long): Flow<CustomerBalanceSummary>

    @Query("""
        SELECT 
            khataId as khataId,
            COUNT(*) as customerCount,
            COALESCE(SUM(CASE WHEN currentBalance > 0 THEN currentBalance ELSE 0 END), 0) as totalReceivable,
            COALESCE(SUM(CASE WHEN currentBalance < 0 THEN ABS(currentBalance) ELSE 0 END), 0) as totalPayable
        FROM customers 
        WHERE isDeleted = 0 AND khataId IN (SELECT id FROM khatas WHERE isDeleted = 0)
        GROUP BY khataId
    """)
    fun getAllKhataStats(): Flow<List<KhataStatsRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET isDeleted = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteCustomer(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE customers SET isDeleted = 0, updatedAt = :timestamp WHERE id = :id")
    suspend fun restoreCustomer(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun permanentlyDeleteCustomer(id: Long)

    @Query("DELETE FROM customers WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("SELECT * FROM customers WHERE isDeleted = 0 AND khataId IN (SELECT id FROM khatas WHERE isDeleted = 0)")
    suspend fun getAllActiveCustomersSync(): List<CustomerEntity>

    @Query("SELECT * FROM customers")
    fun getAllCustomersFlow(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers")
    suspend fun getAllCustomersSync(): List<CustomerEntity>
}
