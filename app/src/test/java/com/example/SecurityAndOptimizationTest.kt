package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.entities.CustomerEntity
import com.example.data.entities.KhataEntity
import com.example.data.preferences.PinVerificationResult
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TallyRepository
import com.example.domain.backup.LocalBackupManager
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import com.example.domain.storage.AttachmentStorageManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndOptimizationTest {

    @Test
    fun `pin hashing uses unique salts and verifies accurately`() {
        val salt1 = SecurityUtils.generateSalt()
        val salt2 = SecurityUtils.generateSalt()
        assertFalse("Salts must be unique", salt1 == salt2)

        val hash1 = SecurityUtils.hashPin("4829", salt1)
        val hash2 = SecurityUtils.hashPin("4829", salt2)
        assertFalse("Same PIN with different salts must produce different hashes", hash1 == hash2)
        assertFalse("Hash must never equal plaintext PIN", hash1 == "4829")

        assertTrue(SecurityUtils.verifyPin("4829", hash1, salt1))
        assertFalse(SecurityUtils.verifyPin("0000", hash1, salt1))
    }

    @Test
    fun `pin verification enforces lockout after 5 failed attempts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferences(context)
        prefs.setPin("2580", true)

        for (attempt in 1..4) {
            val result = prefs.verifyPin("1111")
            assertTrue("Attempt $attempt should return Invalid", result is PinVerificationResult.Invalid)
            assertEquals(5 - attempt, (result as PinVerificationResult.Invalid).remainingAttempts)
        }

        val fifthResult = prefs.verifyPin("1111")
        assertTrue("5th failed attempt must trigger lockout", fifthResult is PinVerificationResult.LockedOut)

        // Even the correct PIN must be blocked during active lockout
        val blockedCorrect = prefs.verifyPin("2580")
        assertTrue("Correct PIN must remain blocked while locked out", blockedCorrect is PinVerificationResult.LockedOut)

        // Reset PIN cleanly
        prefs.setPin("", false)
    }

    @Test
    fun `csv sanitization neutralizes formula injection and escapes quotes`() {
        assertEquals("\"'=CMD|' /C calc'!A0\"", SecurityUtils.sanitizeCsvCell("=CMD|' /C calc'!A0"))
        assertEquals("\"'+1+2\"", SecurityUtils.sanitizeCsvCell("+1+2"))
        assertEquals("\"'-2+3\"", SecurityUtils.sanitizeCsvCell("-2+3"))
        assertEquals("\"'@SUM(A1:A2)\"", SecurityUtils.sanitizeCsvCell("@SUM(A1:A2)"))
        assertEquals("\"Rahim \"\"Store\"\" Line2\"", SecurityUtils.sanitizeCsvCell("Rahim \"Store\"\nLine2"))
    }

    @Test
    fun `path confinement blocks directory traversal`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeFile = File(baseDir, "receipt_TK-1.pdf")
        val traversalFile = File(baseDir, "../../etc/passwd")

        assertTrue(SecurityUtils.isFileInsideDirectory(safeFile, baseDir))
        assertFalse(SecurityUtils.isFileInsideDirectory(traversalFile, baseDir))
        assertFalse(LocalBackupManager.isAllowedBackupFile(context, traversalFile))
    }

    @Test
    fun `phone uri sanitizer strips USSD and injection characters`() {
        assertEquals("+8801712-345678", SecurityUtils.sanitizePhoneForUri("+8801712-345678"))
        assertEquals("06", SecurityUtils.sanitizePhoneForUri("*#06#"))
        assertEquals("01711223344", SecurityUtils.sanitizePhoneForUri("01711223344;ext=999,*#"))
    }

    @Test
    fun `backup checksum rejects tampered json payload`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupDir = LocalBackupManager.getPublicBackupDirectory(context)
        val tamperedFile = File(backupDir, "tally_backup_tampered_test.json")
        try {
            tamperedFile.writeText(
                """{"version":2,"app":"TallyKhataPro","timestamp":1700000000000,"checksum":"0000000000000000","khatas":[],"customers":[],"transactions":[],"reminders":[]}"""
            )
            val parsed = LocalBackupManager.parseBackupFile(context, tamperedFile)
            assertNull("Tampered backup with mismatched checksum must be rejected", parsed)
        } finally {
            tamperedFile.delete()
        }
    }

    @Test
    fun `backup roundtrip preserves transaction quantity unitPrice and discount`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var createdFile: File? = null
        try {
            val repository = TallyRepository(db)
            val kId = db.khataDao().insertKhata(
                KhataEntity(name = "টেস্ট খাতা", businessName = "টেস্ট স্টোর", isDefault = true)
            )
            val cId = db.customerDao().insertCustomer(
                CustomerEntity(khataId = kId, name = "করিম", phone = "01811111111")
            )
            val tId = repository.addTransaction(
                khataId = kId,
                customerId = cId,
                type = TransactionType.CREDIT,
                amount = 1150L,
                quantity = 2.5,
                unitPrice = 500L,
                discount = 100L,
                note = "চাল ও ডাল"
            )

            val backupRecord = LocalBackupManager.createBackup(context, repository)
            assertNotNull("Backup creation must succeed", backupRecord)
            createdFile = File(backupRecord!!.filePath)

            val parsed = LocalBackupManager.parseBackupFile(context, createdFile)
            assertNotNull("Created backup must parse cleanly", parsed)
            val txn = parsed!!.transactions.find { it.id == tId }
            assertNotNull("Backed-up transaction must exist", txn)
            assertEquals(1150L, txn!!.amount)
            assertEquals(2.5, txn.quantity!!, 0.0001)
            assertEquals(500L, txn.unitPrice)
            assertEquals(100L, txn.discount)
        } finally {
            createdFile?.delete()
            db.close()
        }
    }

    @Test
    fun `attachment storage copies image safely with unique name and cleans up`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = File(context.cacheDir, "sample_receipt_src.jpg")
        var copiedUri: String? = null
        try {
            sourceFile.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4))
            copiedUri = AttachmentStorageManager.copyAttachmentToInternalStorage(context, Uri.fromFile(sourceFile))
            assertNotNull("Copying valid image stream must return internal URI", copiedUri)
            val resolved = AttachmentStorageManager.resolveUri(copiedUri)
            assertNotNull(resolved)
            val copiedFile = File(resolved!!.path!!)
            assertTrue("Copied receipt file must exist inside internal attachments dir", copiedFile.exists())

            AttachmentStorageManager.deleteAttachmentIfInternal(context, copiedUri)
            assertFalse("Deleted receipt file must be removed", copiedFile.exists())
        } finally {
            sourceFile.delete()
            if (copiedUri != null) {
                AttachmentStorageManager.deleteAttachmentIfInternal(context, copiedUri)
            }
        }
    }
}
