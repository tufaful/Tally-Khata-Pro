package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PinVerificationResult
import com.example.data.preferences.UserPreferences
import com.example.domain.backup.LocalBackupManager
import com.example.domain.security.SecurityUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
