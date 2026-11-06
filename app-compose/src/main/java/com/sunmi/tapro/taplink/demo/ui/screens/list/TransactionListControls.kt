package com.sunmi.tapro.taplink.demo.ui.screens.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryPage
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryRequest
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistoryIntent
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudHistoryState
import com.sunmi.tapro.taplink.demo.ui.screens.cloud.CloudSyncControls
import com.sunmi.tapro.taplink.demo.ui.screens.list.components.FilterType
import com.sunmi.tapro.taplink.demo.ui.screens.list.components.QuickFilterChips
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme

@Composable
internal fun TransactionListControls(
    selectedMode: ConnectionMode?,
    unknownOnly: Boolean,
    batchNo: String?,
    selectedFilter: FilterType,
    cloudState: CloudHistoryState?,
    onMode: (ConnectionMode?, Boolean) -> Unit,
    onClearBatch: () -> Unit,
    onFilter: (FilterType) -> Unit,
    onCloudIntent: (CloudHistoryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            val fontScale = LocalDensity.current.fontScale
            val inlineCloud = maxWidth >= if (fontScale > 1.3f) 1000.dp else 600.dp
            val compactCloud = maxWidth < 840.dp || fontScale > 1.3f
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickFilterChips(selectedFilter, onFilter, Modifier.weight(1f))
                    if (inlineCloud) cloudState?.let {
                        CloudSyncControls(it, onCloudIntent, compact = compactCloud)
                    }
                    ModeFilterMenu(selectedMode, unknownOnly, onMode)
                }
                if (!inlineCloud) cloudState?.let {
                    CloudSyncControls(it, onCloudIntent, compact = compactCloud,
                        modifier = Modifier.align(Alignment.End))
                }
                if (selectedMode != null || unknownOnly || batchNo != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectedMode != null || unknownOnly) {
                        InputChip(
                            selected = true,
                            onClick = { onMode(null, false) },
                            label = { Text(if (unknownOnly) "Unknown mode" else selectedMode?.displayName().orEmpty()) },
                            trailingIcon = { Icon(Icons.Default.Close, "Clear connection mode filter", Modifier.size(16.dp)) },
                        )
                    }
                    batchNo?.let {
                        InputChip(
                            selected = true,
                            onClick = onClearBatch,
                            label = { Text("Batch $it", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingIcon = { Icon(Icons.Default.Close, "Clear batch filter", Modifier.size(16.dp)) },
                        )
                    }
                }
                cloudState?.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 180, name = "800dp landscape list pane")
@Preview(showBackground = true, widthDp = 240, heightDp = 240, name = "Narrow landscape list pane")
@Preview(showBackground = true, widthDp = 512, heightDp = 180, name = "1280dp landscape list pane")
@Preview(showBackground = true, widthDp = 360, heightDp = 180, name = "Portrait")
@Composable
private fun TransactionListControlsPreview() {
    TaplinkTheme {
        TransactionListControls(
            selectedMode = ConnectionMode.CLOUD,
            unknownOnly = false,
            batchNo = "12345678901234567890",
            selectedFilter = FilterType.ALL,
            cloudState = CloudHistoryState(CloudQueryRequest(), page = CloudQueryPage(emptyList(), "next")),
            onMode = { _, _ -> },
            onClearBatch = {},
            onFilter = {},
            onCloudIntent = {},
        )
    }
}
