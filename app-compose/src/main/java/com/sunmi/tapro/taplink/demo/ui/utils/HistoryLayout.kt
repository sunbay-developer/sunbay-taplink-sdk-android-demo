package com.sunmi.tapro.taplink.demo.ui.utils

/** Keep both panes readable at large font sizes and in multi-window mode. */
internal fun historyUsesTwoPanes(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= if (fontScale > 1.3f) 1000f else 840f

/** Clearing a detail stays cleared; filtering away a selected item returns to the list. */
internal fun retainedHistorySelection(selectedId: String?, visibleIds: Collection<String>): String? =
    selectedId?.takeIf { it in visibleIds }


/** Select once when the wide history first receives data; explicit closure is sticky. */
internal data class HistorySelection(
    val selectedId: String? = null,
    val initialSelectionPending: Boolean = true,
) {
    fun resolve(visibleIds: List<String>, twoPanes: Boolean): HistorySelection {
        if (initialSelectionPending && twoPanes && visibleIds.isNotEmpty()) {
            return select(visibleIds.first())
        }
        return copy(selectedId = retainedHistorySelection(selectedId, visibleIds))
    }

    fun select(id: String) = HistorySelection(id, initialSelectionPending = false)
    fun close() = HistorySelection(initialSelectionPending = false)
}
