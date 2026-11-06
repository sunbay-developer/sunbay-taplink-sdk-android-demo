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
    @Test fun wideHistorySelectsFirstOrderOnlyOnInitialEntry() {
        val first = HistorySelection().resolve(listOf("first", "second"), twoPanes = true)
        assertEquals("first", first.selectedId)
        assertFalse(first.initialSelectionPending)
        assertEquals("first", first.resolve(listOf("new", "first", "second"), true).selectedId)
    }

    @Test fun emptyInitialLoadWaitsForDataBeforeSelecting() {
        val loading = HistorySelection().resolve(emptyList(), true)
        assertTrue(loading.initialSelectionPending)
        assertEquals("first", loading.resolve(listOf("first"), true).selectedId)
    }

    @Test fun compactEntryKeepsListVisibleAndSelectsWhenWidened() {
        val compact = HistorySelection().resolve(listOf("first"), false)
        assertNull(compact.selectedId)
        assertEquals("first", compact.resolve(listOf("first"), true).selectedId)
    }

    @Test fun manualCloseStaysClosedAcrossRefreshAndRotation() {
        val closed = HistorySelection().resolve(listOf("first"), true).close()
        assertNull(closed.resolve(listOf("new", "first"), true).selectedId)
        assertNull(closed.resolve(listOf("first"), false).resolve(listOf("first"), true).selectedId)
    }

    @Test fun explicitSelectionSurvivesRotationAndDeletionDoesNotSelectAnotherOrder() {
        val selected = HistorySelection().select("second")
        assertEquals("second", selected.resolve(listOf("first", "second"), false).selectedId)
        val deleted = selected.resolve(listOf("first"), true)
        assertNull(deleted.resolve(listOf("first", "third"), true).selectedId)
    }
}
