package com.sunmi.tapro.taplink.demo.service

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.sunmi.tapro.taplink.sdk.enums.SurchargeRemovalOutcome
import com.sunmi.tapro.taplink.sdk.enums.SurchargeRemovalSource
import com.sunmi.tapro.taplink.sdk.model.common.PaymentEvent
import com.sunmi.tapro.taplink.sdk.model.common.SurchargeConfig
import com.sunmi.tapro.taplink.sdk.model.request.transaction.SaleRequest
import com.sunmi.tapro.taplink.sdk.model.request.transaction.TransactionRequestValidationException
import com.sunmi.tapro.taplink.sdk.model.request.transaction.ValidationError
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.lang.reflect.Proxy
import java.math.BigDecimal
import com.sunmi.tapro.taplink.sdk.callback.PaymentCallback as SdkPaymentCallback
import com.sunmi.tapro.taplink.sdk.callback.SurchargeRemovalDecision as SdkSurchargeRemovalDecision
import com.sunmi.tapro.taplink.sdk.model.common.SurchargeRemovalInfo as SdkSurchargeRemovalInfo

/** Demo integration of XSPEC-SDK-TAPRO-SURCHARGE-RATE-001 v1.1: surchargeConfig and the Debit prompt. */
class LocalSurchargeRateTest {
    private val preferences = MemoryPreferences()
    private val context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences.store
    }
    private val requests = mutableListOf<Any>()
    private val sdkCallbacks = mutableListOf<SdkPaymentCallback>()
    private val service = TaplinkPaymentService(dispatch = { request, cb -> requests += request; sdkCallbacks += cb })
        .apply { initialize(context) }
    private val callback = object : PaymentCallback {
        override fun onSuccess(result: PaymentResult) = Unit
        override fun onFailure(code: String, message: String) = Unit
    }

    @After fun tearDown() {
        SurchargeRemovalPrompts.answer(false)
        while (SurchargeRemovalPrompts.hasPresenter) SurchargeRemovalPrompts.detachPresenter()
    }

    private fun save(settings: LocalSurchargePreferences.SurchargeSettings) = LocalSurchargePreferences.save(context, settings)

    private fun sale(surchargeAmount: BigDecimal? = null) {
        service.executeSale("ORDER-1", "REQUEST-1", BigDecimal.TEN, "USD", "sale",
            surchargeAmount = surchargeAmount, callback = callback)
    }

    @Test fun rateModeIsAttachedToEverySaleEntryPoint() {
        sale()
        assertNull((requests.last() as SaleRequest).surchargeConfig)
        save(LocalSurchargePreferences.SurchargeSettings(enabled = true, rate = "3.5"))
        sale()
        assertEquals(SurchargeConfig(false, BigDecimal("3.5")), (requests.last() as SaleRequest).surchargeConfig)
        save(LocalSurchargePreferences.SurchargeSettings(enabled = true, useHostConfig = true, rate = "abc"))
        service.executeSaleWithSaf("ORDER-2", "REQUEST-2", BigDecimal.TEN, "USD", "sale", callback = callback)
        assertEquals(SurchargeConfig(useHostConfig = true), (requests.last() as SaleRequest).surchargeConfig)
    }

    @Test fun invalidRateAndAmountConflictAreRejectedBeforeSending() {
        save(LocalSurchargePreferences.SurchargeSettings(enabled = true, rate = "0"))
        assertFalse(LocalSurchargePreferences.get(context).isValid)
        try {
            sale(); fail("expected invalid rate")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Surcharge rate"))
        }
        save(LocalSurchargePreferences.SurchargeSettings(enabled = true, rate = "3"))
        try {
            sale(surchargeAmount = BigDecimal("0.30")); fail("expected SDK conflict")
        } catch (e: TransactionRequestValidationException) {
            assertTrue(e.errors.contains(ValidationError.SurchargeConfigConflict))
        }
        assertTrue(requests.isEmpty())
    }

    @Test fun posPromptIsClaimedOnlyWhenEnabledAndPresentedThenClosedOnResolution() {
        save(LocalSurchargePreferences.SurchargeSettings(enabled = true, rate = "3", posConfirmation = false))
        sale()
        val decisions = mutableListOf<String>()
        val decision = object : SdkSurchargeRemovalDecision {
            override fun accept() { decisions += "ACCEPT" }
            override fun reject() { decisions += "REJECT" }
        }
        val info = SdkSurchargeRemovalInfo("REQUEST-1", "ORDER-1", BigDecimal("30"), BigDecimal("1030"), BigDecimal("1000"))
        assertFalse(sdkCallbacks.last().onSurchargeRemovalRequired(info, decision))

        save(LocalSurchargePreferences.SurchargeSettings(enabled = true, rate = "3", posConfirmation = true))
        assertFalse("no screen attached", sdkCallbacks.last().onSurchargeRemovalRequired(info, decision))
        SurchargeRemovalPrompts.attachPresenter()
        assertTrue(sdkCallbacks.last().onSurchargeRemovalRequired(info, decision))
        val prompt = SurchargeRemovalPrompts.prompt.value!!
        assertEquals(BigDecimal("0.30"), prompt.info.surchargeAmount)
        assertEquals(BigDecimal("10.00"), prompt.info.totalAmountWithoutSurcharge)
        assertEquals(60, prompt.info.timeoutSeconds)

        sdkCallbacks.last().onProgress(
            PaymentEvent.SurchargeRemovalResolved(
                SurchargeRemovalOutcome.REMOVED, SurchargeRemovalSource.TERMINAL, "REQUEST-1", "ORDER-1"
            )
        )
        assertNull(SurchargeRemovalPrompts.prompt.value)
        assertTrue(decisions.isEmpty())

        assertTrue(sdkCallbacks.last().onSurchargeRemovalRequired(info, decision))
        SurchargeRemovalPrompts.answer(accept = true)
        assertEquals(listOf("ACCEPT"), decisions)
        assertNull(SurchargeRemovalPrompts.prompt.value)
    }

    /** Test only the SharedPreferences operations used by the production preference stores. */
    private class MemoryPreferences {
        private val values = mutableMapOf<String, Any>()
        private val editor = Proxy.newProxyInstance(
            SharedPreferences.Editor::class.java.classLoader, arrayOf(SharedPreferences.Editor::class.java)
        ) { receiver, method, arguments ->
            when (method.name) {
                "putBoolean", "putString" -> {
                    values[arguments[0] as String] = arguments[1] as Any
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
                "getBoolean", "getString" -> values[arguments[0] as String] ?: arguments[1]
                "edit" -> editor
                else -> error("Unexpected preferences operation: ${method.name}")
            }
        } as SharedPreferences
    }
}
