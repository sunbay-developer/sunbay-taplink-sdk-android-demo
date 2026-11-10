package com.sunmi.tapro.taplink.demo.service

import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class SafFeatureSessionTest {
    private val calls = mutableListOf<String>()
    private val checks = mutableListOf<SafCallback<Boolean>>()
    private var throwingCall: String? = null
    private val service = Proxy.newProxyInstance(PaymentService::class.java.classLoader,
        arrayOf(PaymentService::class.java)) { _, method, args ->
        calls += method.name
        if (method.name == throwingCall) throw IllegalStateException("SDK unavailable")
        if (method.name == "getOfflineMode") {
            @Suppress("UNCHECKED_CAST")
            checks += args[0] as SafCallback<Boolean>
        }
        null
    } as PaymentService
    private val session = SafFeatureSession(service, object : SafResultListener {
        override fun onFinalResult(result: SafUploadSummary) = Unit
    })

    @Test fun disabledSafDoesNotSubscribeOrRepeatAutomaticChecks() {
        session.refresh("connection")
        checks.single().onSuccess(false)
        repeat(5) { session.refresh("connection") }
        session.stop()
        assertEquals(listOf("getOfflineMode"), calls)
    }

    @Test fun deniedSafDoesNotSubscribeOrRetryOnEveryScreenRefresh() {
        session.refresh("connection")
        checks.single().onFailure(SafOperationError("303", "API not permitted"))
        repeat(5) { session.refresh("connection") }
        assertEquals(listOf("getOfflineMode"), calls)
    }

    @Test fun concurrentConsumersShareOneCheckAndSubscription() {
        val values = mutableListOf<Boolean>()
        repeat(3) { session.refresh("connection", callback = callback(values)) }
        checks.single().onSuccess(true)
        session.refresh("connection", callback = callback(values))
        assertEquals(listOf(true, true, true, true), values)
        assertEquals(listOf("getOfflineMode", "registerSafResultListener"), calls)
    }

    @Test fun disablingStopsSubscriptionAndIgnoresAnOlderCheck() {
        session.refresh("connection")
        checks.single().onSuccess(true)
        session.refresh("connection", force = true)
        session.updateEnabled(false)
        checks.last().onSuccess(true)
        session.refresh("connection")
        assertEquals(1, calls.count { it == "registerSafResultListener" })
        assertEquals(1, calls.count { it == "removeSafResultListener" })
        assertEquals(2, checks.size)
    }

    @Test fun explicitRefreshCanEnableSafAfterItWasDisabled() {
        session.refresh("connection")
        checks.single().onSuccess(false)
        session.refresh("connection", force = true)
        checks.last().onSuccess(true)
        assertEquals(listOf("getOfflineMode", "getOfflineMode", "registerSafResultListener"), calls)
    }

    @Test fun switchingConnectionInvalidatesOldCallbacksAndRechecksSupport() {
        session.refresh("A")
        session.refresh("B")
        checks[0].onSuccess(true)
        checks[1].onSuccess(false)
        assertEquals(listOf("getOfflineMode", "getOfflineMode"), calls)
    }

    @Test fun disconnectedSessionIgnoresLateSuccess() {
        session.refresh("connection")
        session.stop()
        checks.single().onSuccess(true)
        assertEquals(listOf("getOfflineMode"), calls)
    }

    @Test fun connectionChangeRemovesOldSubscriptionBeforeCheckingAgain() {
        session.refresh("A")
        checks.single().onSuccess(true)
        session.refresh("B")
        checks.last().onSuccess(false)
        assertEquals(listOf("getOfflineMode", "registerSafResultListener",
            "removeSafResultListener", "getOfflineMode"), calls)
    }

    @Test fun confirmedModeChangesSubscribeAndUnsubscribeOnlyOnce() {
        session.refresh("connection")
        checks.single().onSuccess(false)
        repeat(3) { session.updateEnabled(true) }
        repeat(3) { session.updateEnabled(false) }
        assertEquals(listOf("getOfflineMode", "registerSafResultListener", "removeSafResultListener"), calls)
    }

    @Test fun failedRefreshStopsAnExistingSubscription() {
        session.refresh("connection")
        checks.single().onSuccess(true)
        session.refresh("connection", force = true)
        checks.last().onFailure(SafOperationError("303", "API not permitted"))
        session.refresh("connection")
        assertEquals(listOf("getOfflineMode", "registerSafResultListener", "getOfflineMode",
            "removeSafResultListener"), calls)
    }

    @Test fun explicitRefreshCanRecoverAfterPermissionChanges() {
        session.refresh("connection")
        checks.single().onFailure(SafOperationError("303", "API not permitted"))
        session.refresh("connection", force = true)
        checks.last().onSuccess(true)
        assertEquals(listOf("getOfflineMode", "getOfflineMode", "registerSafResultListener"), calls)
    }

    @Test fun synchronousCheckFailureDoesNotLeaveAnotherCallerWaiting() {
        throwingCall = "getOfflineMode"
        val errors = mutableListOf<String>()
        val callback = object : SafCallback<Boolean> {
            override fun onSuccess(result: Boolean) { fail("Unexpected success") }
            override fun onFailure(error: SafOperationError) { errors += error.code }
        }
        repeat(2) { session.refresh("connection", callback = callback) }
        assertEquals(listOf("SAF_SYNC_ERROR", "SAF_SYNC_ERROR"), errors)
        assertEquals(listOf("getOfflineMode"), calls)
    }

    @Test fun registrationExceptionDoesNotClaimSafIsEnabledOrAutomaticallyRetry() {
        throwingCall = "registerSafResultListener"
        session.refresh("connection")
        checks.single().onSuccess(true)
        session.refresh("connection")
        assertFalse(session.isEnabled)
        assertEquals(listOf("getOfflineMode", "registerSafResultListener"), calls)
    }

    private fun callback(values: MutableList<Boolean>) = object : SafCallback<Boolean> {
        override fun onSuccess(result: Boolean) { values += result }
        override fun onFailure(error: SafOperationError) { fail(error.message) }
    }
}
