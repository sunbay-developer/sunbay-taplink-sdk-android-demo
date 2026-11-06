package com.sunmi.tapro.taplink.saf.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.saf.model.RestaurantPaymentStatus

/** Pending/offline outcomes remain visually distinct from approved payments. */
@Composable
internal fun safPendingColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFEFC078) else Color(0xFF805008)

@Composable
internal fun safStatusColor(status: RestaurantPaymentStatus): Color = when (status) {
    RestaurantPaymentStatus.APPROVED -> MaterialTheme.colorScheme.tertiary
    RestaurantPaymentStatus.DECLINED,
    RestaurantPaymentStatus.CANCELLED,
    RestaurantPaymentStatus.VOIDED -> MaterialTheme.colorScheme.error
    RestaurantPaymentStatus.LOCALLY_ACCEPTED,
    RestaurantPaymentStatus.PROCESSING,
    RestaurantPaymentStatus.NEEDS_REVIEW -> safPendingColor()
    RestaurantPaymentStatus.READY -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
internal fun safWindowSize(): DpSize {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
}

@Composable
internal fun useSafSplitLayout(): Boolean {
    val minWidth = if (LocalDensity.current.fontScale > 1.3f) 1000.dp else 840.dp
    return safWindowSize().width >= minWidth
}

@Composable
internal fun SafPanel(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Icon(icon, null, Modifier.padding(10.dp).size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

/** Keep long page titles on one line at the narrowest large-text configuration. */
@Composable
internal fun SafPageTitle(title: String) {
    val compactTitle = safWindowSize().width < 360.dp && LocalDensity.current.fontScale > 1.3f
    Text(
        title,
        style = if (compactTitle) {
            MaterialTheme.typography.titleMedium
        } else {
            MaterialTheme.typography.titleLarge
        },
    )
}
