package com.sunmi.tapro.taplink.demo.service

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.sunmi.tapro.taplink.sdk.model.common.TipConfig
import com.sunmi.tapro.taplink.sdk.model.request.transaction.PostAuthRequest
import com.sunmi.tapro.taplink.sdk.model.request.transaction.SaleRequest
import com.sunmi.tapro.taplink.sdk.model.request.transaction.TransactionRequestValidationException
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.math.BigDecimal

class LocalSaleTipAdjustmentTest {
    private val preferences = MemoryPreferences()
    private val context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences.store
    }
    private val requests = mutableListOf<Any>()
    private val service = newService()
    private val callback = object : PaymentCallback {
        override fun onSuccess(result: PaymentResult) = Unit
        override fun onFailure(code: String, message: String) = Unit
    }

    private fun newService() = TaplinkPaymentService(dispatch = { request, _ -> requests += request })
        .apply { initialize(context) }

    private fun sale(target: PaymentService = service, tips: TipConfig? = null, tipAmount: BigDecimal? = null) {
        target.executeSale("ORDER-1", "REQUEST-1", BigDecimal.TEN, "USD", "sale",
            tipAmount = tipAmount, tipConfig = tips, callback = callback)
    }

    @Test fun defaultAndPersistedChoicesReachEveryNewSale() {
        assertFalse(LocalSaleTipPreferences.isAdjustmentAllowed(context))
        sale()
        assertEquals(false, (requests.last() as SaleRequest).tipConfig?.allowTipAdjustment)
        for (enabled in listOf(true, false)) {
            LocalSaleTipPreferences.setAdjustmentAllowed(context, enabled)
            assertEquals(enabled, LocalSaleTipPreferences.isAdjustmentAllowed(context))
            sale(newService())
            assertEquals(enabled, (requests.last() as SaleRequest).tipConfig?.allowTipAdjustment)
        }
    }

    @Test fun selectedTerminalReadsUpdatedSettingAndPreservesTheSubmittedRequest() {
        val terminal = service.forTerminal("TERMINAL-A")
        LocalSaleTipPreferences.setAdjustmentAllowed(context, true)
        sale(terminal, tipAmount = BigDecimal.ONE)
        val original = requests.last() as SaleRequest
        assertEquals("TERMINAL-A", original.terminalSn)
        assertEquals(BigDecimal("100"), original.amount.tipAmount)
        assertEquals(true, original.tipConfig?.allowTipAdjustment)

        LocalSaleTipPreferences.setAdjustmentAllowed(context, false)
        sale(terminal, tipAmount = BigDecimal.ZERO)
        assertEquals(false, (requests.last() as SaleRequest).tipConfig?.allowTipAdjustment)
        assertEquals(true, original.tipConfig?.allowTipAdjustment)
    }

    @Test fun safSaleRetainsTerminalCollectionAndAdjustmentChoice() {
        val collection = TipConfig(useHostConfig = true)
        for (enabled in listOf(false, true)) {
            LocalSaleTipPreferences.setAdjustmentAllowed(context, enabled)
            service.forTerminal("TERMINAL-B").executeSaleWithSaf(
                "ORDER-2", "REQUEST-2", BigDecimal.TEN, "USD", "sale",
                tipConfig = collection, safMode = SafModeOption.OFFLINE_ONLY, callback = callback
            )
            val request = requests.last() as SaleRequest
            assertEquals("TERMINAL-B", request.terminalSn)
            assertEquals(enabled, request.tipConfig?.allowTipAdjustment)
            assertEquals(true, request.tipConfig?.useHostConfig)
            assertEquals("OFFLINE_ONLY", request.safMode?.name)
            assertNull(collection.allowTipAdjustment)
        }
    }

    @Test fun collectionAndKnownAmountRemainExclusive() {
        LocalSaleTipPreferences.setAdjustmentAllowed(context, true)
        assertThrows(TransactionRequestValidationException::class.java) {
            sale(tips = TipConfig(onScreenTip = false), tipAmount = BigDecimal.ZERO)
        }
        assertTrue(requests.isEmpty())
    }

    @Test fun postAuthKeepsItsOwnTipConfiguration() {
        LocalSaleTipPreferences.setAdjustmentAllowed(context, true)
        val collection = TipConfig(onScreenTip = true)
        service.executePostAuth("ORDER-3", "REQUEST-3", "ORIGINAL-3", BigDecimal.TEN,
            "USD", "post auth", tipConfig = collection, callback = callback)
        assertNull((requests.last() as PostAuthRequest).tipConfig?.allowTipAdjustment)
        assertTrue((requests.last() as PostAuthRequest).tipConfig!!.onScreenTip)
    }

    /** Test only the SharedPreferences operations used by the production preference store. */
    private class MemoryPreferences {
        private val values = mutableMapOf<String, Boolean>()
        private val editor = Proxy.newProxyInstance(
            SharedPreferences.Editor::class.java.classLoader, arrayOf(SharedPreferences.Editor::class.java)
        ) { receiver, method, arguments ->
            when (method.name) {
                "putBoolean" -> {
                    values[arguments[0] as String] = arguments[1] as Boolean
                    receiver
                }
                "apply" -> null
                else -> error("Unexpected editor operation: ${method.name}")
            }
        } as SharedPreferences.Editor

        val store = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader, arrayOf(SharedPreferences::class.java)
        ) { _, method, arguments ->
            when (method.name) {
                "getBoolean" -> values[arguments[0] as String] ?: arguments[1]
                // Other Sale preferences (surcharge rate mode) stay at their defaults here.
                "getString" -> arguments[1]
                "edit" -> editor
                else -> error("Unexpected preferences operation: ${method.name}")
            }
        } as SharedPreferences
    }
}
