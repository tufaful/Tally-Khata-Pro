package com.example

import android.graphics.Color
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.ReceiptData
import com.example.domain.model.ReportPdfData
import com.example.domain.model.TransactionType
import com.example.domain.pdf.AmountInWordsConverter
import com.example.domain.pdf.CustomerStatementPdfGenerator
import com.example.domain.pdf.PdfDesignSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PdfUpgradeUnitTest {

    @Test
    fun amountInWords_bangla_handlesStandardAndEdgeValues() {
        assertEquals("শূন্য টাকা মাত্র", AmountInWordsConverter.toTakaWords(0L, isBangla = true))
        assertEquals("পনেরো টাকা মাত্র", AmountInWordsConverter.toTakaWords(15L, isBangla = true))
        assertEquals("এক শত টাকা মাত্র", AmountInWordsConverter.toTakaWords(100L, isBangla = true))
        assertEquals("পাঁচ শত টাকা মাত্র", AmountInWordsConverter.toTakaWords(500L, isBangla = true))
        assertEquals("এক হাজার দুই শত পঞ্চাশ টাকা মাত্র", AmountInWordsConverter.toTakaWords(1250L, isBangla = true))
        assertEquals("এক লক্ষ পঁচিশ হাজার টাকা মাত্র", AmountInWordsConverter.toTakaWords(125_000L, isBangla = true))
        assertEquals("এক কোটি পঁচিশ লক্ষ টাকা মাত্র", AmountInWordsConverter.toTakaWords(12_500_000L, isBangla = true))
        assertEquals("মাইনাস পাঁচ শত টাকা মাত্র", AmountInWordsConverter.toTakaWords(-500L, isBangla = true))
    }

    @Test
    fun amountInWords_english_handlesStandardAndEdgeValues() {
        assertEquals("Zero Taka Only", AmountInWordsConverter.toTakaWords(0L, isBangla = false))
        assertEquals("Fifteen Taka Only", AmountInWordsConverter.toTakaWords(15L, isBangla = false))
        assertEquals("One Hundred Taka Only", AmountInWordsConverter.toTakaWords(100L, isBangla = false))
        assertEquals("Five Hundred Taka Only", AmountInWordsConverter.toTakaWords(500L, isBangla = false))
        assertEquals("One Thousand Two Hundred Fifty Taka Only", AmountInWordsConverter.toTakaWords(1250L, isBangla = false))
        assertEquals("One Lakh Taka Only", AmountInWordsConverter.toTakaWords(100_000L, isBangla = false))
        assertEquals("One Crore Twenty Five Lakh Taka Only", AmountInWordsConverter.toTakaWords(12_500_000L, isBangla = false))
        assertEquals("Minus Five Hundred Taka Only", AmountInWordsConverter.toTakaWords(-500L, isBangla = false))
        // Ensure Long.MIN_VALUE never throws or overflows.
        val minResult = AmountInWordsConverter.toTakaWords(Long.MIN_VALUE, isBangla = false)
        assertTrue(minResult.startsWith("Minus "))
        assertTrue(minResult.endsWith("Taka Only"))
    }

    @Test
    fun statementBuilder_sortsChronologicallyAndComputesRunningBalances() {
        val customer = CustomerEntity(
            id = 10L,
            khataId = 1L,
            name = "Karim",
            phone = "01700000000",
            address = "Dhaka"
        )

        // Intentionally out of order + one deleted transaction that must be excluded.
        val txns = listOf(
            TransactionEntity(id = 3L, khataId = 1L, customerId = 10L, type = "CREDIT", amount = 200L, note = "Oil", date = 3_000L),
            TransactionEntity(id = 1L, khataId = 1L, customerId = 10L, type = "CREDIT", amount = 1000L, note = "Rice", date = 1_000L),
            TransactionEntity(id = 2L, khataId = 1L, customerId = 10L, type = "PAYMENT", amount = 400L, note = "", category = "Cash", date = 2_000L),
            TransactionEntity(id = 4L, khataId = 1L, customerId = 10L, type = "CREDIT", amount = 9999L, note = "Deleted", date = 2_500L, isDeleted = true)
        )

        val statement = CustomerStatementPdfGenerator.buildStatementData(
            businessName = "Test Shop",
            ownerName = "Owner",
            businessPhone = "01800000000",
            khataName = "Main",
            customer = customer,
            transactions = txns,
            generatedAt = "26/12/2026",
            isBangla = false
        )

        assertEquals(3, statement.totalTransactions)
        assertEquals(1200L, statement.totalCredit)
        assertEquals(400L, statement.totalPayment)
        assertEquals(800L, statement.currentBalance)

        // Check chronological running balances: 1000 -> 600 -> 800
        assertEquals(1000L, statement.rows[0].runningBalance)
        assertEquals("Rice", statement.rows[0].note)

        assertEquals(600L, statement.rows[1].runningBalance)
        assertEquals("Cash", statement.rows[1].note) // fell back to category when note blank

        assertEquals(800L, statement.rows[2].runningBalance)
        assertEquals("Oil", statement.rows[2].note)
    }

    @Test
    fun statementBuilder_emptyTransactions_fallsBackToStoredCustomerSummary() {
        val customer = CustomerEntity(
            id = 11L,
            khataId = 1L,
            name = "Rahim",
            currentBalance = 350L,
            totalCredit = 500L,
            totalPayment = 150L
        )

        val statement = CustomerStatementPdfGenerator.buildStatementData(
            businessName = "Shop",
            khataName = "Main",
            customer = customer,
            transactions = emptyList(),
            generatedAt = "26/12/2026",
            isBangla = true
        )

        assertEquals(0, statement.totalTransactions)
        assertEquals(500L, statement.totalCredit)
        assertEquals(150L, statement.totalPayment)
        assertEquals(350L, statement.currentBalance)
        assertTrue(statement.rows.isEmpty())
    }

    @Test
    fun pdfPalette_distinguishesColorAndInkSaverModes() {
        val colorPalette = PdfDesignSystem.palette(inkSaver = false)
        val inkSaverPalette = PdfDesignSystem.palette(inkSaver = true)

        assertEquals(Color.parseColor("#006A60"), colorPalette.headerBg)
        assertEquals(Color.WHITE, colorPalette.headerText)
        assertEquals(false, colorPalette.inkSaver)

        assertEquals(Color.WHITE, inkSaverPalette.headerBg)
        assertEquals(Color.parseColor("#111827"), inkSaverPalette.headerText)
        assertEquals(true, inkSaverPalette.inkSaver)
    }

    @Test
    fun models_keepBackwardCompatibleDefaults() {
        val receipt = ReceiptData(
            receiptNo = "TK-1",
            businessName = "Shop",
            khataName = "Main",
            customerName = "Ali",
            customerPhone = "01711111111",
            dateString = "26/12/2026",
            timeString = "10:00",
            previousBalance = 100L,
            transactionAmount = 500L,
            transactionType = TransactionType.CREDIT,
            currentBalance = 600L,
            note = "Test"
        )
        assertEquals("", receipt.ownerName)
        assertEquals("", receipt.businessPhone)
        assertEquals(null, receipt.quantity)
        assertEquals(null, receipt.unitPrice)
        assertEquals(null, receipt.discount)

        val report = ReportPdfData(
            businessName = "Shop",
            khataName = "Main",
            periodLabel = "This Month",
            generatedAt = "26/12/2026",
            totalCredit = 500L,
            totalPayment = 200L,
            netBalance = 300L,
            totalTransactions = 2,
            rows = emptyList()
        )
        assertEquals("", report.ownerName)
        assertEquals("", report.businessPhone)
    }
}
