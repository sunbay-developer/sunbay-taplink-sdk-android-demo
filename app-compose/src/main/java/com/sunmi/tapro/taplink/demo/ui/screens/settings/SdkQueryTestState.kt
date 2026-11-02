package com.sunmi.tapro.taplink.demo.ui.screens.settings

/** Snapshot of the original transaction being queried, independent of editable fields. */
data class SdkQueryTestRequest(val transactionRequestId: String, val terminalSn: String?)

data class SdkQueryTestState(
    val explicitTerminal: Boolean = false,
    val terminalSn: String = "",
    val requestId: String = "",
    val generation: Long = 0,
    val request: SdkQueryTestRequest? = null,
    val running: Boolean = false,
    val terminalCallbackCount: Int = 0,
    val events: List<String> = emptyList(),
) {
    fun begin(): SdkQueryTestState = copy(
        generation = generation + 1,
        request = SdkQueryTestRequest(requestId, if (explicitTerminal) terminalSn else null),
        running = true,
        terminalCallbackCount = 0,
        events = emptyList(),
    )

    fun record(callbackGeneration: Long, event: String, terminal: Boolean): SdkQueryTestState {
        if (callbackGeneration != generation) return this
        return copy(
            running = running && !terminal,
            terminalCallbackCount = terminalCallbackCount + if (terminal) 1 else 0,
            events = (events + event).takeLast(12),
        )
    }
}
