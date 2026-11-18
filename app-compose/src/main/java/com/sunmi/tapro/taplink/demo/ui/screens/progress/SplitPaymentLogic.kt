package com.sunmi.tapro.taplink.demo.ui.screens.progress

import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.MessageType
import com.sunmi.tapro.taplink.demo.model.TransactionStatus
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure state-transition, distribution, and validation rules for split payments.
 *
 * Split payments can only be initiated per split line ([TransactionProgressIntent.StartSplitLinePayment]);
 * single-pay actions must never execute while [TransactionProgressState.isSplitMode] is active.
 */
object SplitPaymentLogic {
    const val MIN_SPLIT_COUNT = 2
    const val MAX_SPLIT_COUNT = 10
    val MIN_SPLIT_AMOUNT: BigDecimal = BigDecimal("0.01")
    val MIN_ORDER_TOTAL_FOR_SPLIT: BigDecimal = BigDecimal("0.02")

    sealed class ValidationResult {
        data class Valid(val amount: BigDecimal) : ValidationResult()
        data class Invalid(val title: String, val content: String) : ValidationResult()
    }

    fun minSplitCount(splitLines: List<SplitLine>): Int {
        val paidCount = splitLines.count { it.isPaid }
        val unpaidCount = splitLines.size - paidCount
        return if (splitLines.isNotEmpty() && unpaidCount == 0) {
            splitLines.size.coerceAtLeast(MIN_SPLIT_COUNT)
        } else {
            maxOf(MIN_SPLIT_COUNT, paidCount + 1).coerceAtMost(MAX_SPLIT_COUNT)
        }
    }

