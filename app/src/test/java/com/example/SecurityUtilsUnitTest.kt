package com.example

import com.example.domain.security.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SecurityUtilsUnitTest {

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
        assertTrue(SecurityUtils.isValidPin("0192"))
        assertFalse(SecurityUtils.isValidPin("12a4"))
        assertFalse(SecurityUtils.isValidPin("123"))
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
        val baseDir = java.nio.file.Files.createTempDirectory("tally_sec_test").toFile()
        try {
            val safeFile = File(baseDir, "receipt_TK-1.pdf")
            val traversalFile = File(baseDir, "../../etc/passwd")
            assertTrue(SecurityUtils.isFileInsideDirectory(safeFile, baseDir))
            assertFalse(SecurityUtils.isFileInsideDirectory(traversalFile, baseDir))
            assertEquals("receipt_TK-1", SecurityUtils.sanitizeFileNameToken("receipt/TK-1"))
            assertEquals("______etc_passwd", SecurityUtils.sanitizeFileNameToken("../../etc/passwd"))
        } finally {
            baseDir.deleteRecursively()
        }
    }

    @Test
    fun `phone uri sanitizer strips USSD and injection characters`() {
        assertEquals("+8801712-345678", SecurityUtils.sanitizePhoneForUri("+8801712-345678"))
        assertEquals("06", SecurityUtils.sanitizePhoneForUri("*#06#"))
        assertEquals("01711223344", SecurityUtils.sanitizePhoneForUri("01711223344;ext=999,*#"))
        assertEquals("+8801712", SecurityUtils.sanitizePhoneForUri("+880+1712"))
    }

    @Test
    fun `sha256 and constant-time equality detect tampering`() {
        val original = """{"khatas":[],"customers":[]}"""
        val tampered = """{"khatas":[],"customers":[{"id":1}]}"""
        val digest = SecurityUtils.sha256Hex(original)
        assertTrue(SecurityUtils.constantTimeEquals(digest, SecurityUtils.sha256Hex(original)))
        assertFalse(SecurityUtils.constantTimeEquals(digest, SecurityUtils.sha256Hex(tampered)))
    }
}
