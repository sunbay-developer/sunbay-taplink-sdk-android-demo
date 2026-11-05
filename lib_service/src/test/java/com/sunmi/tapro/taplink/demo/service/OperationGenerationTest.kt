package com.sunmi.tapro.taplink.demo.service

import org.junit.Assert.assertEquals
import org.junit.Test

class OperationGenerationTest {
    @Test fun disconnectedRecoveryStopsEvenWhenConnectionGenerationDoesNotChange() {
        var connected = true
        val guard = OperationGeneration(isSessionAvailable = { connected }) { 7 }
        val recovery = guard.next()
        var batchCalls = 0
        connected = false
        if (guard.isCurrent(recovery)) batchCalls++
        if (guard.owns(recovery) && !guard.isCurrent(recovery)) guard.invalidate()
        connected = true
        if (guard.isCurrent(recovery)) batchCalls++
        assertEquals(0, batchCalls)
    }

    @Test fun completedNewTaskRejectsLateResultFromPreviousPoll() {
        val guard = OperationGeneration { 1 }
        var displayed = "A"
        val first = guard.next()
        val lateCallback = { if (guard.isCurrent(first)) displayed = "A RUNNING" }
        val second = guard.next()
        if (guard.isCurrent(second)) { displayed = "B COMPLETED"; guard.invalidate() }
        lateCallback()
        assertEquals("B COMPLETED", displayed)
    }

    @Test fun disposedOrReconnectedRecoveryNeverSendsAnotherBatchClose() {
        var session = 1
        val guard = OperationGeneration { session }
        var batchCloseCalls = 0
        val disposed = guard.next()
        guard.close()
        if (guard.isCurrent(disposed)) batchCloseCalls++
        if (guard.isCurrent(guard.next())) batchCloseCalls++
        val activeGuard = OperationGeneration { session }
        val reconnected = activeGuard.next()
        session++
        if (activeGuard.isCurrent(reconnected)) batchCloseCalls++
        assertEquals(0, batchCloseCalls)
    }

    @Test fun currentRecoverySendsOnceAndRetainsItsOriginalIdentity() {
        val guard = OperationGeneration { 1 }
        val token = guard.next()
        val sent = mutableListOf<Pair<String, String>>()
        val callback = {
            if (guard.isCurrent(token)) {
                guard.invalidate()
                sent.add("terminal-A" to "original-batch-id")
            }
        }
        callback()
        callback()
        assertEquals(listOf("terminal-A" to "original-batch-id"), sent)
    }
    @Test fun sessionCancellationBelongsToCurrentOperationAndCanStopLoading() {
        var session = 1
        var loading = true
        val guard = OperationGeneration { session }
        val replaced = guard.next()
        val current = guard.next()
        org.junit.Assert.assertFalse(guard.owns(replaced))
        session++
        if (guard.owns(current) && !guard.isCurrent(current)) {
            guard.invalidate()
            loading = false
        }
        org.junit.Assert.assertFalse(loading)
        org.junit.Assert.assertFalse(guard.owns(current))
    }
}
