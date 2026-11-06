package com.sunmi.tapro.taplink.demo.ui.utils

/** Keep both panes readable at large font sizes and in multi-window mode. */
internal fun historyUsesTwoPanes(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= if (fontScale > 1.3f) 1000f else 840f

/** Clearing a detail stays cleared; filtering away a selected item returns to the list. */
internal fun retainedHistorySelection(selectedId: String?, visibleIds: Collection<String>): String? =
    selectedId?.takeIf { it in visibleIds }
