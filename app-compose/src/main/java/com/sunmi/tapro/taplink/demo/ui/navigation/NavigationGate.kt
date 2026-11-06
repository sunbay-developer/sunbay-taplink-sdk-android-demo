package com.sunmi.tapro.taplink.demo.ui.navigation

/** Suppress a repeated tap without delaying a different action or a completion event. */
internal class NavigationGate(private val repeatWindowMillis: Long = 300L) {
    private var lastAction: String? = null
    private var lastAcceptedAt = 0L

    fun accept(action: String, nowMillis: Long): Boolean {
        if (action == lastAction && nowMillis - lastAcceptedAt < repeatWindowMillis) return false
        lastAction = action
        lastAcceptedAt = nowMillis
        return true
    }
}
