package com.sunmi.tapro.taplink.demo.ui.navigation

import org.junit.Assert.*
import org.junit.Test

class NavigationGateTest {
    @Test fun rapidReturnFromNewPageIsNotDropped() {
        val gate = NavigationGate()
        assertTrue(gate.accept("open:orders", 1000))
        assertTrue(gate.accept("back", 1050))
        assertTrue(gate.accept("open:settings", 1100))
    }

    @Test fun duplicateTapDoesNotExtendTheLock() {
        val gate = NavigationGate()
        assertTrue(gate.accept("open:orders", 1000))
        assertFalse(gate.accept("open:orders", 1100))
        assertFalse(gate.accept("open:orders", 1299))
        assertTrue(gate.accept("open:orders", 1300))
    }

    @Test fun aDifferentTransactionCanOpenImmediately() {
        val gate = NavigationGate()
        assertTrue(gate.accept("open:result/one", 0))
        assertTrue(gate.accept("open:result/two", 1))
    }

    @Test fun returningThenReopeningDoesNotRetainAnOldLock() {
        val gate = NavigationGate()
        assertTrue(gate.accept("open:orders", 1000))
        assertTrue(gate.accept("back", 1050))
        assertTrue(gate.accept("open:orders", 1100))
    }
}
