package com.sunmi.tapro.taplink.demo.service

import java.math.BigDecimal
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Debit surcharge removal prompt shown on the POS; amounts are in dollars for display. */
data class SurchargeRemovalInfo(
    val transactionRequestId: String,
    val referenceOrderId: String,
    val surchargeAmount: BigDecimal,
    val totalAmount: BigDecimal,
    val totalAmountWithoutSurcharge: BigDecimal,
    val timeoutSeconds: Int,
)

/** One-shot answer; a late answer (terminal answered first, or window expired) is ignored by the SDK. */
interface SurchargeRemovalDecision {
    fun accept()
    fun reject()
}

data class SurchargeRemovalPrompt(
    val info: SurchargeRemovalInfo,
    val decision: SurchargeRemovalDecision,
)

/**
 * Bridges `PaymentCallback.onSurchargeRemovalRequired` to whichever screen is showing payment progress.
 *
 * The service only claims the prompt (returns true to the SDK) when POS confirmation is enabled and a
 * screen is attached; otherwise the terminal dialog alone is used, so an unattended prompt can never
 * cancel a sale by timing out.
 */
object SurchargeRemovalPrompts {
    private val presenters = AtomicInteger(0)
    private val _prompt = MutableStateFlow<SurchargeRemovalPrompt?>(null)
    val prompt: StateFlow<SurchargeRemovalPrompt?> = _prompt.asStateFlow()

    val hasPresenter: Boolean get() = presenters.get() > 0

    fun attachPresenter() { presenters.incrementAndGet() }

    fun detachPresenter() { presenters.updateAndGet { (it - 1).coerceAtLeast(0) } }

    fun show(prompt: SurchargeRemovalPrompt) { _prompt.value = prompt }

    /** Clears the prompt of [transactionRequestId] (answered here, on the terminal, or expired). */
    fun resolve(transactionRequestId: String) {
        _prompt.update { current -> current?.takeUnless { it.info.transactionRequestId == transactionRequestId } }
    }

    fun answer(accept: Boolean) {
        val current = _prompt.value ?: return
        resolve(current.info.transactionRequestId)
        if (accept) current.decision.accept() else current.decision.reject()
    }
}
