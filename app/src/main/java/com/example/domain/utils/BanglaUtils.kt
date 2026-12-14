package com.example.domain.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BanglaUtils {
    // ThreadLocal instances avoid repeated pattern compilation and object allocation while maintaining thread safety
    private val dateFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    private val timeFormat = ThreadLocal.withInitial { SimpleDateFormat("hh:mm a", Locale.US) }
    private val dateTimeFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    fun toBanglaDigits(number: Long): String {
        return toBanglaDigits(number.toString())
    }

    /**
     * High-performance zero-allocation digit conversion.
     * Uses direct arithmetic ASCII/Unicode offset ('০' + (ch - '0')) instead of Map lookup and ArrayList boxing.
     */
    fun toBanglaDigits(text: String): String {
        val len = text.length
        val sb = StringBuilder(len)
        for (i in 0 until len) {
            val ch = text[i]
            if (ch in '0'..'9') {
                sb.append(('০'.code + (ch - '0')).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * High-performance zero-allocation digit conversion from Bengali to English.
     */
    fun toEnglishDigits(text: String): String {
        val len = text.length
        val sb = StringBuilder(len)
        for (i in 0 until len) {
            val ch = text[i]
            if (ch in '০'..'৯') {
                sb.append(('0'.code + (ch - '০')).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatTaka(amount: Long, isBangla: Boolean = true, showSymbol: Boolean = true): String {
        val absAmount = kotlin.math.abs(amount)
        val formatted = String.format(Locale.US, "%,d", absAmount)
        val text = if (isBangla) toBanglaDigits(formatted) else formatted
        val symbol = if (showSymbol) "৳" else ""
        return if (amount < 0) "-$symbol$text" else "$symbol$text"
    }

    fun formatDate(timestamp: Long, isBangla: Boolean = true): String {
        val dateStr = dateFormat.get()?.format(Date(timestamp)) ?: ""
        return if (isBangla) toBanglaDigits(dateStr) else dateStr
    }

    fun formatTime(timestamp: Long, isBangla: Boolean = true): String {
        val timeStr = timeFormat.get()?.format(Date(timestamp)) ?: ""
        return if (isBangla) toBanglaDigits(timeStr) else timeStr
    }

    fun formatDateTime(timestamp: Long, isBangla: Boolean = true): String {
        val dtStr = dateTimeFormat.get()?.format(Date(timestamp)) ?: ""
        return if (isBangla) toBanglaDigits(dtStr) else dtStr
    }
}

