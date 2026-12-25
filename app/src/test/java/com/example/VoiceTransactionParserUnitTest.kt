package com.example

import com.example.data.entities.CustomerEntity
import com.example.domain.model.TransactionType
import com.example.domain.parser.VoiceTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class VoiceTransactionParserUnitTest {

    @Test
    fun `voice parser correctly matches specific customer even among multiple customers`() {
        val testCustomers = listOf(
            CustomerEntity(id = 1L, khataId = 1L, name = "Ambia", phone = "", address = "", businessName = "", notes = "", currentBalance = 0L, totalCredit = 0L, totalPayment = 0L),
            CustomerEntity(id = 2L, khataId = 1L, name = "সেলিম", phone = "", address = "", businessName = "", notes = "", currentBalance = 0L, totalCredit = 0L, totalPayment = 0L)
        )

        val spokenText = "সেলিম আমার কাছ থেকে ২০০০ টাকা নিল"
        val parsed = VoiceTransactionParser.parse(spokenText, testCustomers)

        assertNotNull("Matched customer must not be null", parsed.matchedCustomer)
        assertEquals("Should match Selim's ID", 2L, parsed.matchedCustomer?.id)
        assertEquals("Should match Selim's name", "সেলিম", parsed.detectedCustomerName)
        assertEquals(TransactionType.CREDIT, parsed.type)
        assertEquals(2000L, parsed.amount)
    }

    @Test
    fun `voice parser does not misread sha character inside words as 100`() {
        val customers = listOf(
            CustomerEntity(id = 1L, khataId = 1L, name = "রশিদ", phone = "", address = "", businessName = "", notes = "", currentBalance = 0L, totalCredit = 0L, totalPayment = 0L)
        )
        val parsed = VoiceTransactionParser.parse("রশিদ কে পরিশোধ", customers)
        assertEquals(1L, parsed.matchedCustomer?.id)
        assertEquals(TransactionType.PAYMENT, parsed.type)
        assertEquals(0L, parsed.amount)
    }

    @Test
    fun `voice parser handles lakh and comma numbers without name collision`() {
        val customers = listOf(
            CustomerEntity(id = 3L, khataId = 1L, name = "দিলীপ", phone = "", address = "", businessName = "", notes = "", currentBalance = 0L, totalCredit = 0L, totalPayment = 0L)
        )
        val creditEntry = VoiceTransactionParser.parse("দিলীপ বাকি 1,500", customers)
        assertEquals(3L, creditEntry.matchedCustomer?.id)
        assertEquals(TransactionType.CREDIT, creditEntry.type)
        assertEquals(1500L, creditEntry.amount)

        val lakhEntry = VoiceTransactionParser.parse("দিলীপকে দুই লাখ টাকা জমা", customers)
        assertEquals(3L, lakhEntry.matchedCustomer?.id)
        assertEquals(TransactionType.PAYMENT, lakhEntry.type)
        assertEquals(200_000L, lakhEntry.amount)
    }

    @Test
    fun `voice parser does not match first customer on blank input`() {
        val customers = listOf(
            CustomerEntity(id = 1L, khataId = 1L, name = "করিম", phone = "", address = "", businessName = "", notes = "", currentBalance = 0L, totalCredit = 0L, totalPayment = 0L)
        )
        val parsed = VoiceTransactionParser.parse("   ", customers, isBangla = false)
        assertEquals(null, parsed.matchedCustomer)
        assertEquals(0L, parsed.amount)
        assertEquals("New Customer", parsed.detectedCustomerName)
    }
}
