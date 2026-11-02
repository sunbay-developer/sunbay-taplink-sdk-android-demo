package com.sunmi.tapro.taplink.demo.repository

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.sunmi.tapro.taplink.demo.model.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class TransactionTerminalPersistenceTest {
    @Test fun historyPreservesOriginalTerminalAndReadsPreMigrationOrders() {
        val mapper = jacksonObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        val original = Transaction(transactionRequestId = "REQ-A", terminalSn = "A", type = TransactionType.SALE,
            amount = BigDecimal.TEN, currency = "USD", status = TransactionStatus.PENDING, timestamp = 1L)
        val json = mapper.writeValueAsString(original)
        assertEquals("A", mapper.readValue<Transaction>(json).terminalSn)
        val legacy = mapper.readTree(json) as com.fasterxml.jackson.databind.node.ObjectNode
        legacy.remove("terminalSn")
        val restored = mapper.readValue<Transaction>(legacy.toString())
        assertNull(restored.terminalSn)
        assertEquals("REQ-A", restored.transactionRequestId)
    }
}
