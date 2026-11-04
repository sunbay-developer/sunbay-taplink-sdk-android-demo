package com.sunmi.tapro.taplink.saf.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView

private const val DEBOUNCE_INTERVAL_MS = 500L

/**
 * Returns a debounced wrapper around [onClick] that ignores rapid consecutive taps
 * within [debounceMs] milliseconds, preventing double-tap and navigation races.
 */
@Composable
fun rememberDebouncedClick(
    debounceMs: Long = DEBOUNCE_INTERVAL_MS,
    onClick: () -> Unit,
): () -> Unit {
    val view = LocalView.current
    val currentOnClick = rememberUpdatedState(onClick)
    return remember(view, debounceMs) {
        var lastClick = 0L
        {
            val now = System.currentTimeMillis()
            if (now - lastClick >= debounceMs) {
                lastClick = now
                currentOnClick.value()
            }
        }
    }
}
