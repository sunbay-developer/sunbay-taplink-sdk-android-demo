package com.sunmi.tapro.taplink.demo.service

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean

/** Invalidates asynchronous work when a new operation starts or the connection changes. */
class OperationGeneration(
    private val isSessionAvailable: () -> Boolean = { true },
    private val currentSession: () -> Int,
) {
    class Token internal constructor(internal val generation: Int, internal val session: Int)

    private val generation = AtomicInteger(0)
    private val closed = AtomicBoolean(false)

    fun next(): Token = Token(generation.incrementAndGet(), currentSession())

    fun owns(token: Token): Boolean = !closed.get() && generation.get() == token.generation

    fun isCurrent(token: Token): Boolean =
        owns(token) && currentSession() == token.session && isSessionAvailable()

    fun close() { closed.set(true); invalidate() }

    fun invalidate() { generation.incrementAndGet() }
}
