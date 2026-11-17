package com.sunmi.tapro.taplink.demo.service

import com.sunmi.tapro.taplink.sdk.enums.SafStatus
import com.sunmi.tapro.taplink.sdk.model.common.TransactionAmount
import com.sunmi.tapro.taplink.sdk.model.response.PaymentResult
import com.sunmi.tapro.taplink.sdk.model.response.saf.SafPendingItem
import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class SafResultMapperTest {
    @Test fun localPendingSummaryPreservesNullStatusAndMinorUnits() {
        val mapped = toSafSummary(SafPendingItem("original", SafStatus.APPROVED,
            amount = TransactionAmount(transAmount = BigDecimal("1234"), orderAmount = BigDecimal("1000")),
            createTime = "2026-11-05T01:02:03Z"))
        assertNull(mapped.transactionStatus)
        assertNull(mapped.transactionId)
        assertNull(mapped.completeTime)
        assertEquals(BigDecimal("1234"), mapped.totalAmount)
        assertEquals("2026-11-05T01:02:03Z", mapped.createTime)
        assertTrue(mapped.isPending)
        assertFalse(mapped.isFinal)
    }
    @Test fun declinedFinalRetainsApprovedSafMarkerAndGatewayError() {
        val mapped = toSafSummary(PaymentResult(code = "100", transactionRequestId = "original",
            transactionStatus = "FAILED", safStatus = SafStatus.APPROVED,
            transactionResultCode = "05", transactionResultMsg = "Declined", transactionId = "gateway"))
        assertEquals(SafStatusOption.APPROVED, mapped.safStatus)
        assertEquals("FAILED", mapped.transactionStatus)
        assertEquals("05", mapped.transactionResultCode)
        assertEquals("Declined", mapped.transactionResultMsg)
        assertFalse(mapped.isPending)
        assertTrue(mapped.isFinal)
    }
    @Test fun finalWithoutSafProvenanceDoesNotInventIt() {
        val mapped = toSafSummary(PaymentResult(code = "100", transactionRequestId = "original",
            transactionStatus = "SUCCESS"))
        assertNull(mapped.safStatus)
        assertEquals("SUCCESS", mapped.transactionStatus)
    }
    @Test fun voidedLocalRecordIsNotPending() {
        assertFalse(toSafSummary(SafPendingItem("original", SafStatus.VOIDED)).isPending)
    }

    @Test fun uploadTaskKeepsDeclinesAsFinalItemsAndErrorsByOriginalId() {
        val success = PaymentResult(code = "100", transactionRequestId = "paid", transactionStatus = "SUCCESS")
        val decline = PaymentResult(code = "100", transactionRequestId = "declined", transactionStatus = "FAILED",
            safStatus = SafStatus.APPROVED, transactionResultCode = "05")
        val task = mapSafTask(com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadTaskResult(
            "task", "operation", com.sunmi.tapro.taplink.sdk.enums.SafUploadTaskStatus.COMPLETED_WITH_PENDING,
            3, 2, 1, listOf(success, decline), listOf(
                com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadError("unknown", "306", "Timed out")
            )))
        assertEquals(2, task.finalCount)
        assertEquals(listOf("SUCCESS", "FAILED"), task.items.map { it.transactionStatus })
        assertEquals("05", task.items[1].transactionResultCode)
        assertNull(task.items[0].safStatus)
        assertEquals(listOf(SafUploadError("unknown", "306", "Timed out")), task.errors)
        assertEquals("operation", task.operationId)
    }

    @Test fun uploadErrorPreservesReadableMessageAndRecoveryContext() {
        val error = mapSafError(com.sunmi.tapro.taplink.sdk.error.PaymentError(
            detail = com.sunmi.tapro.taplink.sdk.error.PaymentError(code = "306", message = "Upload timed out").detail,
            transactionRequestId = "original", terminalSn = "terminal-A",
            operationId = "operation", uploadTaskId = "task"))
        assertEquals("Upload timed out", error.message)
        assertEquals("306", error.code)
        assertEquals("original", error.transactionRequestId)
        assertEquals("terminal-A", error.terminalSn)
        assertEquals("operation", error.operationId)
        assertEquals("task", error.uploadTaskId)
    }

    @Test fun historyFilterUsesOneTransactionOutcomeAndEpochQueryTimes() {
        val builder = com.sunmi.tapro.taplink.sdk.model.request.saf.SafTransactionsQuery.builder()
            .setTerminalSn("terminal-A").setFromTime(1000L).setToTime(2000L)
        for (status in listOf(null, "SUCCESS", "FAILED", "PROCESSING")) {
            val query = builder.setTransactionStatus(status).build()
            assertEquals(status, query.transactionStatus)
            assertEquals("terminal-A", query.terminalSn)
            assertEquals(1000L, query.fromTime)
            assertEquals(2000L, query.toTime)
        }
        assertThrows(IllegalArgumentException::class.java) {
            builder.setTransactionStatus("APPROVED").build()
        }
    }

    @Test fun processingHistoryRemainsOnlineAndHasNoLocalUploadAction() {
        val mapped = toSafSummary(PaymentResult(code = "100", transactionRequestId = "original",
            transactionStatus = "PROCESSING", safStatus = SafStatus.APPROVED))
        assertEquals("PROCESSING", mapped.transactionStatus)
        assertFalse(mapped.isPending)
        assertFalse(mapped.isFinal)
    }
    @Test fun taskRetainsFinalItemAndOperationErrorWithNoLocalPending() {
        val task = mapSafTask(com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadTaskResult(
            "task", "operation", com.sunmi.tapro.taplink.sdk.enums.SafUploadTaskStatus.COMPLETED_WITH_PENDING,
            1, 1, 0, listOf(PaymentResult(code = "100", transactionRequestId = "original", transactionStatus = "SUCCESS")),
            listOf(com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadError("original", "303", "Local read failed"))))
        assertEquals(SafUploadTaskStatusOption.COMPLETED_WITH_PENDING, task.status)
        assertEquals(0, task.pendingCount)
        assertEquals("SUCCESS", task.items.single().transactionStatus)
        assertEquals(task.items.single().transactionRequestId, task.errors.single().transactionRequestId)
    }

    @Test fun uploadTaskAndErrorRecordNonBlankTaskIdsInMostRecentFirstOrder() {
        SafUploadTaskHistory.clearForTest()
        try {
            mapSafTask(com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadTaskResult(
                "task-1", "op-1", com.sunmi.tapro.taplink.sdk.enums.SafUploadTaskStatus.RUNNING,
                1, 0, 1, emptyList(), emptyList()))
            mapSafError(com.sunmi.tapro.taplink.sdk.error.PaymentError(
                detail = com.sunmi.tapro.taplink.sdk.error.PaymentError(code = "306", message = "Timeout").detail,
                uploadTaskId = "task-2"))
            mapSafTask(com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadTaskResult(
                "  ", "op-2", com.sunmi.tapro.taplink.sdk.enums.SafUploadTaskStatus.COMPLETED,
                0, 0, 0, emptyList(), emptyList()))
            mapSafTask(com.sunmi.tapro.taplink.sdk.model.response.saf.SafUploadTaskResult(
                "task-1", "op-1", com.sunmi.tapro.taplink.sdk.enums.SafUploadTaskStatus.COMPLETED,
                1, 1, 0, emptyList(), emptyList()))

            assertEquals(listOf("task-1", "task-2"), SafUploadTaskHistory.taskIds.value)
        } finally {
            SafUploadTaskHistory.clearForTest()
        }
    }
}
