package com.example.domain.parser

import com.example.data.entities.CustomerEntity
import com.example.domain.model.TransactionType
import com.example.domain.utils.BanglaUtils

data class ParsedVoiceTransaction(
    val matchedCustomer: CustomerEntity?,
    val detectedCustomerName: String,
    val type: TransactionType,
    val amount: Long,
    val rawText: String,
    val confidenceNotes: String
)

object VoiceTransactionParser {

    private val digitAmountRegex = Regex("""(?<![\d.])(\d[\d,]*)(?![\d])""")

    private val banglaWordToNumber = mapOf(
        "এক" to 1L, "দুই" to 2L, "তিন" to 3L, "চার" to 4L, "পাঁচ" to 5L,
        "ছয়" to 6L, "সাত" to 7L, "আট" to 8L, "নয়" to 9L, "দশ" to 10L,
        "এগারো" to 11L, "বারো" to 12L, "তেরো" to 13L, "চৌদ্দ" to 14L, "পনেরো" to 15L,
        "ষোলো" to 16L, "সতেরো" to 17L, "আঠারো" to 18L, "উনিশ" to 19L,
        "কুড়ি" to 20L, "বিশ" to 20L, "পঁচিশ" to 25L, "ত্রিশ" to 30L, "চল্লিশ" to 40L,
        "পঞ্চাশ" to 50L, "ষাট" to 60L, "সত্তর" to 70L, "আশি" to 80L, "নব্বই" to 90L,
        "একশত" to 100L, "একশ" to 100L, "দুশত" to 200L, "দুশ" to 200L,
        "তিনশ" to 300L, "চারশ" to 400L, "পাঁচশ" to 500L,
        "ছয়শ" to 600L, "সাতশ" to 700L, "আটশ" to 800L, "নয়শ" to 900L,
        "হাজার" to 1000L, "লাখ" to 100_000L, "লক্ষ" to 100_000L
    )

    private val paymentTokensBn = setOf("জমা", "দিলাম", "দিল", "দিলো", "দিয়েছে", "পরিশোধ", "পেলাম", "পেমেন্ট", "পাওয়া")
    private val paymentTokensEn = setOf("paid", "payment", "received", "pay", "deposit", "deposited", "settled")
    private val creditTokensBn = setOf("বাকি", "বাকিতে", "পাওনা", "ধার", "নিল", "নিলো", "নিয়েছে")
    private val creditTokensEn = setOf("credit", "due", "loan", "borrow", "borrowed")

