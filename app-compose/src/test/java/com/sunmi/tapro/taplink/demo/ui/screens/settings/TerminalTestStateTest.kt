package com.sunmi.tapro.taplink.demo.ui.screens.settings

import org.junit.Assert.*
import org.junit.Test

class TerminalTestStateTest {
    @Test fun originalQueryTargetSurvivesSelectionAndDefaultChanges() {
        val submitted = TerminalTestState(selectedSn = "A").beginPayment("request-A", "A")
        val changed = submitted.copy(selectedSn = "B", activeRequestId = null)
        assertEquals("A", changed.originalSn)
        assertEquals("request-A", changed.originalRequestId)
        assertTrue(changed.requiresQuery)
    }
    @Test fun defaultIsResolvedBeforePaymentForLaterOriginalQuery() {
        val state = TerminalTestState().beginPayment("request-A", "verified-default-A")
        assertEquals("verified-default-A", state.originalSn)
        assertNull(state.selectedSn)
    }
    @Test fun diagnosticHistoryIsBounded() {
        val state = (1..20).fold(TerminalTestState()) { current, n -> current.event("event-$n") }
        assertEquals(12, state.events.size)
        assertEquals("event-20", state.events.last())
    }
}
