package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.dao.KhataStatsRow
import com.example.data.database.AppDatabase
import com.example.data.entities.AuditLogEntity
import com.example.data.entities.BackupEntity
import com.example.data.entities.CustomerEntity
import com.example.data.entities.KhataEntity
import com.example.data.entities.ReminderEntity
import com.example.data.entities.TransactionEntity
import com.example.data.preferences.PinVerificationResult
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TallyRepository
import android.net.Uri
import com.example.domain.backup.BackupPreviewInfo
import com.example.domain.backup.LocalBackupManager
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AutoBackupSchedule
import com.example.domain.model.ChartBarData
import com.example.domain.model.CustomerFilter
import com.example.domain.model.CustomerSort
import com.example.domain.model.DashboardSummary
import com.example.domain.model.ReceiptData
import com.example.domain.model.TransactionType
import com.example.domain.scheduler.AutoBackupScheduler
import com.example.domain.scheduler.ReminderNotificationScheduler
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.utils.BanglaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    val repository: TallyRepository
    val preferences: UserPreferences

    init {
        val db = AppDatabase.getInstance(application)
        repository = TallyRepository(db)
        preferences = UserPreferences(application)

        // Ensure default Khata exists, migrate any legacy plaintext PIN, run due auto-backup, and check for backups on background thread
        viewModelScope.launch(Dispatchers.IO) {
            preferences.migrateLegacyPinIfNeeded()
            repository.ensureDefaultKhata()
            val schedule = preferences.autoBackupSchedule.first()
            if (schedule != AutoBackupSchedule.OFF) {
                AutoBackupScheduler.scheduleAutoBackup(application, schedule)
                AutoBackupScheduler.runAutoBackupIfDue(application, repository, preferences)
            }
            checkAutoRestoreOnLaunch()
        }
    }

    // Preferences Flows - Eagerly loaded with non-null defaults to prevent initial blank frame
    val language: StateFlow<AppLanguage> = preferences.language
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.BANGLA)

    val themeMode: StateFlow<AppThemeMode> = preferences.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppThemeMode.SYSTEM)

    val privacyMode: StateFlow<Boolean> = preferences.privacyMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val pinEnabled: StateFlow<Boolean> = preferences.pinEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val biometricEnabled: StateFlow<Boolean> = preferences.biometricEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val pinLockoutUntil: StateFlow<Long> = preferences.pinLockoutUntil
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val isOnboardingDone: StateFlow<Boolean?> = preferences.isOnboardingDone
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)


    val businessName: StateFlow<String> = preferences.businessName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "আমার দোকান")

    val ownerName: StateFlow<String> = preferences.ownerName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val phone: StateFlow<String> = preferences.phone
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val address: StateFlow<String> = preferences.address
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val autoBackupSchedule: StateFlow<AutoBackupSchedule> = preferences.autoBackupSchedule
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoBackupSchedule.OFF)

    val lastAutoBackupAt: StateFlow<Long> = preferences.lastAutoBackupAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _pendingCustomerNavigationId = MutableStateFlow<Long?>(null)
    val pendingCustomerNavigationId: StateFlow<Long?> = _pendingCustomerNavigationId.asStateFlow()

    fun setPendingCustomerNavigation(customerId: Long?) {
        _pendingCustomerNavigationId.value = customerId
    }

    fun resolveCustomerForDeepLink(customerId: Long, onResult: (CustomerEntity?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val customer = repository.getCustomerById(customerId)?.takeIf { !it.isDeleted }
            if (customer != null && customer.khataId != activeKhataId.value) {
                preferences.setActiveKhataId(customer.khataId)
            }
            withContext(Dispatchers.Main) {
                onResult(customer)
            }
        }
    }

    fun observeCustomer(customerId: Long): kotlinx.coroutines.flow.Flow<CustomerEntity?> =
        repository.getCustomerByIdFlow(customerId)

    val onboardingDone: StateFlow<Boolean?> get() = isOnboardingDone

    val activeKhataId: StateFlow<Long> = preferences.activeKhataId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1L)

    val allKhatas: StateFlow<List<KhataEntity>> = repository.getActiveKhatas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedKhataIds: StateFlow<Set<Long>> = preferences.pinnedKhataIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val khataStatsMap: StateFlow<Map<Long, KhataStatsRow>> = repository.getAllKhataStats()
        .map { rows -> rows.associateBy { it.khataId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Active Khata object
    val activeKhata: StateFlow<KhataEntity?> = combine(activeKhataId, allKhatas) { id, list ->
        list.find { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Customer filters and search
    private val _customerSearchQuery = MutableStateFlow("")
    val customerSearchQuery = _customerSearchQuery.asStateFlow()
    val searchQuery: StateFlow<String> get() = customerSearchQuery

    private val _customerFilter = MutableStateFlow(CustomerFilter.ALL)
    val customerFilter = _customerFilter.asStateFlow()

    private val _customerSort = MutableStateFlow(CustomerSort.RECENT)
    val customerSort = _customerSort.asStateFlow()

    // Raw Customers for Active Khata
    val rawCustomers: StateFlow<List<CustomerEntity>> = activeKhataId.flatMapLatest { khataId ->
        repository.getCustomers(khataId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered & Sorted Customers
    val filteredCustomers: StateFlow<List<CustomerEntity>> = combine(
        rawCustomers,
        _customerSearchQuery,
        _customerFilter,
        _customerSort
    ) { list, query, filter, sort ->
        var result = list

        // 1. Search Query with zero string allocations
        if (query.isNotBlank()) {
            val q = query.trim()
            result = result.filter {
                it.name.contains(q, ignoreCase = true) ||
                it.phone.contains(q) ||
                it.businessName.contains(q, ignoreCase = true) ||
                it.notes.contains(q, ignoreCase = true)
            }
        }

        // 2. Filter
        result = when (filter) {
            CustomerFilter.ALL -> result
            CustomerFilter.DUE -> result.filter { it.currentBalance > 0 }
            CustomerFilter.ADVANCE -> result.filter { it.currentBalance < 0 }
            CustomerFilter.SETTLED -> result.filter { it.currentBalance == 0L }
        }

        // 3. Sort (zero-allocation case-insensitive comparison)
        when (sort) {
            CustomerSort.RECENT -> result.sortedByDescending { it.lastTransactionDate ?: it.createdAt }
            CustomerSort.BALANCE_HIGH_TO_LOW -> result.sortedByDescending { it.currentBalance }
            CustomerSort.NAME_AZ -> result.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Transactions for Active Khata
    val activeTransactions: StateFlow<List<TransactionEntity>> = activeKhataId.flatMapLatest { khataId ->
        repository.getTransactionsForKhata(khataId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeKhataTransactions: StateFlow<List<TransactionEntity>> get() = activeTransactions

    val recentTransactions: StateFlow<List<TransactionEntity>> = activeKhataId.flatMapLatest { khataId ->
        repository.getRecentTransactions(khataId, 20)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // High-performance SQLite-aggregated Dashboard Summary Metrics
    val dashboardSummary: StateFlow<DashboardSummary> = activeKhataId.flatMapLatest { khataId ->
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startOfMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        combine(
            repository.getCustomerBalanceSummary(khataId),
            repository.getTransactionSummarySince(khataId, startOfToday),
            repository.getTransactionSummarySince(khataId, startOfMonth)
        ) { balanceSummary, todayStats, monthStats ->
            DashboardSummary(
                totalReceivable = balanceSummary.totalReceivable,
                totalPayable = balanceSummary.totalPayable,
                todayCredit = todayStats.totalCredit,
                todayPayment = todayStats.totalPayment,
                totalCustomers = balanceSummary.totalCustomers,
                todayTxnCount = todayStats.txnCount,
                monthTxnCount = monthStats.txnCount,
                monthCredit = monthStats.totalCredit,
                monthPayment = monthStats.totalPayment
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    // Optimized 7-Day Chart Data: single-pass O(N) bucketing on Dispatchers.Default
    val chartData: StateFlow<List<ChartBarData>> = combine(
        activeKhataId.flatMapLatest { khataId ->
            val sevenDaysAgo = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -6)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            repository.getTransactionsSince(khataId, sevenDaysAgo)
        },
        language
    ) { txns, lang ->
        val isBangla = lang == AppLanguage.BANGLA
        val startBounds = LongArray(7)
        val endBounds = LongArray(7)
        val dayLabels = arrayOfNulls<String>(7)
        val fullDateLabels = arrayOfNulls<String>(7)

        val cal = Calendar.getInstance()
        val nowMs = System.currentTimeMillis()
        for (idx in 0 until 7) {
            val daysAgo = 6 - idx
            cal.timeInMillis = nowMs
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val startMs = cal.timeInMillis
            startBounds[idx] = startMs

            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            endBounds[idx] = if (daysAgo == 0) Long.MAX_VALUE else cal.timeInMillis

            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            dayLabels[idx] = when {
                daysAgo == 0 -> if (isBangla) "আজ" else "Today"
                daysAgo == 1 -> if (isBangla) "গতকাল" else "Y'day"
                else -> when (dayOfWeek) {
                    Calendar.SATURDAY -> if (isBangla) "শনি" else "Sat"
                    Calendar.SUNDAY -> if (isBangla) "রবি" else "Sun"
                    Calendar.MONDAY -> if (isBangla) "সোম" else "Mon"
                    Calendar.TUESDAY -> if (isBangla) "মঙ্গল" else "Tue"
                    Calendar.WEDNESDAY -> if (isBangla) "বুধ" else "Wed"
                    Calendar.THURSDAY -> if (isBangla) "বৃহ" else "Thu"
                    Calendar.FRIDAY -> if (isBangla) "শুক্র" else "Fri"
                    else -> ""
                }
            }
            fullDateLabels[idx] = BanglaUtils.formatDate(startMs, isBangla)
        }

        val credits = LongArray(7)
        val payments = LongArray(7)
        val minStart = startBounds[0]
        for (t in txns) {
            if (t.date < minStart) continue
            for (idx in 0 until 7) {
                if (t.date >= startBounds[idx] && t.date <= endBounds[idx]) {
                    if (t.type == TransactionType.CREDIT.name) {
                        credits[idx] += t.amount
                    } else {
                        payments[idx] += t.amount
                    }
                    break
                }
            }
        }

        val result = ArrayList<ChartBarData>(7)
        for (idx in 0 until 7) {
            result.add(
                ChartBarData(
                    label = dayLabels[idx] ?: "",
                    creditAmount = credits[idx],
                    paymentAmount = payments[idx],
                    fullDateLabel = fullDateLabels[idx] ?: "",
                    timestamp = startBounds[idx],
                    isToday = (idx == 6)
                )
            )
        }
        result
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Reminders
    val pendingReminders: StateFlow<List<ReminderEntity>> = activeKhataId.flatMapLatest { khataId ->
        repository.getPendingReminders(khataId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Trash
    val trashCustomers: StateFlow<List<CustomerEntity>> = repository.getTrashCustomers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashTransactions: StateFlow<List<TransactionEntity>> = repository.getTrashTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomerNamesMap: StateFlow<Map<Long, String>> = repository.getAllCustomersFlow()
        .map { customers ->
            buildMap {
                for (c in customers) {
                    put(c.id, c.name)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Audit Logs
    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.getRecentAuditLogs(100)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Backups
    val backups: StateFlow<List<BackupEntity>> = repository.getAllBackups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val backupRecords: StateFlow<List<BackupEntity>> get() = backups

    private val _detectedBackupForAutoRestore = MutableStateFlow<BackupPreviewInfo?>(null)
    val detectedBackupForAutoRestore: StateFlow<BackupPreviewInfo?> = _detectedBackupForAutoRestore.asStateFlow()

    private val _isRestoringBackup = MutableStateFlow(false)
    val isRestoringBackup: StateFlow<Boolean> = _isRestoringBackup.asStateFlow()

    // App Lock State
    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked = _isAppUnlocked.asStateFlow()

    fun unlockApp() {
        _isAppUnlocked.value = true
    }

    fun unlockWithBiometric() {
        _isAppUnlocked.value = true
        viewModelScope.launch {
            preferences.resetPinAttempts()
        }
    }

    private var suppressNextAutoLock: Boolean = false

    fun suppressNextAutoLock() {
        suppressNextAutoLock = true
    }

    fun clearAutoLockSuppression() {
        suppressNextAutoLock = false
    }

    fun lockApp() {
        if (suppressNextAutoLock) {
            suppressNextAutoLock = false
            return
        }
        if (pinEnabled.value) {
            _isAppUnlocked.value = false
        }
    }

    fun verifyPin(pin: String, onResult: (PinVerificationResult) -> Unit) {
        viewModelScope.launch {
            val result = preferences.verifyPin(pin)
            onResult(result)
        }
    }

    // Search and Filters
    fun setSearchQuery(query: String) {
        _customerSearchQuery.value = query
    }

    fun setCustomerFilter(filter: CustomerFilter) {
        _customerFilter.value = filter
    }

    fun setCustomerSort(sort: CustomerSort) {
        _customerSort.value = sort
    }

    // Preferences Actions
    fun togglePrivacyMode() {
        viewModelScope.launch {
            preferences.setPrivacyMode(!privacyMode.value)
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (language.value == AppLanguage.BANGLA) AppLanguage.ENGLISH else AppLanguage.BANGLA
            preferences.setLanguage(next)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setPin(pin: String, enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPin(pin, enabled)
            if (!enabled) _isAppUnlocked.value = true
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBiometricEnabled(enabled)
        }
    }

    fun setAutoBackup(schedule: AutoBackupSchedule) {
        viewModelScope.launch {
            preferences.setAutoBackup(schedule)
            AutoBackupScheduler.scheduleAutoBackup(getApplication(), schedule)
            if (schedule != AutoBackupSchedule.OFF) {
                AutoBackupScheduler.runAutoBackupIfDue(getApplication(), repository, preferences)
            }
        }
    }

    fun updateBusinessDetails(name: String, owner: String, phone: String, address: String) {
        viewModelScope.launch {
            preferences.setBusinessDetails(name, owner, phone, address)
        }
    }

    // Khata Actions
    fun switchKhata(id: Long) {
        viewModelScope.launch {
            preferences.setActiveKhataId(id)
        }
    }

    fun togglePinKhata(id: Long) {
        viewModelScope.launch {
            preferences.togglePinnedKhata(id)
        }
    }

    fun setDefaultKhata(id: Long) {
        viewModelScope.launch {
            repository.setDefaultKhata(id)
        }
    }

    fun createKhata(
        name: String,
        description: String = "",
        businessName: String = "",
        isDefault: Boolean = false,
        switchImmediately: Boolean = true,
        onCreated: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val id = repository.createKhata(
                name = name,
                description = description,
                businessName = businessName,
                isDefault = isDefault
            )
            if (switchImmediately) {
                preferences.setActiveKhataId(id)
            }
            onCreated?.invoke(id)
        }
    }

    fun updateKhata(khata: KhataEntity) {
        viewModelScope.launch {
            repository.updateKhata(khata)
        }
    }

    fun deleteKhata(id: Long) {
        viewModelScope.launch {
            val fallbackId = repository.deleteKhata(id)
            preferences.removePinnedKhata(id)
            if (activeKhataId.value == id && fallbackId != null) {
                preferences.setActiveKhataId(fallbackId)
            }
        }
    }

    // Customer Actions
    fun addCustomer(
        name: String,
        phone: String,
        address: String = "",
        businessName: String = "",
        notes: String = "",
        initialBalance: Long = 0L,
        onSuccess: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val id = repository.addCustomer(
                khataId = activeKhataId.value,
                name = name,
                phone = phone,
                address = address,
                businessName = businessName,
                notes = notes,
                initialBalance = initialBalance,
                isBangla = language.value == AppLanguage.BANGLA
            )
            onSuccess?.invoke(id)
        }
    }

    fun updateCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.updateCustomer(customer)
        }
    }

    fun deleteCustomer(id: Long) {
        viewModelScope.launch {
            val pendingReminders = repository.getPendingRemindersForCustomerSync(id)
            for (r in pendingReminders) {
                ReminderNotificationScheduler.cancelReminder(getApplication(), r.id)
            }
            repository.softDeleteCustomer(id)
        }
    }

    fun restoreCustomer(id: Long) {
        viewModelScope.launch {
            repository.restoreCustomer(id)
            val customer = repository.getCustomerById(id)
            if (customer != null) {
                val now = System.currentTimeMillis()
                val isBangla = language.value == AppLanguage.BANGLA
                val pendingReminders = repository.getPendingRemindersForCustomerSync(id)
                for (r in pendingReminders) {
                    if (r.dateTime > now + 5_000L) {
                        ReminderNotificationScheduler.scheduleReminder(
                            context = getApplication(),
                            reminderId = r.id,
                            customerId = id,
                            customerName = customer.name,
                            note = r.note,
                            triggerAtMs = r.dateTime,
                            isBangla = isBangla
                        )
                    }
                }
            }
        }
    }

    fun permanentlyDeleteCustomer(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val pendingReminders = repository.getPendingRemindersForCustomerSync(id)
            for (r in pendingReminders) {
                ReminderNotificationScheduler.cancelReminder(getApplication(), r.id)
            }
            val removedAttachments = repository.permanentlyDeleteCustomer(id)
            for (uri in removedAttachments) {
                AttachmentStorageManager.deleteAttachmentIfInternal(getApplication(), uri)
            }
        }
    }

    // Transaction Actions
    fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amount: Long,
        quantity: Double? = null,
        unitPrice: Long? = null,
        discount: Long? = null,
        note: String = "",
        category: String = "",
        attachmentUri: String? = null,
        date: Long = System.currentTimeMillis(),
        onSuccess: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val txnId = repository.addTransaction(
                khataId = activeKhataId.value,
                customerId = customerId,
                type = type,
                amount = amount,
                quantity = quantity,
                unitPrice = unitPrice,
                discount = discount,
                note = note,
                category = category,
                attachmentUri = attachmentUri,
                date = date
            )
            onSuccess?.invoke(txnId)
        }
    }

    fun updateTransaction(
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
        newCustomerId: Long? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val oldAttachmentUri = repository.getTransactionById(id)?.attachmentUri
            val updated = repository.updateTransaction(
                id = id,
                amount = amount,
                type = type,
                quantity = quantity,
                unitPrice = unitPrice,
                discount = discount,
                note = note,
                category = category,
                attachmentUri = attachmentUri,
                date = date,
                newCustomerId = newCustomerId
            )
            if (updated) {
                if (oldAttachmentUri != null && oldAttachmentUri != attachmentUri) {
                    withContext(Dispatchers.IO) {
                        AttachmentStorageManager.deleteAttachmentIfInternal(getApplication(), oldAttachmentUri)
                    }
                }
                onSuccess?.invoke()
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.softDeleteTransaction(id)
        }
    }

    fun restoreTransaction(id: Long) {
        viewModelScope.launch {
            repository.restoreTransaction(id)
        }
    }

    fun permanentlyDeleteTransaction(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val removedUri = repository.permanentlyDeleteTransaction(id)
            AttachmentStorageManager.deleteAttachmentIfInternal(getApplication(), removedUri)
        }
    }

    // Reminders
    fun addReminder(customerId: Long, dateTime: Long, note: String, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val isBangla = language.value == AppLanguage.BANGLA
            val id = repository.addReminder(activeKhataId.value, customerId, dateTime, note)
            val customer = rawCustomers.value.find { it.id == customerId } ?: repository.getCustomerById(customerId)
            val customerName = customer?.name ?: if (isBangla) "কাস্টমার" else "Customer"
            ReminderNotificationScheduler.scheduleReminder(
                context = getApplication(),
                reminderId = id,
                customerId = customerId,
                customerName = customerName,
                note = note,
                triggerAtMs = dateTime,
                isBangla = isBangla
            )
            onSaved?.invoke()
        }
    }

    fun markReminderCompleted(id: Long) {
        viewModelScope.launch {
            repository.markReminderCompleted(id)
            ReminderNotificationScheduler.cancelReminder(getApplication(), id)
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.deleteReminder(reminder)
            ReminderNotificationScheduler.cancelReminder(getApplication(), reminder.id)
        }
    }

    // Trash
    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            val removedAttachments = repository.emptyTrash()
            for (uri in removedAttachments) {
                AttachmentStorageManager.deleteAttachmentIfInternal(getApplication(), uri)
            }
        }
    }

    // Onboarding finish
    fun finishOnboarding(
        businessName: String,
        ownerName: String,
        phone: String,
        language: AppLanguage
    ) {
        viewModelScope.launch {
            preferences.setBusinessDetails(businessName, ownerName, phone, "")
            preferences.setLanguage(language)
            val defaultId = repository.ensureDefaultKhata()
            val current = repository.getKhataById(defaultId)
            if (current != null) {
                val defaultKhataName = if (language == AppLanguage.BANGLA) "মূল খাতা" else "Main Ledger"
                repository.updateKhata(current.copy(name = defaultKhataName, businessName = businessName))
                preferences.setActiveKhataId(current.id)
            }
            preferences.setOnboardingDone(true)
            _isAppUnlocked.value = true
        }
    }

    fun finishOnboarding(businessName: String, khataName: String, pin: String) {
        viewModelScope.launch {
            preferences.setBusinessDetails(businessName, "", "", "")
            val defaultId = repository.ensureDefaultKhata()
            val current = repository.getKhataById(defaultId)
            if (current != null) {
                repository.updateKhata(current.copy(name = khataName, businessName = businessName))
                preferences.setActiveKhataId(current.id)
            } else {
                val newId = repository.createKhata(khataName, businessName = businessName, isDefault = true)
                preferences.setActiveKhataId(newId)
            }
            if (pin.isNotEmpty()) {
                preferences.setPin(pin, true)
            }
            preferences.setOnboardingDone(true)
            _isAppUnlocked.value = true
        }
    }

    fun updateProfile(business: String, owner: String, phoneNumber: String, addr: String) {
        updateBusinessDetails(business, owner, phoneNumber, addr)
    }

    fun renameKhata(khata: KhataEntity) {
        updateKhata(khata)
    }

    fun createCustomer(
        name: String,
        phone: String,
        address: String = "",
        businessName: String = "",
        notes: String = "",
        initialBalance: Long = 0L,
        onSuccess: ((Long) -> Unit)? = null
    ) {
        addCustomer(name, phone, address, businessName, notes, initialBalance, onSuccess)
    }

    fun createTransaction(
        customerId: Long,
        type: TransactionType,
        amount: Long,
        note: String = "",
        date: Long = System.currentTimeMillis(),
        quantity: Double? = null,
        unitPrice: Long? = null,
        discount: Long? = null,
        category: String = "",
        attachmentUri: String? = null,
        onSuccess: ((TransactionEntity) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val txnId = repository.addTransaction(
                khataId = activeKhataId.value,
                customerId = customerId,
                type = type,
                amount = amount,
                quantity = quantity,
                unitPrice = unitPrice,
                discount = discount,
                note = note,
                category = category,
                attachmentUri = attachmentUri,
                date = date
            )
            val txn = repository.getTransactionById(txnId)
            if (txn != null) {
                onSuccess?.invoke(txn)
            }
        }
    }

    fun createReminder(customerId: Long, dateTime: Long, note: String, onSaved: (() -> Unit)? = null) {
        addReminder(customerId, dateTime, note, onSaved)
    }

    fun checkAutoRestoreOnLaunch() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (repository.isDatabaseEmpty()) {
                    val latest = LocalBackupManager.getLatestBackupPreview(getApplication())
                    if (latest != null) {
                        _detectedBackupForAutoRestore.value = latest
                    }
                }
            } catch (_: Exception) { }
        }
    }

    fun dismissAutoRestore() {
        _detectedBackupForAutoRestore.value = null
    }

    fun restoreFromAutoDetectedBackup(file: File, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            _isRestoringBackup.value = true
            val existingReminders = repository.getAllRemindersSync()
            val payload = LocalBackupManager.restoreFromFile(getApplication(), file, repository, merge = false)
            if (payload != null) {
                for (oldReminder in existingReminders) {
                    ReminderNotificationScheduler.cancelReminder(getApplication(), oldReminder.id)
                }
                rescheduleRestoredReminders(payload.customers, payload.reminders)
                val primaryKhata = payload.khatas.firstOrNull { !it.isDeleted && it.isDefault }
                    ?: payload.khatas.firstOrNull { !it.isDeleted }
                    ?: payload.khatas.firstOrNull()
                if (primaryKhata != null) {
                    preferences.setActiveKhataId(primaryKhata.id)
                    if (primaryKhata.businessName.isNotEmpty()) {
                        preferences.setBusinessDetails(primaryKhata.businessName, "", "", "")
                    }
                }
                preferences.setOnboardingDone(true)
                _isAppUnlocked.value = true
                _detectedBackupForAutoRestore.value = null
                LocalBackupManager.syncBackups(getApplication(), repository)
                withContext(Dispatchers.Main) {
                    onSuccess?.invoke()
                }
            }
            _isRestoringBackup.value = false
        }
    }

    fun syncBackups() {
        viewModelScope.launch(Dispatchers.IO) {
            LocalBackupManager.syncBackups(getApplication(), repository)
        }
    }

    fun createBackup(
        onSuccess: ((BackupEntity) -> Unit)? = null,
        onError: (() -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = LocalBackupManager.createBackup(getApplication(), repository)
            withContext(Dispatchers.Main) {
                if (result != null) {
                    onSuccess?.invoke(result)
                } else {
                    onError?.invoke()
                }
            }
        }
    }

    fun importBackup(
        uri: Uri,
        onPreview: (BackupPreviewInfo) -> Unit,
        onError: () -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val preview = LocalBackupManager.importBackupFromUri(getApplication(), uri, repository)
            withContext(Dispatchers.Main) {
                if (preview != null) {
                    onPreview(preview)
                } else {
                    onError()
                }
            }
        }
    }

    fun restoreBackup(
        file: File,
        merge: Boolean,
        onSuccess: (() -> Unit)? = null,
        onError: (() -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _isRestoringBackup.value = true
            val existingReminders = if (!merge) repository.getAllRemindersSync() else emptyList()
            val payload = LocalBackupManager.restoreFromFile(getApplication(), file, repository, merge)
            if (payload != null) {
                if (!merge) {
                    for (oldReminder in existingReminders) {
                        ReminderNotificationScheduler.cancelReminder(getApplication(), oldReminder.id)
                    }
                }
                rescheduleRestoredReminders(payload.customers, payload.reminders)
                val primaryKhata = payload.khatas.firstOrNull { !it.isDeleted && it.isDefault }
                    ?: payload.khatas.firstOrNull { !it.isDeleted }
                    ?: payload.khatas.firstOrNull()
                if (primaryKhata != null) {
                    preferences.setActiveKhataId(primaryKhata.id)
                }
                LocalBackupManager.syncBackups(getApplication(), repository)
                withContext(Dispatchers.Main) {
                    onSuccess?.invoke()
                }
            } else {
                withContext(Dispatchers.Main) {
                    onError?.invoke()
                }
            }
            _isRestoringBackup.value = false
        }
    }

    private fun rescheduleRestoredReminders(
        customers: List<CustomerEntity>,
        reminders: List<ReminderEntity>
    ) {
        val now = System.currentTimeMillis()
        val isBangla = language.value == AppLanguage.BANGLA
        val customersById = customers.associateBy { it.id }
        for (r in reminders) {
            val customer = customersById[r.customerId]
            if (customer != null && !customer.isDeleted && !r.completed && r.dateTime > now + 5_000L) {
                ReminderNotificationScheduler.scheduleReminder(
                    context = getApplication(),
                    reminderId = r.id,
                    customerId = r.customerId,
                    customerName = customer.name,
                    note = r.note,
                    triggerAtMs = r.dateTime,
                    isBangla = isBangla
                )
            }
        }
    }

    fun deleteBackup(record: BackupEntity, onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val deleted = LocalBackupManager.deleteBackupFile(getApplication(), File(record.filePath))
            if (deleted) {
                repository.deleteBackup(record)
            }
            withContext(Dispatchers.Main) {
                onResult?.invoke(deleted)
            }
        }
    }

    fun permanentDeleteCustomer(id: Long) {
        permanentlyDeleteCustomer(id)
    }

    fun permanentDeleteTransaction(id: Long) {
        permanentlyDeleteTransaction(id)
    }


    // Generate receipt data for a transaction
    fun getReceiptData(transaction: TransactionEntity): ReceiptData {
        val isBangla = language.value == AppLanguage.BANGLA
        val customer = rawCustomers.value.find { it.id == transaction.customerId }
        val bizName = businessName.value.ifEmpty { if (isBangla) "টালি খাতা প্রো" else "Tally Khata Pro" }
        val kName = activeKhata.value?.name ?: if (isBangla) "খাতা" else "Ledger"

        return ReceiptData(
            receiptNo = "TK-${transaction.id}",
            businessName = bizName,
            khataName = kName,
            customerName = customer?.name ?: if (isBangla) "কাস্টমার" else "Customer",
            customerPhone = customer?.phone ?: "",
            dateString = BanglaUtils.formatDate(transaction.date, isBangla = isBangla),
            timeString = BanglaUtils.formatTime(transaction.date, isBangla = isBangla),
            previousBalance = transaction.previousBalance,
            transactionAmount = transaction.amount,
            transactionType = TransactionType.fromString(transaction.type),
            currentBalance = transaction.newBalance,
            note = transaction.note,
            category = transaction.category,
            attachmentUri = transaction.attachmentUri,
            ownerName = ownerName.value,
            businessPhone = phone.value,
            quantity = transaction.quantity,
            unitPrice = transaction.unitPrice,
            discount = transaction.discount
        )
    }
}
