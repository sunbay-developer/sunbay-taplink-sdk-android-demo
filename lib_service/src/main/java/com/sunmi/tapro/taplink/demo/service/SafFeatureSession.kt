package com.sunmi.tapro.taplink.demo.service

/** Checks SAF once per connection and owns the optional result subscription. */
class SafFeatureSession(
    private val paymentService: PaymentService,
    private val resultListener: SafResultListener,
) {
    private var connectionKey: Any? = null
    private var generation = 0L
    private var checking = false
    private var enabled: Boolean? = null
    private var failure: SafOperationError? = null
    private var registered = false
    private val waiting = mutableListOf<SafCallback<Boolean>>()

    val isEnabled: Boolean
        @Synchronized get() = enabled == true

    // SDK callbacks can be synchronous or arrive on a background thread.
    @Synchronized
    fun refresh(key: Any, force: Boolean = false, callback: SafCallback<Boolean>? = null) {
        if (connectionKey != key) {
            stop()
            connectionKey = key
        }
        if (!force && !checking) {
            enabled?.let { callback?.onSuccess(it); return }
            failure?.let { callback?.onFailure(it); return }
        }
        callback?.let(waiting::add)
        if (checking) return
        checking = true
        val attempt = ++generation
        try {
            paymentService.getOfflineMode(object : SafCallback<Boolean> {
                override fun onSuccess(result: Boolean) = complete(attempt, result, null)
                override fun onFailure(error: SafOperationError) = complete(attempt, null, error)
            })
        } catch (error: Exception) {
            complete(attempt, null, localError(error))
        }
    }

    /** Apply the confirmed result of an explicit SAF mode change. */
    @Synchronized
    fun updateEnabled(value: Boolean) {
        complete(++generation, value, null)
    }

    @Synchronized
    private fun complete(attempt: Long, value: Boolean?, error: SafOperationError?) {
        if (attempt != generation) return
        checking = false
        enabled = value
        failure = error
        try {
            if (value == true && !registered) {
                paymentService.registerSafResultListener(resultListener)
                registered = true
            } else if (value != true) {
                removeSubscription()
            }
        } catch (exception: Exception) {
            enabled = null
            failure = localError(exception)
        }
        val outcome = enabled == true
        val outcomeError = failure
        val callbacks = waiting.toList()
        waiting.clear()
        callbacks.forEach {
            if (outcomeError != null) it.onFailure(outcomeError) else it.onSuccess(outcome)
        }
    }

    @Synchronized
    fun stop() {
        generation++
        connectionKey = null
        checking = false
        enabled = null
        failure = null
        waiting.clear()
        removeSubscription()
    }

    private fun removeSubscription() {
        if (registered) {
            registered = false
            paymentService.removeSafResultListener()
        }
    }

    private fun localError(error: Exception) = SafOperationError(
        code = "SAF_SYNC_ERROR",
        message = error.message ?: "Unable to initialize SAF synchronization",
    )
}
