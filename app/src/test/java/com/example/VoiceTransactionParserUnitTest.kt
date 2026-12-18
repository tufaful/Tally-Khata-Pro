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
}
