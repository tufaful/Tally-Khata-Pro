package com.example.domain.pdf

import kotlin.math.abs

/**
 * Converts integer Taka amounts into South Asian words (Crore / Lakh / Thousand / Hundred)
 * in both Bangla and English for digital receipts and customer ledger statements.
 */
object AmountInWordsConverter {

    private val banglaUnderHundred = arrayOf(
        "", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়",
        "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ",
        "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "উনত্রিশ",
        "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "উনচল্লিশ",
        "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "উনপঞ্চাশ",
        "পঞ্চাশ", "একান্ন", "বাহান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "উনষাট",
        "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "উনসত্তর",
        "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "উনআশি",
        "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "উননব্বই",
        "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
    )

    private val englishOnes = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
    )

    private val englishTens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    fun toTakaWords(amount: Long, isBangla: Boolean): String {
        if (amount == 0L) {
            return if (isBangla) "শূন্য টাকা মাত্র" else "Zero Taka Only"
        }
        val isNegative = amount < 0L
        // Avoid Long.MIN_VALUE negation overflow by clamping safely.
        val absAmount = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else abs(amount)
        val core = if (isBangla) convertBangla(absAmount) else convertEnglish(absAmount)
        return if (isBangla) {
            val prefix = if (isNegative) "মাইনাস " else ""
            "$prefix$core টাকা মাত্র"
        } else {
            val prefix = if (isNegative) "Minus " else ""
            "$prefix$core Taka Only"
        }
    }

    private fun convertBangla(value: Long): String {
        if (value == 0L) return "শূন্য"
        val parts = mutableListOf<String>()
        var remaining = value

        val crore = remaining / 10_000_000L
        if (crore > 0L) {
            parts.add("${convertBangla(crore)} কোটি")
            remaining %= 10_000_000L
        }

        val lakh = remaining / 100_000L
        if (lakh > 0L) {
            parts.add("${banglaUnderHundred[lakh.toInt()]} লক্ষ")
            remaining %= 100_000L
        }

        val thousand = remaining / 1_000L
        if (thousand > 0L) {
            parts.add("${banglaUnderHundred[thousand.toInt()]} হাজার")
            remaining %= 1_000L
        }

        val hundred = remaining / 100L
        if (hundred > 0L) {
            parts.add("${banglaUnderHundred[hundred.toInt()]} শত")
            remaining %= 100L
        }

        if (remaining > 0L) {
            parts.add(banglaUnderHundred[remaining.toInt()])
        }

        return parts.joinToString(" ")
    }

    private fun convertEnglish(value: Long): String {
        if (value == 0L) return "Zero"
        val parts = mutableListOf<String>()
        var remaining = value

        val crore = remaining / 10_000_000L
        if (crore > 0L) {
            parts.add("${convertEnglish(crore)} Crore")
            remaining %= 10_000_000L
        }

        val lakh = remaining / 100_000L
        if (lakh > 0L) {
            parts.add("${englishBelowHundred(lakh.toInt())} Lakh")
            remaining %= 100_000L
        }

        val thousand = remaining / 1_000L
        if (thousand > 0L) {
            parts.add("${englishBelowHundred(thousand.toInt())} Thousand")
            remaining %= 1_000L
        }

        val hundred = remaining / 100L
        if (hundred > 0L) {
            parts.add("${englishOnes[hundred.toInt()]} Hundred")
            remaining %= 100L
        }

        if (remaining > 0L) {
            parts.add(englishBelowHundred(remaining.toInt()))
        }

        return parts.joinToString(" ")
    }

    private fun englishBelowHundred(value: Int): String {
        return when {
            value < 20 -> englishOnes[value]
            value % 10 == 0 -> englishTens[value / 10]
            else -> "${englishTens[value / 10]} ${englishOnes[value % 10]}"
        }
    }
}
