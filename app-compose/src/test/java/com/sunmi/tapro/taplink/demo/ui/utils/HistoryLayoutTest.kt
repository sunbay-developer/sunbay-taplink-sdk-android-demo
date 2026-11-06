package com.sunmi.tapro.taplink.demo.ui.utils

import org.junit.Assert.*
import org.junit.Test

class HistoryLayoutTest {
    @Test fun closingDetailDoesNotSelectTheFirstTransaction() {
        assertNull(retainedHistorySelection(null, listOf("first", "second")))
    }

    @Test fun refreshAndReorderingKeepTheSelectedTransaction() {
        assertEquals("second", retainedHistorySelection("second", listOf("new", "second", "first")))
    }

    @Test fun filteringOrDeletingTheSelectedTransactionClosesDetail() {
        assertNull(retainedHistorySelection("second", listOf("first")))
        assertNull(retainedHistorySelection("second", emptyList()))
    }

    @Test fun compactLandscapeUsesTheFullWidthForOnePane() {
        assertFalse(historyUsesTwoPanes(640f, 1f))
        assertFalse(historyUsesTwoPanes(800f, 1f))
        assertTrue(historyUsesTwoPanes(840f, 1f))
    }

    @Test fun largeTextReservesMoreSpaceForEachPane() {
        assertFalse(historyUsesTwoPanes(960f, 1.5f))
        assertTrue(historyUsesTwoPanes(1024f, 1.5f))
    }
}