    fun parse(
        rawInput: String,
        existingCustomers: List<CustomerEntity>,
        isBangla: Boolean = true
    ): ParsedVoiceTransaction {
        val text = rawInput.trim()
        val normalized = BanglaUtils.toEnglishDigits(text)

        // 1. Match Customer first so customer names don't confuse amount/type keywords (e.g. "দিলীপ", "রশিদ", "শফিক")
        var matchedCustomer: CustomerEntity? = null
        var detectedName = ""
        var matchedSpanText = ""

        val sortedCustomers = existingCustomers
            .filter { it.name.trim().isNotEmpty() }
            .sortedByDescending { it.name.trim().length }

        for (customer in sortedCustomers) {
            val cleanName = customer.name.trim()
            if (text.contains(cleanName, ignoreCase = true)) {
                matchedCustomer = customer
                detectedName = cleanName
                matchedSpanText = cleanName
                break
            }
        }

        // Token-based fallback name extraction if no direct substring match
        if (matchedCustomer == null && text.isNotEmpty()) {
            val rawTokens = text.split(Regex("""\s+""")).filter { it.isNotBlank() }
            val candidateToken = rawTokens.firstOrNull()
                ?.removeSuffix("কে")
                ?.removeSuffix("এর")
                ?.trim()
                .orEmpty()

            if (candidateToken.length >= 2) {
                detectedName = candidateToken
                matchedCustomer = sortedCustomers.firstOrNull {
                    it.name.equals(candidateToken, ignoreCase = true) ||
                        it.name.contains(candidateToken, ignoreCase = true)
                }
                if (matchedCustomer != null) {
                    matchedSpanText = rawTokens.firstOrNull().orEmpty()
                }
            }
            if (detectedName.isEmpty()) {
                detectedName = if (isBangla) "নতুন কাস্টমার" else "New Customer"
            }
        } else if (detectedName.isEmpty()) {
            detectedName = if (isBangla) "নতুন কাস্টমার" else "New Customer"
        }

        // Strip matched customer name before detecting amount and type to avoid false hits
        val remainder = if (matchedSpanText.isNotEmpty()) {
            text.replaceFirst(matchedSpanText, " ", ignoreCase = true)
        } else {
            text
        }
        val normalizedRemainder = BanglaUtils.toEnglishDigits(remainder)
        val remainderTokens = remainder
            .replace(Regex("""[,।!?.:;()]+"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }

        // 2. Detect Amount (prefer digits including comma-formatted like "1,500")
        var detectedAmount = 0L
        val digitMatch = digitAmountRegex.find(normalizedRemainder) ?: digitAmountRegex.find(normalized)
        if (digitMatch != null) {
            detectedAmount = digitMatch.groupValues[1].replace(",", "").toLongOrNull() ?: 0L
        } else {
            detectedAmount = parseBanglaWordAmount(remainderTokens)
        }

        // 3. Detect Transaction Type using token matching (avoids "দিল" matching "দিলীপ")
        val lowerTokens = remainderTokens.map { it.lowercase() }
        val hasPayment = lowerTokens.any { it in paymentTokensBn || it in paymentTokensEn }
        val hasCredit = lowerTokens.any { it in creditTokensBn || it in creditTokensEn }
        val detectedType = when {
            hasPayment && !hasCredit -> TransactionType.PAYMENT
            hasPayment && hasCredit -> {
                // "বাকি পরিশোধ" -> payment
                if (lowerTokens.any { it == "পরিশোধ" || it == "জমা" || it == "paid" || it == "settled" }) {
                    TransactionType.PAYMENT
                } else {
                    TransactionType.CREDIT
                }
            }
            else -> TransactionType.CREDIT
        }

        val notes = if (matchedCustomer != null) {
            if (isBangla) "কাস্টমার পাওয়া গেছে: ${matchedCustomer.name}"
            else "Customer matched: ${matchedCustomer.name}"
        } else {
            if (isBangla) "কাস্টমার মেলেনি: $detectedName"
            else "No customer matched: $detectedName"
        }

        return ParsedVoiceTransaction(
            matchedCustomer = matchedCustomer,
            detectedCustomerName = matchedCustomer?.name ?: detectedName,
            type = detectedType,
            amount = detectedAmount.coerceAtLeast(0L),
            rawText = rawInput,
            confidenceNotes = notes
        )
    }

    private fun parseBanglaWordAmount(tokens: List<String>): Long {
        var total = 0L
        var current = 0L
        var matchedAny = false

        for (token in tokens) {
            val cleaned = token.trim()
            val direct = banglaWordToNumber[cleaned]
            if (direct != null) {
                matchedAny = true
                when {
                    direct >= 100_000L -> {
                        val mult = if (current == 0L) 1L else current
                        total += mult * direct
                        current = 0L
                    }
                    direct == 1000L -> {
                        val mult = if (current == 0L) 1L else current
                        total += mult * 1000L
                        current = 0L
                    }
                    direct >= 100L -> {
                        current += direct
                    }
                    else -> {
                        current += direct
                    }
                }
            } else if (cleaned == "শত" || cleaned == "শ") {
                matchedAny = true
                val mult = if (current == 0L) 1L else current
                current = mult * 100L
            } else if (cleaned.endsWith("শ") && cleaned.length > 1) {
                val prefix = cleaned.removeSuffix("শ")
                val prefixVal = banglaWordToNumber[prefix]
                if (prefixVal != null && prefixVal in 1L..9L) {
                    matchedAny = true
                    current += prefixVal * 100L
                }
            } else if (cleaned.endsWith("শত") && cleaned.length > 2) {
                val prefix = cleaned.removeSuffix("শত")
                val prefixVal = banglaWordToNumber[prefix]
                if (prefixVal != null && prefixVal in 1L..9L) {
                    matchedAny = true
                    current += prefixVal * 100L
                }
            }
        }

        val result = total + current
        return if (matchedAny && result > 0L) result else 0L
    }
}
