package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.dao.CustomerBalanceSummary
import com.example.data.dao.KhataStatsRow
import com.example.data.dao.TransactionSummaryStats
import com.example.data.database.AppDatabase
import com.example.data.entities.AuditLogEntity
import com.example.data.entities.BackupEntity
import com.example.data.entities.CustomerEntity
import com.example.data.entities.KhataEntity
import com.example.data.entities.ReminderEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class TallyRepository(private val db: AppDatabase) {
    private val khataDao = db.khataDao()
    private val customerDao = db.customerDao()
    private val transactionDao = db.transactionDao()
    private val reminderDao = db.reminderDao()
    private val auditLogDao = db.auditLogDao()
    private val backupDao = db.backupDao()

    companion object {
        private val tlAuditDateFormat = ThreadLocal.withInitial {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        }
    }

    // Khatas
    fun getActiveKhatas(): Flow<List<KhataEntity>> = khataDao.getAllActiveKhatas()

    suspend fun getKhataById(id: Long): KhataEntity? = withContext(Dispatchers.IO) {
        khataDao.getKhataById(id)
    }

    suspend fun createKhata(
        name: String,
        description: String = "",
        businessName: String = "",
        isDefault: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        db.withTransaction {
            val cleanName = SecurityUtils.sanitizeTextInput(name, 80)
            val cleanDesc = SecurityUtils.sanitizeTextInput(description, 200)
            val cleanBiz = SecurityUtils.sanitizeTextInput(businessName, 120)
            if (isDefault) {
                khataDao.clearDefaultKhata()
            }
            val id = khataDao.insertKhata(
                KhataEntity(
                    name = cleanName,
                    description = cleanDesc,
                    businessName = cleanBiz,
                    isDefault = isDefault
                )
            )
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = id,
                    action = "KHATA_CREATED",
                    entityType = "KHATA",
                    entityId = id,
                    description = "নতুন খাতা তৈরি: $cleanName"
                )
            )
            id
        }
    }

    suspend fun updateKhata(khata: KhataEntity) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val cleanName = SecurityUtils.sanitizeTextInput(khata.name, 80)
            val cleanDesc = SecurityUtils.sanitizeTextInput(khata.description, 200)
            val cleanBiz = SecurityUtils.sanitizeTextInput(khata.businessName, 120)
            if (khata.isDefault) {
                khataDao.clearDefaultKhata()
            }
            val updated = khata.copy(
                name = cleanName,
                description = cleanDesc,
                businessName = cleanBiz,
                updatedAt = System.currentTimeMillis()
            )
            khataDao.updateKhata(updated)
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = updated.id,
                    action = "KHATA_UPDATED",
                    entityType = "KHATA",
                    entityId = updated.id,
                    description = "খাতা তথ্য আপডেট: $cleanName"
                )
            )
        }
    }

    suspend fun setDefaultKhata(id: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val target = khataDao.getKhataById(id)?.takeIf { !it.isDeleted } ?: return@withTransaction
            khataDao.clearDefaultKhata()
            khataDao.updateKhata(
                target.copy(
                    isDefault = true,
                    updatedAt = System.currentTimeMillis()
                )
            )
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = id,
                    action = "KHATA_DEFAULT_SET",
                    entityType = "KHATA",
                    entityId = id,
                    description = "ডিফল্ট খাতা নির্ধারণ: ${target.name}"
                )
            )
        }
    }

    suspend fun deleteKhata(id: Long): Long? = withContext(Dispatchers.IO) {
        db.withTransaction {
            if (khataDao.getActiveKhataCount() <= 1) return@withTransaction null
            val target = khataDao.getKhataById(id)?.takeIf { !it.isDeleted } ?: return@withTransaction null
            khataDao.softDeleteKhata(id)
            if (target.isDefault) {
                khataDao.clearDefaultKhata()
            }
            val remainingActive = khataDao.getAllKhatasSync()
                .filter { !it.isDeleted && it.id != id }
                .sortedWith(compareByDescending<KhataEntity> { it.isDefault }.thenBy { it.createdAt })
            val fallback = remainingActive.firstOrNull()
            if (target.isDefault && fallback != null && !fallback.isDefault) {
                khataDao.setDefaultKhata(fallback.id)
            }
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = id,
                    action = "KHATA_DELETED",
                    entityType = "KHATA",
                    entityId = id,
                    description = "খাতা মুছে ফেলা হয়েছে: ${target.name} (ID: $id)"
                )
            )
            fallback?.id
        }
    }

    suspend fun ensureDefaultKhata(defaultName: String = "দোকানের খাতা", businessName: String = "আমার দোকান"): Long = withContext(Dispatchers.IO) {
        val existing = khataDao.getDefaultKhata()
        if (existing != null) {
            existing.id
        } else {
            val count = khataDao.getActiveKhataCount()
            if (count > 0) {
                val list = khataDao.getAllKhatasSync().filter { !it.isDeleted }
                list.firstOrNull()?.id ?: createKhata(defaultName, "", businessName, true)
            } else {
                createKhata(defaultName, "", businessName, true)
            }
        }
    }

    // Customers
    fun getCustomers(khataId: Long): Flow<List<CustomerEntity>> = customerDao.getCustomersByKhata(khataId)
    fun getAllCustomersFlow(): Flow<List<CustomerEntity>> = customerDao.getAllCustomersFlow()
    fun searchCustomers(khataId: Long, query: String): Flow<List<CustomerEntity>> = customerDao.searchCustomers(khataId, query)
    fun getCustomerByIdFlow(id: Long): Flow<CustomerEntity?> = customerDao.getCustomerByIdFlow(id)

    suspend fun getCustomerById(id: Long): CustomerEntity? = withContext(Dispatchers.IO) {
        customerDao.getCustomerById(id)
    }

    suspend fun addCustomer(
        khataId: Long,
        name: String,
        phone: String,
        address: String = "",
        businessName: String = "",
        notes: String = "",
        initialBalance: Long = 0L,
        photoUri: String? = null,
        isBangla: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        db.withTransaction {
            val cleanName = SecurityUtils.sanitizeTextInput(name, 120)
            val customer = CustomerEntity(
                khataId = khataId,
                name = cleanName,
                phone = SecurityUtils.sanitizeTextInput(phone, 30),
                address = SecurityUtils.sanitizeTextInput(address, 250),
                businessName = SecurityUtils.sanitizeTextInput(businessName, 120),
                notes = SecurityUtils.sanitizeTextInput(notes, 500),
                photoUri = photoUri,
                currentBalance = 0L,
                totalCredit = 0L,
                totalPayment = 0L
            )
            val customerId = customerDao.insertCustomer(customer)
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = khataId,
                    action = "CUSTOMER_CREATED",
                    entityType = "CUSTOMER",
                    entityId = customerId,
                    description = "নতুন কাস্টমার যোগ: $cleanName"
                )
            )

            // If there's an opening balance
            if (initialBalance != 0L) {
                val type = if (initialBalance > 0) TransactionType.CREDIT else TransactionType.PAYMENT
                val amount = kotlin.math.abs(initialBalance)
                addTransaction(
                    khataId = khataId,
                    customerId = customerId,
                    type = type,
                    amount = amount,
                    note = if (isBangla) "পূর্বের বকেয়া / প্রারম্ভিক জের" else "Opening Balance",
                    category = if (isBangla) "প্রারম্ভিক জের" else "Opening Balance"
                )
            }
            customerId
        }
    }

    suspend fun updateCustomer(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        customerDao.updateCustomer(customer.copy(updatedAt = System.currentTimeMillis()))
        auditLogDao.insertLog(
            AuditLogEntity(
                khataId = customer.khataId,
                action = "CUSTOMER_UPDATED",
                entityType = "CUSTOMER",
                entityId = customer.id,
                description = "কাস্টমার তথ্য আপডেট: ${customer.name}"
            )
        )
    }

    suspend fun softDeleteCustomer(id: Long) = withContext(Dispatchers.IO) {
        val customer = customerDao.getCustomerById(id)
        customerDao.softDeleteCustomer(id)
        auditLogDao.insertLog(
            AuditLogEntity(
                khataId = customer?.khataId,
                action = "CUSTOMER_DELETED",
                entityType = "CUSTOMER",
                entityId = id,
                description = "কাস্টমার ট্র্যাশে পাঠানো হয়েছে: ${customer?.name ?: "ID: $id"}"
            )
        )
    }

    suspend fun restoreCustomer(id: Long) = withContext(Dispatchers.IO) {
        val customer = customerDao.getCustomerById(id)
        customerDao.restoreCustomer(id)
        auditLogDao.insertLog(
            AuditLogEntity(
                khataId = customer?.khataId,
                action = "CUSTOMER_RESTORED",
                entityType = "CUSTOMER",
                entityId = id,
                description = "কাস্টমার পুনরুদ্ধার করা হয়েছে: ${customer?.name ?: "ID: $id"}"
            )
        )
    }

    suspend fun permanentlyDeleteCustomer(id: Long): List<String> = withContext(Dispatchers.IO) {
        db.withTransaction {
            val attachments = transactionDao.getAttachmentUrisForCustomerSync(id)
            transactionDao.deleteTransactionsForCustomer(id)
            reminderDao.deleteRemindersForCustomer(id)
            customerDao.permanentlyDeleteCustomer(id)
            attachments
        }
    }

    suspend fun getPendingRemindersForCustomerSync(customerId: Long): List<ReminderEntity> = withContext(Dispatchers.IO) {
        reminderDao.getPendingRemindersForCustomerSync(customerId)
    }

    // Summary & Analytics
    fun getAllKhataStats(): Flow<List<KhataStatsRow>> = customerDao.getAllKhataStats()
    fun getCustomerBalanceSummary(khataId: Long): Flow<CustomerBalanceSummary> = customerDao.getCustomerBalanceSummary(khataId)
    fun getTransactionSummarySince(khataId: Long, startDate: Long): Flow<TransactionSummaryStats> = transactionDao.getTransactionSummarySince(khataId, startDate)
    fun getTransactionsSince(khataId: Long, startDate: Long): Flow<List<TransactionEntity>> = transactionDao.getTransactionsSince(khataId, startDate)

    // Transactions
    fun getTransactionsForKhata(khataId: Long): Flow<List<TransactionEntity>> = transactionDao.getTransactionsForKhata(khataId)
    fun getRecentTransactions(khataId: Long, limit: Int = 15): Flow<List<TransactionEntity>> = transactionDao.getRecentTransactions(khataId, limit)
    fun getTransactionsForCustomer(customerId: Long): Flow<List<TransactionEntity>> = transactionDao.getTransactionsForCustomer(customerId)
    fun getTransactionsInRange(khataId: Long, start: Long, end: Long): Flow<List<TransactionEntity>> = transactionDao.getTransactionsInRange(khataId, start, end)

    suspend fun getTransactionById(id: Long): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getTransactionById(id)
    }

    suspend fun addTransaction(
        khataId: Long,
        customerId: Long,
        type: TransactionType,
        amount: Long,
        quantity: Double? = null,
        unitPrice: Long? = null,
        discount: Long? = null,
        note: String = "",
        category: String = "",
        attachmentUri: String? = null,
        date: Long = System.currentTimeMillis()
    ): Long = withContext(Dispatchers.IO) {
        if (amount <= 0L) return@withContext -1L
        db.withTransaction {
            val customer = customerDao.getCustomerById(customerId) ?: return@withTransaction -1L
            val prevBalance = customer.currentBalance

            // Deterministic balance calculation
            val newBalance = if (type == TransactionType.CREDIT) {
                prevBalance + amount
            } else {
                prevBalance - amount
            }

            val transaction = TransactionEntity(
                khataId = khataId,
                customerId = customerId,
                type = type.name,
                amount = amount,
                previousBalance = prevBalance,
                newBalance = newBalance,
                quantity = quantity,
                unitPrice = unitPrice,
                discount = discount,
                note = SecurityUtils.sanitizeTextInput(note, 500),
                category = SecurityUtils.sanitizeTextInput(category, 80),
                attachmentUri = attachmentUri,
                date = date
            )
            val txnId = transactionDao.insertTransaction(transaction)

            // Update customer balances deterministically
            val newTotalCredit = if (type == TransactionType.CREDIT) customer.totalCredit + amount else customer.totalCredit
            val newTotalPayment = if (type == TransactionType.PAYMENT) customer.totalPayment + amount else customer.totalPayment

            customerDao.updateCustomer(
                customer.copy(
                    currentBalance = newBalance,
                    totalCredit = newTotalCredit,
                    totalPayment = newTotalPayment,
                    totalTransactions = customer.totalTransactions + 1,
                    lastTransactionDate = date,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val typeText = if (type == TransactionType.CREDIT) "পাওনা" else "জমা"
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = khataId,
                    action = "TRANSACTION_ADDED",
                    entityType = "TRANSACTION",
                    entityId = txnId,
                    description = "$typeText ৳$amount যুক্ত হয়েছে (${customer.name})"
                )
            )

            txnId
        }
    }

    suspend fun softDeleteTransaction(id: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val txn = transactionDao.getTransactionById(id) ?: return@withTransaction
            transactionDao.softDeleteTransaction(id)
            recalculateCustomerMetricsInternal(txn.customerId)
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = txn.khataId,
                    action = "TRANSACTION_DELETED",
                    entityType = "TRANSACTION",
                    entityId = id,
                    description = "লেনদেন ট্র্যাশে পাঠানো হয়েছে (ID: $id, ৳${txn.amount})"
                )
            )
        }
    }

    suspend fun restoreTransaction(id: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val txn = transactionDao.getTransactionById(id) ?: return@withTransaction
            transactionDao.restoreTransaction(id)
            recalculateCustomerMetricsInternal(txn.customerId)
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = txn.khataId,
                    action = "TRANSACTION_RESTORED",
                    entityType = "TRANSACTION",
                    entityId = id,
                    description = "লেনদেন পুনরুদ্ধার করা হয়েছে (ID: $id)"
                )
            )
        }
    }

    suspend fun permanentlyDeleteTransaction(id: Long): String? = withContext(Dispatchers.IO) {
        db.withTransaction {
            val txn = transactionDao.getTransactionById(id)
            transactionDao.permanentlyDeleteTransaction(id)
            if (txn != null) {
                recalculateCustomerMetricsInternal(txn.customerId)
            }
            txn?.attachmentUri
        }
    }

    suspend fun updateTransaction(
        id: Long,
        amount: Long,
        type: TransactionType,
        quantity: Double? = null,
        unitPrice: Long? = null,
        discount: Long? = null,
        note: String = "",
        category: String = "",
        attachmentUri: String? = null,
        date: Long = System.currentTimeMillis(),
        newCustomerId: Long? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (amount <= 0L) return@withContext false
        db.withTransaction {
            val oldTxn = transactionDao.getTransactionById(id) ?: return@withTransaction false
            val targetCustomerId = newCustomerId ?: oldTxn.customerId
            val cleanNote = SecurityUtils.sanitizeTextInput(note, 500)
            val cleanCategory = SecurityUtils.sanitizeTextInput(category, 80)

            // Detailed Audit Record Generation
            val changes = mutableListOf<String>()
            if (oldTxn.type != type.name) {
                val oldTypeStr = if (oldTxn.type == TransactionType.CREDIT.name) "পাওনা" else "জমা"
                val newTypeStr = if (type == TransactionType.CREDIT) "পাওনা" else "জমা"
                changes.add("Type: $oldTypeStr → $newTypeStr")
            }
            if (oldTxn.amount != amount) {
                changes.add("Amount: ৳${oldTxn.amount} → ৳$amount")
            }
            if (oldTxn.quantity != quantity) {
                changes.add("Quantity: ${oldTxn.quantity ?: "-"} → ${quantity ?: "-"}")
            }
            if (oldTxn.unitPrice != unitPrice) {
                changes.add("Unit Price: ৳${oldTxn.unitPrice ?: 0} → ৳${unitPrice ?: 0}")
            }
            if (oldTxn.discount != discount) {
                changes.add("Discount: ৳${oldTxn.discount ?: 0} → ৳${discount ?: 0}")
            }
            if (oldTxn.note != cleanNote) {
                changes.add("Note: \"${oldTxn.note}\" → \"$cleanNote\"")
            }
            if (oldTxn.category != cleanCategory) {
                changes.add("Category: ${oldTxn.category.ifEmpty { "-" }} → $cleanCategory")
            }
            val sdf = tlAuditDateFormat.get()!!
            if (oldTxn.date != date) {
                changes.add("Date: ${sdf.format(Date(oldTxn.date))} → ${sdf.format(Date(date))}")
            }
            if (oldTxn.attachmentUri != attachmentUri) {
                changes.add("Attachment: ${if (attachmentUri != null) "Updated" else "Removed"}")
            }
            if (oldTxn.customerId != targetCustomerId) {
                val oldCust = customerDao.getCustomerById(oldTxn.customerId)
                val newCust = customerDao.getCustomerById(targetCustomerId)
                changes.add("Customer: ${oldCust?.name ?: oldTxn.customerId} → ${newCust?.name ?: targetCustomerId}")
            }

            val now = System.currentTimeMillis()
            val formattedModifiedDate = sdf.format(Date(now))
            val changeBody = if (changes.isNotEmpty()) changes.joinToString("\n") else "No field values changed"
            val auditDescription = "Transaction edited\n$changeBody\nModified: $formattedModifiedDate"

            // Update preserving original transaction ID and createdAt
            val updated = oldTxn.copy(
                customerId = targetCustomerId,
                type = type.name,
                amount = amount,
                quantity = quantity,
                unitPrice = unitPrice,
                discount = discount,
                note = cleanNote,
                category = cleanCategory,
                attachmentUri = attachmentUri,
                date = date,
                updatedAt = now
            )
            transactionDao.updateTransaction(updated)

            // Insert audit log
            auditLogDao.insertLog(
                AuditLogEntity(
                    khataId = oldTxn.khataId,
                    action = "TRANSACTION_EDITED",
                    entityType = "TRANSACTION",
                    entityId = id,
                    description = auditDescription,
                    timestamp = now
                )
            )

            // Recalculate customer metrics deterministically from complete transaction history
            if (targetCustomerId != oldTxn.customerId) {
                recalculateCustomerMetricsInternal(oldTxn.customerId)
                recalculateCustomerMetricsInternal(targetCustomerId)
            } else {
                recalculateCustomerMetricsInternal(targetCustomerId)
            }

            true
        }
    }

    /**
     * Recalculates customer balance, total credit, total payment, and transaction count
     * purely deterministically from active transactions.
     * Also batch-updates each transaction's running previousBalance and newBalance in the ledger.
     */
    suspend fun recalculateCustomerMetrics(customerId: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            recalculateCustomerMetricsInternal(customerId)
        }
    }

    private suspend fun recalculateCustomerMetricsInternal(customerId: Long) {
        val customer = customerDao.getCustomerById(customerId) ?: return
        val allTxns = transactionDao.getActiveTransactionsForCustomerSync(customerId)

        var runningBalance = 0L
        var totalCredit = 0L
        var totalPayment = 0L
        var lastDate: Long? = null
        val changedTxns = mutableListOf<TransactionEntity>()

        for (t in allTxns) {
            val prevBalance = runningBalance
            if (t.type == TransactionType.CREDIT.name) {
                totalCredit += t.amount
                runningBalance += t.amount
            } else {
                totalPayment += t.amount
                runningBalance -= t.amount
            }
            val newBal = runningBalance

            if (t.previousBalance != prevBalance || t.newBalance != newBal) {
                changedTxns.add(
                    t.copy(
                        previousBalance = prevBalance,
                        newBalance = newBal
                    )
                )
            }
            lastDate = t.date
        }

        if (changedTxns.isNotEmpty()) {
            transactionDao.updateTransactions(changedTxns)
        }

        customerDao.updateCustomer(
            customer.copy(
                currentBalance = runningBalance,
                totalCredit = totalCredit,
                totalPayment = totalPayment,
                totalTransactions = allTxns.size,
                lastTransactionDate = lastDate,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // Reminders
    fun getPendingReminders(khataId: Long): Flow<List<ReminderEntity>> = reminderDao.getPendingReminders(khataId)
    suspend fun addReminder(khataId: Long, customerId: Long, dateTime: Long, note: String): Long = withContext(Dispatchers.IO) {
        reminderDao.insertReminder(
            ReminderEntity(
                khataId = khataId,
                customerId = customerId,
                dateTime = dateTime,
                note = note
            )
        )
    }
    suspend fun markReminderCompleted(id: Long) = withContext(Dispatchers.IO) {
        reminderDao.markCompleted(id)
    }
    suspend fun deleteReminder(reminder: ReminderEntity) = withContext(Dispatchers.IO) {
        reminderDao.deleteReminder(reminder)
    }

    // Trash
    fun getTrashCustomers(): Flow<List<CustomerEntity>> = customerDao.getTrashCustomers()
    fun getTrashTransactions(): Flow<List<TransactionEntity>> = transactionDao.getTrashTransactions()
    suspend fun emptyTrash(): List<String> = withContext(Dispatchers.IO) {
        db.withTransaction {
            val trashedCustomerIds = customerDao.getAllCustomersSync()
                .filter { it.isDeleted }
                .map { it.id }
            val attachmentUris = mutableListOf<String>()
            attachmentUris.addAll(transactionDao.getTrashAttachmentUris())
            for (cId in trashedCustomerIds) {
                attachmentUris.addAll(transactionDao.getAttachmentUrisForCustomerSync(cId))
                transactionDao.deleteTransactionsForCustomer(cId)
                reminderDao.deleteRemindersForCustomer(cId)
            }
            customerDao.emptyTrash()
            transactionDao.emptyTrash()
            auditLogDao.insertLog(
                AuditLogEntity(
                    action = "TRASH_EMPTIED",
                    entityType = "TRASH",
                    description = "রিসাইকেল বিন সম্পূর্ণ খালি করা হয়েছে"
                )
            )
            attachmentUris.distinct()
        }
    }

    // Audit logs
    fun getRecentAuditLogs(limit: Int = 100): Flow<List<AuditLogEntity>> = auditLogDao.getRecentLogs(limit)

    // Backups
    fun getAllBackups(): Flow<List<BackupEntity>> = backupDao.getAllBackups()
    suspend fun recordBackup(fileName: String, filePath: String, sizeBytes: Long, cCount: Int, tCount: Int, kCount: Int) = withContext(Dispatchers.IO) {
        backupDao.insertBackup(
            BackupEntity(
                fileName = fileName,
                filePath = filePath,
                sizeBytes = sizeBytes,
                customerCount = cCount,
                transactionCount = tCount,
                khataCount = kCount
            )
        )
    }
    suspend fun deleteBackup(backup: BackupEntity) = withContext(Dispatchers.IO) {
        backupDao.deleteBackup(backup)
    }

    suspend fun getAllBackupsSync(): List<BackupEntity> = withContext(Dispatchers.IO) {
        backupDao.getAllBackupsSync()
    }

    suspend fun getTotalCustomerCount(): Int = withContext(Dispatchers.IO) {
        customerDao.getTotalActiveCustomerCount()
    }

    suspend fun getTotalTransactionCount(): Int = withContext(Dispatchers.IO) {
        transactionDao.getTotalActiveTransactionCount()
    }

    suspend fun isDatabaseEmpty(): Boolean = withContext(Dispatchers.IO) {
        customerDao.getTotalActiveCustomerCount() == 0 && transactionDao.getTotalActiveTransactionCount() == 0
    }

    // Direct Access for Backup/Restore
    suspend fun getAllKhatasSync() = withContext(Dispatchers.IO) { khataDao.getAllKhatasSync() }
    suspend fun getAllCustomersSync() = withContext(Dispatchers.IO) { customerDao.getAllCustomersSync() }
    suspend fun getAllTransactionsSync() = withContext(Dispatchers.IO) { transactionDao.getAllTransactionsSync() }
    suspend fun getAllRemindersSync() = withContext(Dispatchers.IO) { reminderDao.getAllRemindersSync() }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        auditLogDao.insertLog(
            AuditLogEntity(
                action = "DATA_CLEARED",
                entityType = "SYSTEM",
                description = "সকল ডেটা মুছে ফেলা হয়েছে"
            )
        )
    }

    suspend fun restoreData(
        khatas: List<KhataEntity>,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        reminders: List<ReminderEntity>,
        merge: Boolean
    ) = withContext(Dispatchers.IO) {
        db.withTransaction {
            if (!merge) {
                db.clearAllTables()
            }
            if (khatas.isNotEmpty()) {
                khataDao.insertKhatas(khatas)
            }
            if (customers.isNotEmpty()) {
                customerDao.insertCustomers(customers)
            }
            if (transactions.isNotEmpty()) {
                transactionDao.insertTransactions(transactions)
            }
            if (reminders.isNotEmpty()) {
                reminderDao.insertReminders(reminders)
            }
            // Recalculate balances deterministically inside the same transaction
            for (c in customers) {
                recalculateCustomerMetricsInternal(c.id)
            }
            auditLogDao.insertLog(
                AuditLogEntity(
                    action = if (merge) "RESTORE_MERGE" else "RESTORE_FULL",
                    entityType = "BACKUP",
                    description = "ব্যাকআপ রিস্টোর সম্পন্ন হয়েছে (${customers.size} কাস্টমার, ${transactions.size} লেনদেন)"
                )
            )
        }
    }
}
