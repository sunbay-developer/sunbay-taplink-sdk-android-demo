package com.sunmi.tapro.taplink.demo.ui.screens.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
            val compact = maxWidth < 480.dp
            val stackCloudControls = maxWidth < 280.dp
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModeFilterRow(
                        selectedMode = selectedMode,
                        unknownOnly = unknownOnly,
                        onMode = onMode,
                        modifier = if (cloudState == null || stackCloudControls) {
                            Modifier.widthIn(max = 280.dp).fillMaxWidth()
                        } else Modifier.weight(1f),
                    )
                    if (!stackCloudControls) cloudState?.let {
                        CloudSyncControls(it, onCloudIntent, compact = compact)
                    }
                }
                if (stackCloudControls) cloudState?.let {
                    CloudSyncControls(it, onCloudIntent, compact = true)
                }
                batchNo?.let {
                    InputChip(
                        selected = true,
                        onClick = onClearBatch,
                        label = { Text("Batch $it", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            Icon(Icons.Default.Close, "Clear batch filter", Modifier.size(16.dp))
                        },
                    )
                }
                QuickFilterChips(selectedFilter, onFilter, modifier = Modifier.fillMaxWidth())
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
