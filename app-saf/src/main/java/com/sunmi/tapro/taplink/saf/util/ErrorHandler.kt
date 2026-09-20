package com.sunmi.tapro.taplink.saf.util

import com.sunmi.tapro.taplink.saf.model.Message
import com.sunmi.tapro.taplink.saf.model.MessageAction
import com.sunmi.tapro.taplink.saf.model.MessageType

/**
 * Lightweight error handler for the SAF demo.
 *
 * Self-contained copy that keeps only the classification/retry/message helpers the
 * SAF flow needs, without depending on the main demo's Constants / ErrorMessageConverter.
 */
object ErrorHandler {

    enum class ErrorCategory { CONNECTION, PAYMENT, VALIDATION, NETWORK, SDK, UNKNOWN }

    fun classifyError(code: String, message: String): ErrorCategory = when {
        code == "NETWORK_ERROR" -> ErrorCategory.NETWORK
        code.startsWith("21") || code.startsWith("22") ||
            code.startsWith("23") || code.startsWith("24") ||
            code.startsWith("25") || code.startsWith("C") -> ErrorCategory.CONNECTION
        code.startsWith("20") -> ErrorCategory.SDK
        code.startsWith("30") || code == "317" -> ErrorCategory.PAYMENT
        message.contains("network", ignoreCase = true) ||
            message.contains("timeout", ignoreCase = true) -> ErrorCategory.NETWORK
        message.contains("invalid", ignoreCase = true) ||
            message.contains("required", ignoreCase = true) -> ErrorCategory.VALIDATION
        else -> ErrorCategory.UNKNOWN
    }

    fun isRetryable(code: String, category: ErrorCategory): Boolean = when (category) {
        ErrorCategory.CONNECTION -> true
        ErrorCategory.PAYMENT -> when (code) {
            "306", "304", "308" -> true
            "309" -> false
            else -> true
        }
        ErrorCategory.NETWORK -> true
        ErrorCategory.SDK -> false
        ErrorCategory.VALIDATION -> false
        ErrorCategory.UNKNOWN -> false
    }

    fun handlePaymentError(code: String, message: String): Message = Message(
        type = MessageType.ERROR,
        title = "Error $code",
        content = message.ifBlank { "Operation failed" },
        actions = listOf(MessageAction.DISMISS)
    )

    fun handleValidationError(field: String, reason: String): Message = Message(
        type = MessageType.WARNING,
        title = "Invalid $field",
        content = reason,
        actions = listOf(MessageAction.DISMISS)
    )
}