    fun maxSplitCount(orderTotal: BigDecimal, splitLines: List<SplitLine>): Int {
        val minCount = minSplitCount(splitLines)
        val paidLines = splitLines.filter { it.isPaid }
        val paidSum = paidLines
            .mapNotNull { it.amountInput.toBigDecimalOrNull() }
            .fold(BigDecimal.ZERO, BigDecimal::add)
        val remaining = orderTotal.subtract(paidSum).coerceAtLeast(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val maxUnpaidByCents = remaining.movePointRight(2).toInt()
        return (paidLines.size + maxUnpaidByCents).coerceIn(minCount, MAX_SPLIT_COUNT)
    }

    fun sanitizeAmountInput(input: String): String {
        val filtered = input.filterIndexed { idx, ch ->
            ch.isDigit() || (ch == '.' && input.indexOf('.') == idx)
        }
        val dotIndex = filtered.indexOf('.')
        return if (dotIndex >= 0 && filtered.length - dotIndex - 1 > 2) {
            filtered.substring(0, dotIndex + 3)
        } else {
            filtered
        }
    }

    /**
     * Distributes unpaid order balance across unpaid split lines, preserving paid lines and
     * placing any rounding remainder on the final unpaid line so line totals equal [total].
     */
    fun distributeSplitAmounts(
        total: BigDecimal,
        existingLines: List<SplitLine>,
        targetCount: Int,
        defaultOption: PaymentOption,
    ): List<SplitLine> {
        val resized = existingLines.toMutableList()
        if (resized.size < targetCount) {
            repeat(targetCount - resized.size) {
                resized.add(SplitLine(paymentOption = defaultOption))
            }
        } else if (resized.size > targetCount) {
            var idx = resized.lastIndex
            while (resized.size > targetCount && idx >= 0) {
                if (!resized[idx].isPaid) {
                    resized.removeAt(idx)
                }
                idx--
            }
        }

        val unpaidIndices = resized.indices.filter { !resized[it].isPaid }
        if (unpaidIndices.isEmpty()) return resized

        val paidSum = resized
            .filter { it.isPaid }
            .mapNotNull { it.amountInput.toBigDecimalOrNull() }
            .fold(BigDecimal.ZERO, BigDecimal::add)
        val remaining = total.subtract(paidSum).coerceAtLeast(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)

        assignAmountsAcrossIndices(resized, unpaidIndices, remaining)
        return resized
    }

    fun toggleSplitMode(state: TransactionProgressState): TransactionProgressState {
        if (!state.isReadyForPaymentSelection() || state.isStartingPayment) return state
        if (state.isSplitMode) {
            if (state.hasPaidSplitLine() || state.activeSplitLineIndex != null) {
                return state
            }
            return state.copy(
                isSplitMode = false,
                splitLines = emptyList(),
                splitCount = MIN_SPLIT_COUNT,
                activeSplitLineIndex = null,
                amount = state.effectiveOrderTotal(),
            )
        }

        val total = state.effectiveOrderTotal().setScale(2, RoundingMode.HALF_UP)
        if (total < MIN_ORDER_TOTAL_FOR_SPLIT) {
            return state.copy(
                message = Message(
                    type = MessageType.WARNING,
                    title = "Cannot Split Payment",
                    content = "Order total must be at least $0.02 to split.",
                    actions = listOf(MessageAction.DISMISS),
                )
            )
        }

        val lines = distributeSplitAmounts(
            total = total,
            existingLines = emptyList(),
            targetCount = MIN_SPLIT_COUNT,
            defaultOption = state.selectedPaymentOption,
        )
        return state.copy(
            isSplitMode = true,
            orderTotalAmount = total,
            splitCount = MIN_SPLIT_COUNT,
            splitLines = lines,
            activeSplitLineIndex = null,
        )
    }

    fun updateSplitCount(state: TransactionProgressState, requestedCount: Int): TransactionProgressState {
        if (!state.isSplitMode || !state.isReadyForPaymentSelection() || state.isStartingPayment || state.allSplitLinesPaid()) {
            return state
        }
        val total = state.effectiveOrderTotal().setScale(2, RoundingMode.HALF_UP)
        val minCount = minSplitCount(state.splitLines)
        val maxCount = maxSplitCount(total, state.splitLines)
        val newCount = requestedCount.coerceIn(minCount, maxCount)
        val newLines = distributeSplitAmounts(
            total = total,
            existingLines = state.splitLines,
            targetCount = newCount,
            defaultOption = state.selectedPaymentOption,
        )
        return state.copy(
            splitCount = newLines.size,
            splitLines = newLines,
            activeSplitLineIndex = state.activeSplitLineIndex?.takeIf { it in newLines.indices },
        )
    }

    fun updateSplitLineOption(
        state: TransactionProgressState,
        index: Int,
        option: PaymentOption,
    ): TransactionProgressState {
        if (!state.isSplitMode || state.isStartingPayment) return state
        if (index !in state.splitLines.indices || state.splitLines[index].isPaid) return state
        val updated = state.splitLines.toMutableList()
        updated[index] = updated[index].copy(paymentOption = option)
        return state.copy(splitLines = updated)
    }

    fun updateSplitLineAmount(
        state: TransactionProgressState,
        index: Int,
        input: String,
    ): TransactionProgressState {
        if (!state.isSplitMode || state.isStartingPayment) return state
        if (index !in state.splitLines.indices || state.splitLines[index].isPaid) return state

        val sanitized = sanitizeAmountInput(input)
        val updated = state.splitLines.toMutableList()
        updated[index] = updated[index].copy(amountInput = sanitized)

        val unpaidIndices = updated.indices.filter { !updated[it].isPaid }
        val otherUnpaid = unpaidIndices.filter { it != index }
        val parsed = sanitized.toBigDecimalOrNull()
        val remaining = state.splitRemaining().setScale(2, RoundingMode.HALF_UP)

        if (otherUnpaid.isNotEmpty() && parsed != null && parsed > BigDecimal.ZERO) {
            val remainingForOthers = remaining.subtract(parsed).setScale(2, RoundingMode.HALF_UP)
            val minForOthers = MIN_SPLIT_AMOUNT.multiply(BigDecimal(otherUnpaid.size))
            if (remainingForOthers >= minForOthers) {
                if (otherUnpaid.size == 1) {
                    val otherIdx = otherUnpaid.single()
                    updated[otherIdx] = updated[otherIdx].copy(amountInput = remainingForOthers.toPlainString())
                } else {
                    val lastOtherIdx = otherUnpaid.last()
                    val sumExceptLast = otherUnpaid.dropLast(1)
                        .mapNotNull { updated[it].amountInput.toBigDecimalOrNull() }
                        .fold(BigDecimal.ZERO, BigDecimal::add)
                    val candidateLast = remainingForOthers.subtract(sumExceptLast).setScale(2, RoundingMode.HALF_UP)
                    if (candidateLast >= MIN_SPLIT_AMOUNT) {
                        updated[lastOtherIdx] = updated[lastOtherIdx].copy(amountInput = candidateLast.toPlainString())
                    } else {
                        assignAmountsAcrossIndices(updated, otherUnpaid, remainingForOthers)
                    }
                }
            }
        }

        return state.copy(splitLines = updated)
    }

    fun validateSplitLinePayment(state: TransactionProgressState, index: Int): ValidationResult {
        if (!state.isSplitMode || index !in state.splitLines.indices) {
            return ValidationResult.Invalid("Split Payment Error", "Invalid split line selected.")
        }
        val line = state.splitLines[index]
        if (line.isPaid) {
            return ValidationResult.Invalid("Already Paid", "This split line has already been paid.")
        }
        val parsed = line.amountInput.toBigDecimalOrNull()
        if (parsed == null || parsed <= BigDecimal.ZERO) {
            return ValidationResult.Invalid("Invalid Split Amount", "Enter a valid amount greater than 0.")
        }
        if (parsed.stripTrailingZeros().scale() > 2) {
            return ValidationResult.Invalid("Invalid Split Amount", "Amount can have at most 2 decimal places.")
        }

        val amount = parsed.setScale(2, RoundingMode.HALF_UP)
        val remaining = state.splitRemaining().setScale(2, RoundingMode.HALF_UP)
        val unpaidCount = state.splitLines.count { !it.isPaid }

        if (unpaidCount <= 1) {
            if (amount.compareTo(remaining) != 0) {
                return ValidationResult.Invalid(
                    "Invalid Split Amount",
                    "The final split payment must equal the remaining balance ($${remaining.toPlainString()}).",
                )
            }
            return ValidationResult.Valid(amount)
        }

        val minReserve = MIN_SPLIT_AMOUNT.multiply(BigDecimal(unpaidCount - 1))
        val maxAllowed = remaining.subtract(minReserve).setScale(2, RoundingMode.HALF_UP)
        if (maxAllowed < MIN_SPLIT_AMOUNT || amount > maxAllowed) {
            return ValidationResult.Invalid(
                "Invalid Split Amount",
                "Enter a valid amount between 0.01 and ${maxAllowed.coerceAtLeast(MIN_SPLIT_AMOUNT).toPlainString()}.",
            )
        }
        return ValidationResult.Valid(amount)
    }

    fun completeActiveSplitLine(
        state: TransactionProgressState,
        presentationStatus: TransactionStatus,
    ): TransactionProgressState {
        val activeIndex = state.activeSplitLineIndex ?: return state
        if (activeIndex !in state.splitLines.indices) return state

        val updatedLines = state.splitLines.toMutableList()
        val paidAmountNormalized = updatedLines[activeIndex].amountInput.toBigDecimalOrNull()
            ?.setScale(2, RoundingMode.HALF_UP)
            ?.toPlainString()
            ?: updatedLines[activeIndex].amountInput
        updatedLines[activeIndex] = updatedLines[activeIndex].copy(
            amountInput = paidAmountNormalized,
            isPaid = true,
        )

        val orderTotal = state.effectiveOrderTotal().setScale(2, RoundingMode.HALF_UP)
        val paidSum = updatedLines
            .filter { it.isPaid }
            .mapNotNull { it.amountInput.toBigDecimalOrNull() }
            .fold(BigDecimal.ZERO, BigDecimal::add)
        val remaining = orderTotal.subtract(paidSum).coerceAtLeast(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val unpaidIndices = updatedLines.indices.filter { !updatedLines[it].isPaid }

        if (remaining <= BigDecimal.ZERO || unpaidIndices.isEmpty()) {
            return state.copy(
                splitLines = updatedLines,
                amount = orderTotal,
                status = presentationStatus,
                progressStatus = "READY_TO_PAY",
                progressMessage = "All split orders have been paid",
                activeSplitLineIndex = null,
                isLoading = false,
                isStartingPayment = false,
                canNavigateBack = true,
                canRetry = false,
                showViewDetailsButton = true,
                errorMessage = "",
                message = null,
            )
        }

        val currentUnpaidSum = unpaidIndices
            .mapNotNull { updatedLines[it].amountInput.toBigDecimalOrNull() }
            .fold(BigDecimal.ZERO, BigDecimal::add)
        if (currentUnpaidSum.compareTo(remaining) != 0) {
            assignAmountsAcrossIndices(updatedLines, unpaidIndices, remaining)
        }

        return state.copy(
            splitLines = updatedLines,
            amount = orderTotal,
            status = TransactionStatus.PROCESSING,
            progressStatus = "READY_TO_PAY",
            progressMessage = "Ready for next split payment",
            activeSplitLineIndex = null,
            isLoading = false,
            isStartingPayment = false,
            canNavigateBack = true,
            canRetry = false,
            showViewDetailsButton = false,
            errorMessage = "",
            message = null,
        )
    }

    fun returnToSplitSelectionAfterFailure(state: TransactionProgressState): TransactionProgressState {
        if (!state.isSplitMode) return state
        val orderTotal = state.effectiveOrderTotal().setScale(2, RoundingMode.HALF_UP)
        val hasPaid = state.hasPaidSplitLine()
        return state.copy(
            amount = orderTotal,
            status = if (hasPaid) TransactionStatus.PROCESSING else TransactionStatus.PENDING,
            progressStatus = "READY_TO_PAY",
            progressMessage = if (hasPaid) "Ready to continue split payment" else "Select payment method to continue",
            activeSplitLineIndex = null,
            isLoading = false,
            isStartingPayment = false,
            canNavigateBack = true,
            canRetry = false,
            showViewDetailsButton = false,
            errorMessage = "",
            message = null,
        )
    }

    private fun assignAmountsAcrossIndices(
        lines: MutableList<SplitLine>,
        targetIndices: List<Int>,
        totalToAssign: BigDecimal,
    ) {
        if (targetIndices.isEmpty()) return
        val count = targetIndices.size
        val perLine = totalToAssign.divide(BigDecimal(count), 2, RoundingMode.DOWN)
        val lastLine = totalToAssign.subtract(perLine.multiply(BigDecimal(count - 1)))
            .setScale(2, RoundingMode.HALF_UP)

        for (pos in targetIndices.indices) {
            val lineIndex = targetIndices[pos]
            val lineAmount = if (pos == targetIndices.lastIndex) lastLine else perLine
            lines[lineIndex] = lines[lineIndex].copy(amountInput = lineAmount.toPlainString())
        }
    }
}
