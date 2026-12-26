package com.example.domain.backup

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.example.data.entities.BackupEntity
import com.example.data.entities.CustomerEntity
import com.example.data.entities.KhataEntity
import com.example.data.entities.ReminderEntity
import com.example.data.entities.TransactionEntity
import com.example.data.repository.TallyRepository
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupPreviewInfo(
    val file: File,
    val fileName: String,
    val dateString: String,
    val khataCount: Int,
    val customerCount: Int,
    val transactionCount: Int,
    val sizeBytes: Long,
    val timestampMs: Long = 0L
)

data class BackupPayload(
    val khatas: List<KhataEntity>,
    val customers: List<CustomerEntity>,
    val transactions: List<TransactionEntity>,
    val reminders: List<ReminderEntity>
)

object LocalBackupManager {

    private const val DIRECTORY_NAME = "TallyKhata"
    private const val FILE_PREFIX = "tally_backup_"
    private const val FILE_EXTENSION = ".json"
    private const val EXPECTED_APP_ID = "TallyKhataPro"
    private const val MAX_BACKUP_FILE_BYTES = 25L * 1024L * 1024L // 25 MB safety cap
    private const val MAX_RECORD_COUNT = 100_000

    private val tlTimestampFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    }

    private val tlDisplayDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    }

    /**
     * Returns all allowed backup directories for canonical path confinement checks.
     */
    private fun getAllowedBackupDirectories(context: Context): List<File> {
        val dirs = mutableListOf<File>()
        try {
            dirs.add(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), DIRECTORY_NAME))
        } catch (_: Exception) { }
        try {
            dirs.add(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), DIRECTORY_NAME))
        } catch (_: Exception) { }
        try {
            context.getExternalFilesDir(DIRECTORY_NAME)?.let { dirs.add(it) }
        } catch (_: Exception) { }
        dirs.add(File(context.filesDir, "backups"))
        return dirs
    }

    /**
     * Verifies that [file] is a regular TallyKhata backup file strictly inside an allowed
     * backup directory, preventing path traversal and arbitrary file read/delete.
     */
    fun isAllowedBackupFile(context: Context, file: File): Boolean {
        val name = file.name
        if (!name.startsWith(FILE_PREFIX) || !name.endsWith(FILE_EXTENSION)) {
            return false
        }
        return getAllowedBackupDirectories(context).any { dir ->
            SecurityUtils.isFileInsideDirectory(file, dir)
        }
    }

    /**
     * Dedicated public backup directory on external storage:
     * Primary: /storage/emulated/0/Documents/TallyKhata/
     * Secondary fallback: /storage/emulated/0/Download/TallyKhata/
     */
    private fun isDirectoryWritable(dir: File): Boolean {
        return try {
            if (!dir.exists() && !dir.mkdirs()) return false
            if (!dir.isDirectory) return false
            val probe = File(dir, ".tk_probe_${System.nanoTime()}")
            val created = probe.createNewFile()
            if (created) probe.delete()
            created
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Dedicated public backup directory on external storage:
     * Primary: /storage/emulated/0/Documents/TallyKhata/
     * Secondary fallback: /storage/emulated/0/Download/TallyKhata/
     * Falls back to app-private directories if Android 11+ Scoped Storage blocks writing
     * to a pre-existing folder owned by a prior install.
     */
    fun getPublicBackupDirectory(context: Context): File {
        try {
            val documentsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val tallyDocsDir = File(documentsDir, DIRECTORY_NAME)
            if (isDirectoryWritable(tallyDocsDir)) {
                return tallyDocsDir
            }
        } catch (_: Exception) { }

        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val tallyDownloadDir = File(downloadsDir, DIRECTORY_NAME)
            if (isDirectoryWritable(tallyDownloadDir)) {
                return tallyDownloadDir
            }
        } catch (_: Exception) { }

        val externalFiles = context.getExternalFilesDir(DIRECTORY_NAME)
        if (externalFiles != null && isDirectoryWritable(externalFiles)) {
            return externalFiles
        }

        return File(context.filesDir, "backups").apply { mkdirs() }
    }

    /**
     * Migrates any legacy backups from internal app-private storage (context.filesDir)
     * to the public Documents/TallyKhata/ folder so they are visible and persist after uninstall.
     */
    fun migrateLegacyBackups(context: Context) {
        try {
            val legacyDir = File(context.filesDir, "backups")
            if (legacyDir.exists() && legacyDir.isDirectory) {
                val publicDir = getPublicBackupDirectory(context)
                if (legacyDir.canonicalPath == publicDir.canonicalPath) return
                legacyDir.listFiles()?.forEach { file ->
                    if (file.isFile &&
                        file.name.startsWith(FILE_PREFIX) &&
                        file.name.endsWith(FILE_EXTENSION) &&
                        SecurityUtils.isFileInsideDirectory(file, legacyDir)
                    ) {
                        val destFile = File(publicDir, file.name)
                        if (SecurityUtils.isFileInsideDirectory(destFile, publicDir)) {
                            if (!destFile.exists()) {
                                file.copyTo(destFile, overwrite = false)
                                MediaScannerConnection.scanFile(
                                    context,
                                    arrayOf(destFile.absolutePath),
                                    arrayOf("application/json"),
                                    null
                                )
                            }
                            file.delete()
                        }
                    }
                }
            }
        } catch (_: Exception) { }
    }

    /**
     * Returns all physical backup files from public external storage (Documents/TallyKhata/ and Download/TallyKhata/),
     * sorted with the newest first.
     */
    fun getBackupFiles(context: Context): List<File> {
        val publicDir = getPublicBackupDirectory(context)
        val files = mutableListOf<File>()

        // 1. Check primary Documents/TallyKhata
        if (publicDir.exists() && publicDir.isDirectory) {
            publicDir.listFiles()?.filter {
                it.isFile &&
                    it.name.startsWith(FILE_PREFIX) &&
                    it.name.endsWith(FILE_EXTENSION) &&
                    SecurityUtils.isFileInsideDirectory(it, publicDir)
            }?.let { files.addAll(it) }
        }

        // 2. Check secondary Download/TallyKhata
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val downloadTallyDir = File(downloadsDir, DIRECTORY_NAME)
            if (downloadTallyDir.exists() && downloadTallyDir.isDirectory && downloadTallyDir.canonicalPath != publicDir.canonicalPath) {
                downloadTallyDir.listFiles()?.filter {
                    it.isFile &&
                        it.name.startsWith(FILE_PREFIX) &&
                        it.name.endsWith(FILE_EXTENSION) &&
                        SecurityUtils.isFileInsideDirectory(it, downloadTallyDir)
                }?.forEach { f ->
                    if (files.none { it.name == f.name }) {
                        files.add(f)
                    }
                }
            }
        } catch (_: Exception) { }

        return files.sortedByDescending { it.lastModified() }
    }

    /**
     * Inspects the latest available backup file in public storage for auto-restore prompts.
     */
    suspend fun getLatestBackupPreview(context: Context): BackupPreviewInfo? = withContext(Dispatchers.IO) {
        migrateLegacyBackups(context)
        val files = getBackupFiles(context)
        for (file in files) {
            val info = inspectBackupFile(context, file)
            if (info != null && (info.customerCount > 0 || info.transactionCount > 0 || info.khataCount > 0)) {
                return@withContext info
            }
        }
        null
    }

    /**
     * Synchronizes the Room database `backup_records` table with the actual files
     * in the public Documents/TallyKhata/ directory.
     */
    suspend fun syncBackups(context: Context, repository: TallyRepository): List<BackupEntity> = withContext(Dispatchers.IO) {
        try {
            migrateLegacyBackups(context)
            val filesOnDisk = getBackupFiles(context)
            val existingInDb = repository.getAllBackupsSync()

            // 1. Remove DB entries whose physical file was deleted from disk or outside allowed dirs
            for (dbEntry in existingInDb) {
                val f = File(dbEntry.filePath)
                if (!f.exists() || !isAllowedBackupFile(context, f)) {
                    repository.deleteBackup(dbEntry)
                }
            }

            // 2. Add files on disk that are not yet recorded in DB
            for (file in filesOnDisk) {
                val alreadyTracked = existingInDb.any { it.fileName == file.name || it.filePath == file.absolutePath }
                if (!alreadyTracked) {
                    val preview = inspectBackupFile(context, file)
                    if (preview != null) {
                        repository.recordBackup(
                            fileName = file.name,
                            filePath = file.absolutePath,
                            sizeBytes = file.length(),
                            cCount = preview.customerCount,
                            tCount = preview.transactionCount,
                            kCount = preview.khataCount
                        )
                    }
                }
            }

            repository.getAllBackupsSync()
        } catch (_: Exception) {
            repository.getAllBackupsSync()
        }
    }

    suspend fun createBackup(context: Context, repository: TallyRepository): BackupEntity? = withContext(Dispatchers.IO) {
        try {
            val khatas = repository.getAllKhatasSync()
            val customers = repository.getAllCustomersSync()
            val transactions = repository.getAllTransactionsSync()
            val reminders = repository.getAllRemindersSync()

            val payloadObj = JSONObject()

            // Khatas
            val kArray = JSONArray()
            for (k in khatas) {
                val obj = JSONObject()
                obj.put("id", k.id)
                obj.put("name", k.name)
                obj.put("description", k.description)
                obj.put("businessName", k.businessName)
                obj.put("isDefault", k.isDefault)
                obj.put("isDeleted", k.isDeleted)
                obj.put("createdAt", k.createdAt)
                obj.put("updatedAt", k.updatedAt)
                kArray.put(obj)
            }
            payloadObj.put("khatas", kArray)

            // Customers
            val cArray = JSONArray()
            for (c in customers) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("khataId", c.khataId)
                obj.put("name", c.name)
                obj.put("phone", c.phone)
                obj.put("address", c.address)
                obj.put("businessName", c.businessName)
                obj.put("notes", c.notes)
                obj.put("photoUri", c.photoUri ?: "")
                obj.put("currentBalance", c.currentBalance)
                obj.put("totalCredit", c.totalCredit)
                obj.put("totalPayment", c.totalPayment)
                obj.put("totalTransactions", c.totalTransactions)
                obj.put("lastTransactionDate", c.lastTransactionDate ?: 0L)
                obj.put("isDeleted", c.isDeleted)
                obj.put("createdAt", c.createdAt)
                obj.put("updatedAt", c.updatedAt)
                cArray.put(obj)
            }
            payloadObj.put("customers", cArray)

            // Transactions
            val tArray = JSONArray()
            for (t in transactions) {
                val obj = JSONObject()
                obj.put("id", t.id)
                obj.put("khataId", t.khataId)
                obj.put("customerId", t.customerId)
                obj.put("type", t.type)
                obj.put("amount", t.amount)
                obj.put("previousBalance", t.previousBalance)
                obj.put("newBalance", t.newBalance)
                if (t.quantity != null && t.quantity.isFinite()) obj.put("quantity", t.quantity)
                if (t.unitPrice != null) obj.put("unitPrice", t.unitPrice)
                if (t.discount != null) obj.put("discount", t.discount)
                obj.put("note", t.note)
                obj.put("category", t.category)
                obj.put("attachmentUri", t.attachmentUri ?: "")
                obj.put("date", t.date)
                obj.put("isDeleted", t.isDeleted)
                obj.put("createdAt", t.createdAt)
                obj.put("updatedAt", t.updatedAt)
                tArray.put(obj)
            }
            payloadObj.put("transactions", tArray)

            // Reminders
            val rArray = JSONArray()
            for (r in reminders) {
                val obj = JSONObject()
                obj.put("id", r.id)
                obj.put("khataId", r.khataId)
                obj.put("customerId", r.customerId)
                obj.put("dateTime", r.dateTime)
                obj.put("note", r.note)
                obj.put("completed", r.completed)
                obj.put("createdAt", r.createdAt)
                rArray.put(obj)
            }
            payloadObj.put("reminders", rArray)

            val checksum = computePayloadChecksum(kArray, cArray, tArray, rArray)

            val rootJson = JSONObject()
            rootJson.put("version", 2)
            rootJson.put("app", EXPECTED_APP_ID)
            rootJson.put("timestamp", System.currentTimeMillis())
            rootJson.put("checksum", checksum)
            rootJson.put("khatas", kArray)
            rootJson.put("customers", cArray)
            rootJson.put("transactions", tArray)
            rootJson.put("reminders", rArray)

            // Save atomically (temp file -> rename) to Public Documents/TallyKhata directory
            val backupDir = getPublicBackupDirectory(context)
            val timeStampStr = tlTimestampFormat.get()!!.format(Date())
            val fileName = "${FILE_PREFIX}${timeStampStr}${FILE_EXTENSION}"
            val file = File(backupDir, fileName)
            val tempFile = File(backupDir, ".${fileName}.tmp")

            if (!SecurityUtils.isFileInsideDirectory(file, backupDir)) {
                return@withContext null
            }

            try {
                FileOutputStream(tempFile).use { fos ->
                    // Compact JSON avoids 2x whitespace overhead for faster I/O and smaller backups
                    fos.write(rootJson.toString().toByteArray(Charsets.UTF_8))
                    fos.flush()
                }

                if (!tempFile.renameTo(file)) {
                    tempFile.copyTo(file, overwrite = true)
                    tempFile.delete()
                }
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                throw e
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf("application/json")
            ) { _, _ -> }

            val sizeBytes = file.length()
            val insertedId = repository.recordBackup(
                fileName = fileName,
                filePath = file.absolutePath,
                sizeBytes = sizeBytes,
                cCount = customers.size,
                tCount = transactions.size,
                kCount = khatas.size
            )

            BackupEntity(
                id = insertedId,
                fileName = fileName,
                filePath = file.absolutePath,
                sizeBytes = sizeBytes,
                customerCount = customers.size,
                transactionCount = transactions.size,
                khataCount = khatas.size
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteBackupFile(context: Context, file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isAllowedBackupFile(context, file)) {
                return@withContext false
            }
            if (file.exists()) {
                file.delete()
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun inspectBackupFile(context: Context, file: File): BackupPreviewInfo? = withContext(Dispatchers.IO) {
        try {
            if (!isAllowedBackupFile(context, file)) return@withContext null
            val root = readAndValidateBackupJson(file) ?: return@withContext null

            val timestamp = root.optLong("timestamp", file.lastModified())
            val dateStr = tlDisplayDateFormat.get()!!.format(Date(timestamp))
            val kCount = root.optJSONArray("khatas")?.length() ?: 0
            val cCount = root.optJSONArray("customers")?.length() ?: 0
            val tCount = root.optJSONArray("transactions")?.length() ?: 0

            BackupPreviewInfo(
                file = file,
                fileName = file.name,
                dateString = dateStr,
                khataCount = kCount,
                customerCount = cCount,
                transactionCount = tCount,
                sizeBytes = file.length(),
                timestampMs = timestamp
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun parseBackupFile(context: Context, file: File): BackupPayload? = withContext(Dispatchers.IO) {
        try {
            if (!isAllowedBackupFile(context, file)) return@withContext null
            val root = readAndValidateBackupJson(file) ?: return@withContext null

            val kArray = root.optJSONArray("khatas") ?: JSONArray()
            val cArray = root.optJSONArray("customers") ?: JSONArray()
            val tArray = root.optJSONArray("transactions") ?: JSONArray()
            val rArray = root.optJSONArray("reminders") ?: JSONArray()

            if (kArray.length() > MAX_RECORD_COUNT ||
                cArray.length() > MAX_RECORD_COUNT ||
                tArray.length() > MAX_RECORD_COUNT ||
                rArray.length() > MAX_RECORD_COUNT
            ) {
                return@withContext null
            }

            val khatas = ArrayList<KhataEntity>(kArray.length())
            for (i in 0 until kArray.length()) {
                val o = kArray.getJSONObject(i)
                khatas.add(
                    KhataEntity(
                        id = o.optLong("id"),
                        name = SecurityUtils.sanitizeTextInput(o.optString("name", "খাতা"), 120).ifEmpty { "খাতা" },
                        description = SecurityUtils.sanitizeTextInput(o.optString("description", ""), 300),
                        businessName = SecurityUtils.sanitizeTextInput(o.optString("businessName", ""), 120),
                        isDefault = o.optBoolean("isDefault", false),
                        isDeleted = o.optBoolean("isDeleted", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val customers = ArrayList<CustomerEntity>(cArray.length())
            for (i in 0 until cArray.length()) {
                val o = cArray.getJSONObject(i)
                customers.add(
                    CustomerEntity(
                        id = o.optLong("id"),
                        khataId = o.optLong("khataId", 1L),
                        name = SecurityUtils.sanitizeTextInput(o.optString("name", "কাস্টমার"), 120).ifEmpty { "কাস্টমার" },
                        phone = SecurityUtils.sanitizeTextInput(o.optString("phone", ""), 30),
                        address = SecurityUtils.sanitizeTextInput(o.optString("address", ""), 250),
                        businessName = SecurityUtils.sanitizeTextInput(o.optString("businessName", ""), 120),
                        notes = SecurityUtils.sanitizeTextInput(o.optString("notes", ""), 500),
                        photoUri = sanitizeStoredUri(context, o.optString("photoUri", "")),
                        currentBalance = o.optLong("currentBalance", 0L),
                        totalCredit = o.optLong("totalCredit", 0L).coerceAtLeast(0L),
                        totalPayment = o.optLong("totalPayment", 0L).coerceAtLeast(0L),
                        totalTransactions = o.optInt("totalTransactions", 0).coerceAtLeast(0),
                        lastTransactionDate = if (o.optLong("lastTransactionDate") == 0L) null else o.optLong("lastTransactionDate"),
                        isDeleted = o.optBoolean("isDeleted", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val transactions = ArrayList<TransactionEntity>(tArray.length())
            for (i in 0 until tArray.length()) {
                val o = tArray.getJSONObject(i)
                val rawType = o.optString("type", TransactionType.CREDIT.name)
                val validType = if (rawType == TransactionType.PAYMENT.name) {
                    TransactionType.PAYMENT.name
                } else {
                    TransactionType.CREDIT.name
                }
                val parsedQty = if (o.has("quantity") && !o.isNull("quantity")) {
                    o.optDouble("quantity", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
                } else null
                val parsedUnitPrice = if (o.has("unitPrice") && !o.isNull("unitPrice")) {
                    o.optLong("unitPrice", -1L).takeIf { it >= 0L }
                } else null
                val parsedDiscount = if (o.has("discount") && !o.isNull("discount")) {
                    o.optLong("discount", -1L).takeIf { it >= 0L }
                } else null
                transactions.add(
                    TransactionEntity(
                        id = o.optLong("id"),
                        khataId = o.optLong("khataId", 1L),
                        customerId = o.optLong("customerId"),
                        type = validType,
                        amount = o.optLong("amount", 0L).coerceAtLeast(0L),
                        previousBalance = o.optLong("previousBalance", 0L),
                        newBalance = o.optLong("newBalance", 0L),
                        quantity = parsedQty,
                        unitPrice = parsedUnitPrice,
                        discount = parsedDiscount,
                        note = SecurityUtils.sanitizeTextInput(o.optString("note", ""), 500),
                        category = SecurityUtils.sanitizeTextInput(o.optString("category", ""), 80),
                        attachmentUri = sanitizeStoredUri(context, o.optString("attachmentUri", "")),
                        date = o.optLong("date", System.currentTimeMillis()),
                        isDeleted = o.optBoolean("isDeleted", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val reminders = ArrayList<ReminderEntity>(rArray.length())
            for (i in 0 until rArray.length()) {
                val o = rArray.getJSONObject(i)
                reminders.add(
                    ReminderEntity(
                        id = o.optLong("id"),
                        khataId = o.optLong("khataId", 1L),
                        customerId = o.optLong("customerId"),
                        dateTime = o.optLong("dateTime"),
                        note = SecurityUtils.sanitizeTextInput(o.optString("note", ""), 300),
                        completed = o.optBoolean("completed", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            BackupPayload(khatas, customers, transactions, reminders)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun restoreFromFile(
        context: Context,
        file: File,
        repository: TallyRepository,
        merge: Boolean
    ): BackupPayload? = withContext(Dispatchers.IO) {
        val payload = parseBackupFile(context, file) ?: return@withContext null
        repository.restoreData(payload.khatas, payload.customers, payload.transactions, payload.reminders, merge)
        payload
    }

    private fun readAndValidateBackupJson(file: File): JSONObject? {
        if (!file.exists() || !file.isFile) return null
        val size = file.length()
        if (size <= 0L || size > MAX_BACKUP_FILE_BYTES) return null

        val jsonStr = FileInputStream(file).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(jsonStr)

        // Verify expected app identifier
        if (root.optString("app") != EXPECTED_APP_ID) {
            return null
        }

        // Verify SHA-256 integrity checksum if present (v2+ backups); legacy v1 backups without checksum remain compatible
        val storedChecksum = root.optString("checksum", "")
        if (storedChecksum.isNotEmpty()) {
            val kArray = root.optJSONArray("khatas") ?: JSONArray()
            val cArray = root.optJSONArray("customers") ?: JSONArray()
            val tArray = root.optJSONArray("transactions") ?: JSONArray()
            val rArray = root.optJSONArray("reminders") ?: JSONArray()
            val computed = computePayloadChecksum(kArray, cArray, tArray, rArray)
            if (!SecurityUtils.constantTimeEquals(storedChecksum, computed)) {
                return null
            }
        }

        return root
    }

    private fun computePayloadChecksum(
        khatas: JSONArray,
        customers: JSONArray,
        transactions: JSONArray,
        reminders: JSONArray
    ): String {
        val canonical = StringBuilder()
            .append(khatas.toString())
            .append('|')
            .append(customers.toString())
            .append('|')
            .append(transactions.toString())
            .append('|')
            .append(reminders.toString())
            .toString()
        return SecurityUtils.sha256Hex(canonical)
    }

    suspend fun importBackupFromUri(
        context: Context,
        sourceUri: Uri,
        repository: TallyRepository
    ): BackupPreviewInfo? = withContext(Dispatchers.IO) {
        val tempCacheFile = File(context.cacheDir, "import_validate_${System.nanoTime()}.json")
        try {
            var totalBytes = 0L
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempCacheFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_BACKUP_FILE_BYTES) {
                            output.close()
                            tempCacheFile.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return@withContext null

            if (readAndValidateBackupJson(tempCacheFile) == null) {
                tempCacheFile.delete()
                return@withContext null
            }

            val backupDir = getPublicBackupDirectory(context)
            val timeStampStr = tlTimestampFormat.get()!!.format(Date())
            val destFile = File(backupDir, "${FILE_PREFIX}import_${timeStampStr}${FILE_EXTENSION}")
            if (!SecurityUtils.isFileInsideDirectory(destFile, backupDir)) {
                tempCacheFile.delete()
                return@withContext null
            }

            tempCacheFile.copyTo(destFile, overwrite = true)
            tempCacheFile.delete()

            val preview = inspectBackupFile(context, destFile)
            if (preview == null) {
                destFile.delete()
                return@withContext null
            }

            syncBackups(context, repository)
            preview
        } catch (_: Exception) {
            if (tempCacheFile.exists()) tempCacheFile.delete()
            null
        }
    }

    suspend fun shareBackupFile(
        context: Context,
        sourceFile: File,
        isBangla: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isAllowedBackupFile(context, sourceFile) || !sourceFile.exists()) {
                return@withContext false
            }
            val shareDir = File(context.cacheDir, "backups_share").apply { mkdirs() }
            val cutoff = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
            shareDir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < cutoff) f.delete()
            }
            val cachedCopy = File(shareDir, sourceFile.name)
            if (!SecurityUtils.isFileInsideDirectory(cachedCopy, shareDir)) return@withContext false
            sourceFile.copyTo(cachedCopy, overwrite = true)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cachedCopy
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    if (isBangla) "টালি খাতা প্রো ব্যাকআপ" else "Tally Khata Pro Backup"
                )
                putExtra(Intent.EXTRA_TEXT, sourceFile.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                if (isBangla) "ব্যাকআপ শেয়ার করুন" else "Share Backup"
            )
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeStoredUri(context: Context, raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.contains("..")) return null
        return when {
            trimmed.startsWith("content://") -> trimmed.take(500)
            trimmed.startsWith("file://") -> {
                try {
                    val uri = Uri.parse(trimmed)
                    val path = uri.path ?: return null
                    val target = File(path)
                    val attachmentsDir = File(context.filesDir, "attachments")
                    if (SecurityUtils.isFileInsideDirectory(target, attachmentsDir)) {
                        trimmed.take(500)
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
            else -> null
        }
    }
}

