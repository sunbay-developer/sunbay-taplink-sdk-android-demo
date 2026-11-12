package com.sunmi.tapro.taplink.demo.ui.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.components.PosDialog
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest

@Composable
internal fun CloudSyncControls(
    state: CloudHistoryState,
    onIntent: (CloudHistoryIntent) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    var filtersOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (compact) {
            CloudControlTooltip("Sync cloud orders") {
                FilledTonalIconButton(
                    onClick = { onIntent(CloudHistoryIntent.Search) },
                    enabled = !state.loading,
                    modifier = Modifier.size(48.dp),
                ) { SyncIcon(state.loading) }
            }
        } else {
            FilledTonalButton(
                onClick = { onIntent(CloudHistoryIntent.Search) },
                enabled = !state.loading,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                SyncIcon(state.loading)
                Spacer(Modifier.width(8.dp))
                Text(if (state.loading) "Syncing" else "Sync Cloud", maxLines = 1)
            }
        }
        CloudControlTooltip("Cloud sync filters") {
            IconButton(onClick = { filtersOpen = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Tune, contentDescription = "Cloud sync filters")
            }
        }
        if (state.page?.nextToken != null) {
            CloudControlTooltip("Load next cloud page") {
                IconButton(
                    onClick = { onIntent(CloudHistoryIntent.NextPage) },
                    enabled = !state.loading,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Load next cloud page")
                }
            }
        }
    }
    if (filtersOpen) {
        CloudSyncFiltersDialog(
            request = state.request,
            onApply = { draft ->
                if (draft != state.request) onIntent(CloudHistoryIntent.Edit(draft))
                onIntent(CloudHistoryIntent.Search)
            },
            onDismiss = { filtersOpen = false },
        )
    }
}

@Composable
internal fun CloudSyncFiltersDialog(
    request: CloudQueryRequest,
    onApply: (CloudQueryRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(request) { mutableStateOf(request) }
    PosDialog(
        onDismissRequest = onDismiss,
        title = "Cloud sync filters",
        subtitle = "Choose which cloud orders to sync into this list.",
        icon = Icons.Default.Tune,
        confirmText = "Apply & sync",
        confirmEnabled = !draft.filterByTerminal || draft.terminalSn.isNotBlank(),
        onConfirm = {
            onApply(draft)
            onDismiss()
        },
        onDismiss = onDismiss,
    ) {
        HistoryFilters(draft) { draft = it }
    }
}

@Composable
private fun SyncIcon(loading: Boolean) {
    if (loading) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    } else {
        Icon(Icons.Default.Sync, contentDescription = "Sync cloud orders", modifier = Modifier.size(20.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudControlTooltip(label: String, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        content = content,
    )
}
