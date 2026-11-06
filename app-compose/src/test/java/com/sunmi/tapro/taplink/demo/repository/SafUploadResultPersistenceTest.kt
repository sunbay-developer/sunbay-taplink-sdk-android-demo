package com.sunmi.tapro.taplink.demo.repository

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import java.lang.reflect.Proxy
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafUploadResultPersistenceTest {
    @Test fun taskResultUpdatesTheOriginalWithoutASeparateFinalNotification() {
        val repository = repository()
        for (status in listOf("SUCCESS", "FAILED")) {
            val id = "original-$status"
            repository.addTransaction(Transaction(transactionRequestId = id, type = TransactionType.SALE,
                amount = BigDecimal.TEN, currency = "USD", status = TransactionStatus.LOCALLY_ACCEPTED,
                timestamp = 1L, connectionMode = ConnectionMode.LAN, terminalSn = "terminal-A",
                offlineApproved = true, safStatus = SafStatusOption.APPROVED))
            assertTrue(repository.applySafFinalResult(SafUploadSummary(id, SafStatusOption.APPROVED,
                transactionStatus = status, transactionId = "gateway-$status", baseAmount = BigDecimal("1000"),
                totalAmount = BigDecimal("1200"), tipAmount = BigDecimal("200"),
                transactionResultCode = if (status == "SUCCESS") "00" else "05")))
            val stored = repository.getTransactionByRequestId(id)!!
            assertEquals(TransactionStatus.valueOf(status), stored.status)
            assertEquals(BigDecimal("12.00"), stored.totalAmount)
            assertEquals(BigDecimal("2.00"), stored.tipAmount)
            assertEquals("terminal-A", stored.terminalSn)
            assertFalse(repository.applySafFinalResult(SafUploadSummary(id, SafStatusOption.APPROVED)))
            assertEquals(stored, repository.getTransactionByRequestId(id))
            for (staleStatus in listOf(TransactionStatus.LOCALLY_ACCEPTED, TransactionStatus.PROCESSING)) {
                repository.updateTransactionWithAmounts(id, staleStatus, safStatus = SafStatusOption.APPROVED)
                assertEquals(stored, repository.getTransactionByRequestId(id))
            }
        }
    }

    private fun repository(): TransactionRepository {
        val constructor = TransactionRepository::class.java.getDeclaredConstructor(Context::class.java)
        return constructor.apply { isAccessible = true }.newInstance(TestContext())
    }

    private class TestContext : ContextWrapper(null) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val editor = Proxy.newProxyInstance(javaClass.classLoader,
                arrayOf(SharedPreferences.Editor::class.java)) { proxy, method, _ ->
                when (method.name) { "commit" -> true; "apply" -> null; else -> proxy }
            }
            return Proxy.newProxyInstance(javaClass.classLoader,
                arrayOf(SharedPreferences::class.java)) { _, method, args ->
                when (method.name) { "edit" -> editor; "getAll" -> emptyMap<String, Any>(); else -> args?.getOrNull(1) }
            } as SharedPreferences
        }
    }
}
