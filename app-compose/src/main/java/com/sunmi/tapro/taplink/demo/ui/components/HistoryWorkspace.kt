package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.utils.historyUsesTwoPanes

@Composable
internal fun useHistoryTwoPanes(): Boolean {
    val density = LocalDensity.current
    val width = LocalWindowInfo.current.containerSize.width / density.density
    return historyUsesTwoPanes(width, density.fontScale)
}

/** Stable list width, one scroll per pane, and the same selection across rotation. */
@Composable
internal fun HistoryWorkspace(
    selectedId: String?,
    listContent: @Composable () -> Unit,
    detailContent: @Composable (String) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (historyUsesTwoPanes(maxWidth.value, fontScale)) {
            val listWidth = (maxWidth * 0.38f).coerceIn(340.dp, if (fontScale > 1.3f) 460.dp else 420.dp)
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(listWidth).fillMaxHeight()) { listContent() }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (selectedId == null) {
                        Column(
                            Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, Modifier.size(32.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Select a transaction", style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        key(selectedId) { detailContent(selectedId) }
                    }
                }
            }
        } else if (selectedId != null) {
            key(selectedId) { detailContent(selectedId) }
        } else {
            listContent()
        }
    }
}
