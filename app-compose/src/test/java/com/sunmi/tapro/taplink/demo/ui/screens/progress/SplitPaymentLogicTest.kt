package com.sunmi.tapro.taplink.demo.ui.screens.progress

import com.sunmi.tapro.taplink.demo.model.Transaction
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.model.TransactionType
import com.sunmi.tapro.taplink.demo.model.groupTransactionsByOrder
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SplitPaymentLogicTest {

    @Test
    fun `toggleSplitMode distributes evenly and blocks exiting after a split line is paid`() {
        val draft = Transaction(
            transactionRequestId = "REQ-1",
            referenceOrderId = "ORDER-1",
            type = TransactionType.SALE,
            amount = BigDecimal("10.00"),
            totalAmount = BigDecimal("10.00"),
            currency = "USD",
            status = TransactionStatus.PENDING,
            timestamp = 1000L,
            progressStatus = "READY_TO_PAY",
        )
        val initial = TransactionProgressState(
            transactionId = draft.transactionRequestId,
            transaction = draft,
            orderTransaction = draft,
            orderTotalAmount = BigDecimal("10.00"),
            amount = BigDecimal("10.00"),
            progressStatus = "READY_TO_PAY",
        )

        val splitOn = SplitPaymentLogic.toggleSplitMode(initial)
        assertTrue(splitOn.isSplitMode)
        assertEquals(2, splitOn.splitCount)
        assertEquals(listOf("5.00", "5.00"), splitOn.splitLines.map { it.amountInput })
        assertEquals(BigDecimal("10.00"), splitOn.splitRemaining())

        val splitOff = SplitPaymentLogic.toggleSplitMode(splitOn)
        assertFalse(splitOff.isSplitMode)
        assertTrue(splitOff.splitLines.isEmpty())

        val withPaidLine = splitOn.copy(
            splitLines = listOf(
                splitOn.splitLines[0].copy(isPaid = true),
                splitOn.splitLines[1],
            )
        )
        val attemptToggleOff = SplitPaymentLogic.toggleSplitMode(withPaidLine)
        assertTrue(attemptToggleOff.isSplitMode)
        assertEquals(2, attemptToggleOff.splitLines.size)

        val oneCent = initial.copy(
            orderTotalAmount = BigDecimal("0.01"),
            amount = BigDecimal("0.01"),
        )
        val rejected = SplitPaymentLogic.toggleSplitMode(oneCent)
        assertFalse(rejected.isSplitMode)
        assertNotNull(rejected.message)
    }

    @Test
    fun `updateSplitCount places cent remainder on final unpaid line and preserves paid lines`() {
        val state = TransactionProgressState(
            orderTotalAmount = BigDecimal("10.00"),
            amount = BigDecimal("10.00"),
            progressStatus = "READY_TO_PAY",
            isSplitMode = true,
            splitCount = 2,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "5.00", isPaid = false),
                SplitLine(PaymentOption.DEBIT_SALE, "5.00", isPaid = false),
            ),
        )

        val threeWay = SplitPaymentLogic.updateSplitCount(state, 3)
        assertEquals(3, threeWay.splitCount)
        assertEquals(listOf("3.33", "3.33", "3.34"), threeWay.splitLines.map { it.amountInput })
        assertEquals(PaymentOption.DEBIT_SALE, threeWay.splitLines[1].paymentOption)

        // Cannot drop below MIN_SPLIT_COUNT (2)
        val clampedMin = SplitPaymentLogic.updateSplitCount(threeWay, 1)
        assertEquals(2, clampedMin.splitCount)
        assertEquals(listOf("5.00", "5.00"), clampedMin.splitLines.map { it.amountInput })

        // Paid line stays locked; remaining $6.67 splits evenly across 3 unpaid lines
        val onePaid = threeWay.copy(
            splitLines = listOf(
                threeWay.splitLines[0].copy(isPaid = true),
                threeWay.splitLines[1],
                threeWay.splitLines[2],
            )
        )
        val expanded = SplitPaymentLogic.updateSplitCount(onePaid, 4)
        assertEquals(4, expanded.splitCount)
        assertTrue(expanded.splitLines[0].isPaid)
        assertEquals("3.33", expanded.splitLines[0].amountInput)
        assertEquals(listOf("2.22", "2.22", "2.23"), expanded.splitLines.drop(1).map { it.amountInput })
        assertEquals(BigDecimal("6.67"), expanded.splitRemaining())

        // Cannot decrease below paidCount + 1 when lines are paid
        val twoPaid = threeWay.copy(
            splitLines = listOf(
                threeWay.splitLines[0].copy(isPaid = true),
                threeWay.splitLines[1].copy(isPaid = true),
                threeWay.splitLines[2],
            )
        )
        val clampedWithPaid = SplitPaymentLogic.updateSplitCount(twoPaid, 2)
        assertEquals(3, clampedWithPaid.splitCount)
    }

    @Test
    fun `updateSplitLineAmount auto-balances remaining unpaid lines and caps decimals`() {
        val twoLines = TransactionProgressState(
            orderTotalAmount = BigDecimal("10.00"),
            amount = BigDecimal("10.00"),
            progressStatus = "READY_TO_PAY",
            isSplitMode = true,
            splitCount = 2,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "5.00"),
                SplitLine(PaymentOption.CARD_SALE, "5.00"),
            ),
        )

        val editedTwo = SplitPaymentLogic.updateSplitLineAmount(twoLines, 0, "3.759")
        assertEquals("3.75", editedTwo.splitLines[0].amountInput)
        assertEquals("6.25", editedTwo.splitLines[1].amountInput)

        val threeLines = TransactionProgressState(
            orderTotalAmount = BigDecimal("10.00"),
            amount = BigDecimal("10.00"),
            progressStatus = "READY_TO_PAY",
            isSplitMode = true,
            splitCount = 3,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "3.33"),
                SplitLine(PaymentOption.CARD_SALE, "3.33"),
                SplitLine(PaymentOption.CARD_SALE, "3.34"),
            ),
        )
        val editedThree = SplitPaymentLogic.updateSplitLineAmount(threeLines, 0, "4.00")
        assertEquals(listOf("4.00", "3.33", "2.67"), editedThree.splitLines.map { it.amountInput })

        // When editing line 0 leaves less than existing line 1 + 0.01, rebalance lines 1 and 2
        val editedLarge = SplitPaymentLogic.updateSplitLineAmount(threeLines, 0, "8.00")
        assertEquals(listOf("8.00", "1.00", "1.00"), editedLarge.splitLines.map { it.amountInput })
    }

    @Test
    fun `validateSplitLinePayment reserves minimum for other unpaid lines and requires exact final balance`() {
        val state = TransactionProgressState(
            orderTotalAmount = BigDecimal("10.00"),
            amount = BigDecimal("10.00"),
            progressStatus = "READY_TO_PAY",
            isSplitMode = true,
            splitCount = 2,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "10.00"),
                SplitLine(PaymentOption.CARD_SALE, "0.00"),
            ),
        )
        assertTrue(SplitPaymentLogic.validateSplitLinePayment(state, 0) is SplitPaymentLogic.ValidationResult.Invalid)
        assertTrue(SplitPaymentLogic.validateSplitLinePayment(state, 1) is SplitPaymentLogic.ValidationResult.Invalid)

        val validFirst = state.copy(
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "9.99"),
                SplitLine(PaymentOption.CARD_SALE, "0.01"),
            )
        )
        val firstResult = SplitPaymentLogic.validateSplitLinePayment(validFirst, 0)
        assertEquals(SplitPaymentLogic.ValidationResult.Valid(BigDecimal("9.99")), firstResult)

        val oneLeftWrong = state.copy(
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "4.00", isPaid = true),
                SplitLine(PaymentOption.CARD_SALE, "5.99", isPaid = false),
            )
        )
        assertTrue(SplitPaymentLogic.validateSplitLinePayment(oneLeftWrong, 1) is SplitPaymentLogic.ValidationResult.Invalid)

        val oneLeftExact = oneLeftWrong.copy(
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "4.00", isPaid = true),
                SplitLine(PaymentOption.CARD_SALE, "6.00", isPaid = false),
            )
        )
        assertEquals(
            SplitPaymentLogic.ValidationResult.Valid(BigDecimal("6.00")),
            SplitPaymentLogic.validateSplitLinePayment(oneLeftExact, 1),
        )
    }

    @Test
    fun `completeActiveSplitLine preserves order total and transitions cleanly through all split lines`() {
        val orderTxn = Transaction(
            transactionRequestId = "REQ-ORDER",
            referenceOrderId = "ORDER-SPLIT",
            type = TransactionType.SALE,
            amount = BigDecimal("22.00"),
            totalAmount = BigDecimal("25.00"),
            taxAmount = BigDecimal("3.00"),
            currency = "USD",
            status = TransactionStatus.PENDING,
            timestamp = 1000L,
            progressStatus = "READY_TO_PAY",
        )
        val firstChildTxn = orderTxn.copy(
            transactionRequestId = "REQ-ORDER",
            amount = BigDecimal("10.00"),
            totalAmount = BigDecimal("10.00"),
            taxAmount = null,
            status = TransactionStatus.SUCCESS,
            progressStatus = "SUCCESS",
        )
        val payingFirst = TransactionProgressState(
            transactionId = firstChildTxn.transactionRequestId,
            transaction = firstChildTxn,
            orderTransaction = orderTxn,
            orderTotalAmount = BigDecimal("25.00"),
            amount = BigDecimal("10.00"),
            status = TransactionStatus.SUCCESS,
            progressStatus = "SUCCESS",
            isSplitMode = true,
            splitCount = 2,
            activeSplitLineIndex = 0,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "10.00"),
                SplitLine(PaymentOption.DEBIT_SALE, "15.00"),
            ),
        )
        assertEquals(BigDecimal("25.00"), payingFirst.effectiveOrderTotal())
        assertEquals(BigDecimal("25.00"), payingFirst.splitRemaining())

        val afterFirst = SplitPaymentLogic.completeActiveSplitLine(payingFirst, TransactionStatus.SUCCESS)
        assertNull(afterFirst.activeSplitLineIndex)
        assertTrue(afterFirst.isReadyForPaymentSelection())
        assertEquals(TransactionStatus.PROCESSING, afterFirst.status)
        assertEquals(BigDecimal("25.00"), afterFirst.amount)
        assertEquals(BigDecimal("10.00"), afterFirst.splitPaidAmount())
        assertEquals(BigDecimal("15.00"), afterFirst.splitRemaining())
        assertTrue(afterFirst.hasPaidSplitLine())
        assertFalse(afterFirst.allSplitLinesPaid())
        assertFalse(afterFirst.showViewDetailsButton)
        assertEquals(BigDecimal("3.00"), afterFirst.orderTransaction?.taxAmount)

        val payingSecond = afterFirst.copy(
            activeSplitLineIndex = 1,
            amount = BigDecimal("15.00"),
            status = TransactionStatus.LOCALLY_ACCEPTED,
            progressStatus = "LOCALLY_ACCEPTED",
        )
        val afterSecond = SplitPaymentLogic.completeActiveSplitLine(payingSecond, TransactionStatus.LOCALLY_ACCEPTED)
        assertTrue(afterSecond.allSplitLinesPaid())
        assertTrue(afterSecond.isReadyForPaymentSelection())
        assertTrue(afterSecond.isComplete())
        assertTrue(afterSecond.isLocallyAccepted())
        assertEquals(BigDecimal("25.00"), afterSecond.splitPaidAmount())
        assertEquals(0, BigDecimal.ZERO.compareTo(afterSecond.splitRemaining()))
        assertTrue(afterSecond.showViewDetailsButton)
    }

    @Test
    fun `returnToSplitSelectionAfterFailure restores split selection while retaining paid progress`() {
        val failedSecond = TransactionProgressState(
            orderTotalAmount = BigDecimal("20.00"),
            amount = BigDecimal("12.00"),
            status = TransactionStatus.FAILED,
            progressStatus = "FAILED",
            errorMessage = "Card declined",
            isSplitMode = true,
            activeSplitLineIndex = 1,
            isStartingPayment = true,
            splitCount = 2,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "8.00", isPaid = true),
                SplitLine(PaymentOption.CARD_SALE, "12.00", isPaid = false),
            ),
        )

        val restored = SplitPaymentLogic.returnToSplitSelectionAfterFailure(failedSecond)
        assertTrue(restored.isReadyForPaymentSelection())
        assertNull(restored.activeSplitLineIndex)
        assertFalse(restored.isStartingPayment)
        assertEquals(BigDecimal("20.00"), restored.amount)
        assertEquals(BigDecimal("8.00"), restored.splitPaidAmount())
        assertEquals(BigDecimal("12.00"), restored.splitRemaining())
        assertEquals("", restored.errorMessage)
        assertTrue(restored.splitLines[0].isPaid)
        assertFalse(restored.splitLines[1].isPaid)
    }

    @Test
    fun `isSafSelectorVisible in split mode depends strictly on unpaid split lines`() {
        val paidSaleUnpaidAuth = TransactionProgressState(
            progressStatus = "READY_TO_PAY",
            safOfflineModeEnabled = true,
            selectedPaymentOption = PaymentOption.CARD_SALE,
            isSplitMode = true,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_SALE, "5.00", isPaid = true),
                SplitLine(PaymentOption.CARD_AUTH, "5.00", isPaid = false),
            ),
        )
        assertFalse(paidSaleUnpaidAuth.isSafSelectorVisible())

        val paidAuthUnpaidSale = paidSaleUnpaidAuth.copy(
            selectedPaymentOption = PaymentOption.CARD_AUTH,
            splitLines = listOf(
                SplitLine(PaymentOption.CARD_AUTH, "5.00", isPaid = true),
                SplitLine(PaymentOption.CARD_SALE, "5.00", isPaid = false),
            ),
        )
        assertTrue(paidAuthUnpaidSale.isSafSelectorVisible())
    }

    @Test
    fun `groupTransactionsByOrder aggregates multiple settled split transactions per order`() {
        val failedAttempt = Transaction(
            transactionRequestId = "REQ-1",
            referenceOrderId = "ORDER-SPLIT",
            type = TransactionType.SALE,
            amount = BigDecimal("4.00"),
            totalAmount = BigDecimal("4.00"),
            currency = "USD",
            status = TransactionStatus.FAILED,
            timestamp = 1000L,
        )
        val split1 = Transaction(
            transactionRequestId = "REQ-2",
            referenceOrderId = "ORDER-SPLIT",
            type = TransactionType.SALE,
            amount = BigDecimal("4.00"),
            totalAmount = BigDecimal("4.00"),
            currency = "USD",
            status = TransactionStatus.SUCCESS,
            timestamp = 2000L,
        )
        val split2 = Transaction(
            transactionRequestId = "REQ-3",
            referenceOrderId = "ORDER-SPLIT",
            type = TransactionType.AUTH,
            amount = BigDecimal("6.00"),
            totalAmount = BigDecimal("6.00"),
            currency = "USD",
            status = TransactionStatus.LOCALLY_ACCEPTED,
            timestamp = 3000L,
        )
        val authOrder = Transaction(
            transactionRequestId = "REQ-AUTH",
            referenceOrderId = "ORDER-AUTH",
            type = TransactionType.AUTH,
            amount = BigDecimal("10.00"),
            totalAmount = BigDecimal("10.00"),
            currency = "USD",
            status = TransactionStatus.SUCCESS,
            timestamp = 4000L,
        )
        val postAuthOrder = Transaction(
            transactionRequestId = "REQ-POST",
            referenceOrderId = "ORDER-AUTH",
            originalTransactionRequestId = "REQ-AUTH",
            type = TransactionType.POST_AUTH,
            amount = BigDecimal("12.00"),
            totalAmount = BigDecimal("12.00"),
            currency = "USD",
            status = TransactionStatus.SUCCESS,
            timestamp = 5000L,
        )

        val groups = groupTransactionsByOrder(listOf(failedAttempt, split1, split2, authOrder, postAuthOrder))
        val splitGroup = groups.first { it.orderId == "ORDER-SPLIT" }
        assertEquals(BigDecimal("10.00"), splitGroup.totalAmount)
        assertEquals(TransactionStatus.LOCALLY_ACCEPTED, splitGroup.getOrderStatus())

        val authGroup = groups.first { it.orderId == "ORDER-AUTH" }
        assertEquals(BigDecimal("12.00"), authGroup.totalAmount)
    }
}
