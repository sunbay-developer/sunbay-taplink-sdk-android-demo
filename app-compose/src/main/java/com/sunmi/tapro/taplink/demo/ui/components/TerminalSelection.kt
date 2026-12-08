package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import kotlinx.coroutines.delay

@Composable
internal fun observeTerminals(pollAvailability: Boolean = false): com.sunmi.tapro.taplink.demo.repository.TerminalDirectoryState {
    val directory = DependencyProvider.terminalDirectory
    val state by directory.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, pollAvailability) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            directory.refresh()
            if (pollAvailability) {
                while (true) {
                    delay(1000)
                    directory.refresh()
                }
            }
        }
    }
    return state
}
