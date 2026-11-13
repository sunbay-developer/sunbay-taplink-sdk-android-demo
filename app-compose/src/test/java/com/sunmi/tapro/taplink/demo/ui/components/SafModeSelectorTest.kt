package com.sunmi.tapro.taplink.demo.ui.components

import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.ui.screens.main.MainState
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import com.sunmi.tapro.taplink.demo.ui.screens.progress.SplitLine
import com.sunmi.tapro.taplink.demo.ui.screens.progress.TransactionProgressState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafModeSelectorTest {

    @Test
    fun `MainState shows SAF selector only when SAF is enabled and SALE or landscape checkout is active`() {
        val disabledState = MainState(
            safOfflineModeEnabled = false,
            selectedPaymentOption = PaymentOption.CARD_SALE,
            selectedSafMode = SafModeOption.OFFLINE_ONLY,
        )
        assertFalse(disabledState.isSafSelectorVisible(landscapeCheckout = false))
        assertFalse(disabledState.isSafSelectorVisible(landscapeCheckout = true))
        assertEquals(SafModeOption.DEFAULT, disabledState.effectiveSafMode())

        val enabledSaleState = MainState(
            safOfflineModeEnabled = true,
            selectedPaymentOption = PaymentOption.CARD_SALE,
            selectedSafMode = SafModeOption.OFFLINE_ONLY,
        )
        assertTrue(enabledSaleState.isSafSelectorVisible(landscapeCheckout = false))
        assertTrue(enabledSaleState.isSafSelectorVisible(landscapeCheckout = true))
        assertEquals(SafModeOption.OFFLINE_ONLY, enabledSaleState.effectiveSafMode())

        val enabledAuthState = MainState(
            safOfflineModeEnabled = true,
            selectedPaymentOption = PaymentOption.CARD_AUTH,
            selectedSafMode = SafModeOption.ONLINE_ONLY,
        )
        assertFalse(enabledAuthState.isSafSelectorVisible(landscapeCheckout = false))
        assertTrue(enabledAuthState.isSafSelectorVisible(landscapeCheckout = true))
    }

    @Test
    fun `TransactionProgressState shows SAF selector on READY_TO_PAY when SAF is enabled and SALE is selected`() {
        val readySaleSafEnabled = TransactionProgressState(
            progressStatus = "READY_TO_PAY",
            safOfflineModeEnabled = true,
            selectedPaymentOption = PaymentOption.CARD_SALE,
            selectedSafMode = SafModeOption.ONLINE_ONLY,
        )
        assertTrue(readySaleSafEnabled.isSafSelectorVisible())
        assertEquals(SafModeOption.ONLINE_ONLY, readySaleSafEnabled.effectiveSafMode())

        val readySaleSafDisabled = readySaleSafEnabled.copy(safOfflineModeEnabled = false)
        assertFalse(readySaleSafDisabled.isSafSelectorVisible())
        assertEquals(SafModeOption.DEFAULT, readySaleSafDisabled.effectiveSafMode())

        val inProgressSafEnabled = readySaleSafEnabled.copy(progressStatus = "WAITING_CARD")
        assertFalse(inProgressSafEnabled.isSafSelectorVisible())

        val splitWithSaleLine = TransactionProgressState(
            progressStatus = "READY_TO_PAY",
            safOfflineModeEnabled = true,
            selectedPaymentOption = PaymentOption.CARD_AUTH,
            isSplitMode = true,
            splitLines = listOf(
                SplitLine(paymentOption = PaymentOption.CARD_AUTH, amountInput = "5.00"),
                SplitLine(paymentOption = PaymentOption.CARD_SALE, amountInput = "5.00"),
            ),
        )
        assertTrue(splitWithSaleLine.isSafSelectorVisible())
    }

    @Test
    fun `SafModeOption exposes all three configurations with distinct labels`() {
        assertEquals(
            listOf(SafModeOption.DEFAULT, SafModeOption.ONLINE_ONLY, SafModeOption.OFFLINE_ONLY),
            SafModeOption.entries,
        )
        assertEquals("DEFAULT", SafModeOption.DEFAULT.shortLabel())
        assertEquals("ONLINE ONLY", SafModeOption.ONLINE_ONLY.shortLabel())
        assertEquals("OFFLINE ONLY", SafModeOption.OFFLINE_ONLY.shortLabel())
    }
}
