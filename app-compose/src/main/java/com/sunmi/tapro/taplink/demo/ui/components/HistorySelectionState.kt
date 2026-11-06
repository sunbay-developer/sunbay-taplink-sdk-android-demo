package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.sunmi.tapro.taplink.demo.ui.utils.HistorySelection

private val historySelectionSaver = listSaver<HistorySelection, Any>(
    save = { listOf(it.selectedId.orEmpty(), it.initialSelectionPending) },
    restore = { HistorySelection((it[0] as String).ifEmpty { null }, it[1] as Boolean) },
)

@Composable
internal fun rememberHistorySelection(): MutableState<HistorySelection> =
    rememberSaveable(stateSaver = historySelectionSaver) { mutableStateOf(HistorySelection()) }
