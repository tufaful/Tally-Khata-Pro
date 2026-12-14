package com.example.domain.security

import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic and input-sanitization utilities for Tally Khata Pro.
 */
object SecurityUtils {
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private val secureRandom = SecureRandom()
    private val unsafeFilenameRegex = Regex("[^A-Za-z0-9_-]")
    private val allowedPhoneChars = Regex("[^0-9+\\-]")

    /**
     * Generates a cryptographically strong random salt encoded as lowercase hex.
     */
    fun generateSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return bytesToHex(salt)
    }

    /**
     * Derives a salted PBKDF2-HMAC-SHA256 hash for the given PIN, encoded as lowercase hex.
     */
    fun hashPin(pin: String, saltHex: String): String {
        val salt = hexToBytes(saltHex)
        val chars = pin.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            try {
                val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
                val derived = factory.generateSecret(spec).encoded
                bytesToHex(derived)
            } finally {
                spec.clearPassword()
            }
        } finally {
            chars.fill('\u0000')
        }
    }

    /**
     * Verifies a candidate PIN against a stored hex hash and salt using
     * constant-time comparison to prevent timing side-channels.
     */
    fun verifyPin(candidatePin: String, storedHashHex: String, saltHex: String): Boolean {
        if (candidatePin.isEmpty() || storedHashHex.isEmpty() || saltHex.isEmpty()) {
            return false
        }
        return try {
            val candidateHash = hexToBytes(hashPin(candidatePin, saltHex))
            val expectedHash = hexToBytes(storedHashHex)
            MessageDigest.isEqual(candidateHash, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Validates that a PIN consists strictly of 4 ASCII digits.
     */
    fun isValidPin(pin: String): Boolean {
        return pin.length == 4 && pin.all { it in '0'..'9' }
    }

    /**
     * Computes a lowercase SHA-256 hex digest of UTF-8 text (used for backup integrity checks).
     */
    fun sha256Hex(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(content.toByteArray(Charsets.UTF_8))
        return bytesToHex(digest)
    }

    /**
     * Constant-time equality check for hex checksums or tokens.
     */
    fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }

    /**
     * Verifies that [targetFile] resolves strictly inside [baseDir] after canonicalization,
     * blocking path traversal (e.g. "../") and symlink escapes.
     */
    fun isFileInsideDirectory(targetFile: File, baseDir: File): Boolean {
        return try {
            val canonicalBase = baseDir.canonicalFile.path
            val canonicalTarget = targetFile.canonicalFile.path
            val prefix = if (canonicalBase.endsWith(File.separator)) {
                canonicalBase
            } else {
                canonicalBase + File.separator
            }
            canonicalTarget.startsWith(prefix)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Sanitizes a dynamic token used inside a filename to prevent directory traversal or illegal chars.
     */
    fun sanitizeFileNameToken(raw: String, maxLen: Int = 32): String {
        val cleaned = unsafeFilenameRegex.replace(raw, "_").take(maxLen)
        return cleaned.ifEmpty { "item" }
    }

    /**
     * Sanitizes a phone number before embedding in a `tel:` or `smsto:` URI.
     * Strips USSD/MMI characters (*, #, ;, ,) and control characters.
     */
    fun sanitizePhoneForUri(rawPhone: String): String {
        val withoutParams = rawPhone.trim().substringBefore(';').substringBefore(',')
        val cleaned = allowedPhoneChars.replace(withoutParams, "")
        val normalized = if (cleaned.startsWith("+")) {
            "+" + cleaned.drop(1).replace("+", "")
        } else {
            cleaned.replace("+", "")
        }
        return normalized.take(20)
    }

    /**
     * Sanitizes and RFC-4180 quotes a CSV cell value while neutralizing spreadsheet
     * formula injection triggers (=, +, -, @, tab, carriage return).
     */
    fun sanitizeCsvCell(raw: String): String {
        val singleLine = raw
            .replace("\r\n", " ")
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace('\u0000', ' ')
        val trimmedLeading = singleLine.trimStart()
        val safeValue = if (trimmedLeading.isNotEmpty() && trimmedLeading[0] in FORMULA_PREFIXES) {
            "'$singleLine"
        } else {
            singleLine
        }
        val escapedQuotes = safeValue.replace("\"", "\"\"")
        return "\"$escapedQuotes\""
    }

    /**
     * Sanitizes free-form text fields (names, notes, addresses) by removing NUL bytes and
     * capping length to protect database and export rendering.
     */
    fun sanitizeTextInput(raw: String, maxLength: Int = 500): String {
        return raw.replace("\u0000", "").trim().take(maxLength)
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val v = byte.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        val result = ByteArray(hex.length / 2)
        var i = 0
        while (i < hex.length) {
            val hi = Character.digit(hex[i], 16)
            val lo = Character.digit(hex[i + 1], 16)
            require(hi >= 0 && lo >= 0) { "Invalid hex character" }
            result[i / 2] = ((hi shl 4) or lo).toByte()
            i += 2
        }
        return result
    }

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )

    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t')
}
