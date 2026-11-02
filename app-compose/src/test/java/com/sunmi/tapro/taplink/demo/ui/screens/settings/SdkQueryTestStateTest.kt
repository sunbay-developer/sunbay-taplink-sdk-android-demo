package com.sunmi.tapro.taplink.demo.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** N01/N02: snapshot routing inputs and isolate late callbacks between diagnostic runs. */
class SdkQueryTestStateTest {
    @Test fun `default route is null while explicit blank remains an SDK validation input`() {
        assertEquals(null, SdkQueryTestState(terminalSn = "A").begin().request?.terminalSn)
        assertEquals("  ", SdkQueryTestState(explicitTerminal = true, terminalSn = "  ").begin().request?.terminalSn)
    }
    @Test fun `editing fields does not change the submitted query target`() {
        val running = SdkQueryTestState(explicitTerminal = true, terminalSn = "A", requestId = "original").begin()
        val edited = running.copy(terminalSn = "B", requestId = "different")
        assertEquals("A", edited.request?.terminalSn)
        assertEquals("original", edited.request?.transactionRequestId)
    }
    @Test fun `late callback cannot update a newer run`() {
        val old = SdkQueryTestState().begin()
        val next = old.begin()
        assertEquals(next, next.record(old.generation, "old", terminal = true))
        assertTrue(next.running)
    }
    @Test fun `progress does not finish a query and terminal callbacks remain countable`() {
        val run = SdkQueryTestState().begin()
        val progress = run.record(run.generation, "PRINTING", terminal = false)
        assertTrue(progress.running)
        val done = progress.record(run.generation, "SUCCESS", terminal = true)
        assertFalse(done.running)
        assertEquals(1, done.terminalCallbackCount)
        assertEquals(2, done.record(run.generation, "duplicate", terminal = true).terminalCallbackCount)
    }
    @Test fun `event history remains bounded`() {
        var run = SdkQueryTestState().begin()
        repeat(100) { run = run.record(run.generation, "event $it", terminal = false) }
        assertEquals(12, run.events.size)
        assertEquals("event 99", run.events.last())
    }
}
