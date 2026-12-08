package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.DemoTerminal
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import java.util.Locale

data class ConnectedModeTerminal(
    val sn: String,
    val availability: String? = null,
    val state: String? = null,
    val isSelected: Boolean = false
)

data class ConnectedModeGroup(
    val modeKey: String,
    val label: String,
    val terminals: List<ConnectedModeTerminal>
)

internal fun normalizeConnectionModeKey(rawMode: String): String =
    when (rawMode.trim().uppercase(Locale.ROOT)) {
        "CABLE", "USB" -> "USB"
        "LAN" -> "LAN"
        "APP_TO_APP", "APP-TO-APP" -> "APP_TO_APP"
        "ON_DEVICE", "ON-DEVICE" -> "ON_DEVICE"
        "CROSS_DEVICE", "CROSS-DEVICE" -> "CROSS_DEVICE"
        "SUB_SCREEN", "SUB-SCREEN" -> "SUB_SCREEN"
        "CLOUD" -> "CLOUD"
        else -> rawMode.trim().uppercase(Locale.ROOT).ifEmpty { "UNKNOWN" }
    }

internal fun formatConnectionModeLabel(modeKey: String): String = when (normalizeConnectionModeKey(modeKey)) {
    "LAN" -> "LAN"
    "USB" -> "USB"
    "APP_TO_APP" -> "App-to-App"
    "ON_DEVICE" -> "On-Device"
    "CROSS_DEVICE" -> "Cross-Device"
    "SUB_SCREEN" -> "Sub-Screen"
    "CLOUD" -> "Cloud"
    else -> modeKey.lowercase(Locale.ROOT)
        .replace('_', ' ')
        .replaceFirstChar { it.titlecase(Locale.ROOT) }
}

internal fun buildConnectedModeGroups(
    connectionState: ConnectionState,
    terminals: List<DemoTerminal>,
    selectedSn: String? = null
): List<ConnectedModeGroup> {
    if (connectionState is ConnectionState.Connected && connectionState.mode == ConnectionMode.CLOUD) {
        val cloudSn = connectionState.deviceId.takeIf {
            it.isNotBlank() && !it.equals("unknown", ignoreCase = true)
        }
        return listOf(
            ConnectedModeGroup(
                modeKey = "CLOUD",
                label = "Cloud",
                terminals = listOfNotNull(cloudSn?.let { ConnectedModeTerminal(sn = it, isSelected = true) })
            )
        )
    }

    if (terminals.isNotEmpty()) {
        val grouped = linkedMapOf<String, MutableList<ConnectedModeTerminal>>()
        for (terminal in terminals) {
            val fallbackMode = (connectionState as? ConnectionState.Connected)?.mode?.name
            val modeKeys = terminal.modes
                .map(::normalizeConnectionModeKey)
                .ifEmpty { listOfNotNull(fallbackMode?.let(::normalizeConnectionModeKey)) }
                .distinct()
            val item = ConnectedModeTerminal(
                sn = terminal.terminalSn,
                availability = terminal.availability,
                state = terminal.state,
                isSelected = terminal.terminalSn == selectedSn
            )
            for (key in modeKeys) {
                val bucket = grouped.getOrPut(key) { mutableListOf() }
                if (bucket.none { it.sn == item.sn }) {
                    bucket.add(item)
                }
            }
        }
        if (grouped.isNotEmpty()) {
            return grouped.entries.map { (key, items) ->
                ConnectedModeGroup(
                    modeKey = key,
                    label = formatConnectionModeLabel(key),
                    terminals = items
                )
            }
        }
    }

    if (connectionState is ConnectionState.Connected) {
        val modeKey = normalizeConnectionModeKey(connectionState.mode.name)
        val fallbackSn = connectionState.deviceId
            .takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: connectionState.lanEndpoint?.let { "${it.ip}:${it.port}" }
        return listOf(
            ConnectedModeGroup(
                modeKey = modeKey,
                label = formatConnectionModeLabel(modeKey),
                terminals = listOfNotNull(fallbackSn?.let { ConnectedModeTerminal(sn = it, isSelected = true) })
            )
        )
    }

    return emptyList()
}

internal fun selectPrimaryModeGroup(
    modeGroups: List<ConnectedModeGroup>
): ConnectedModeGroup {
    require(modeGroups.isNotEmpty()) { "modeGroups must not be empty" }
    return modeGroups.firstOrNull { group -> group.terminals.any { it.isSelected } }
        ?: modeGroups.first()
}

internal fun formatModeGroupPillLabel(
    group: ConnectedModeGroup,
    extraModeCount: Int = 0,
    includeTerminalCount: Boolean = true
): String {
    val countSuffix = if (includeTerminalCount && group.terminals.size > 1) " · ${group.terminals.size}" else ""
    val extraSuffix = if (extraModeCount > 0) " +$extraModeCount" else ""
    return "${group.label}$countSuffix$extraSuffix"
}

internal fun estimateModePillWidthDp(
    label: String,
    compact: Boolean,
    fontScale: Float = 1f
): Float {
    val chromeDp = if (compact) 48f else 66f
    val charWidthDp = if (compact) 5.6f else 6.6f
    return (chromeDp + label.length * charWidthDp * fontScale).coerceAtLeast(48f)
}

internal fun shouldCollapseModeGroups(
    modeGroups: List<ConnectedModeGroup>,
    availableWidthDp: Float,
    compact: Boolean,
    fontScale: Float = 1f,
    hasTransientStatusPill: Boolean = false
): Boolean {
    if (modeGroups.size <= 1) return false
    if (!availableWidthDp.isFinite() || availableWidthDp <= 0f) return false
    val spacingDp = 4f * (modeGroups.size - 1 + if (hasTransientStatusPill) 1 else 0)
    val transientWidthDp = if (hasTransientStatusPill) {
        if (compact) 96f * fontScale else 116f * fontScale
    } else {
        0f
    }
    val totalPillsWidthDp = modeGroups.sumOf { group ->
        estimateModePillWidthDp(
            label = formatModeGroupPillLabel(group),
            compact = compact,
            fontScale = fontScale
        ).toDouble()
    }.toFloat() + spacingDp + transientWidthDp
    return totalPillsWidthDp > availableWidthDp
}

/**
 * ConnectionStatusIndicator - POS-style pill badge(s) showing connection status.
 *
 * Renders on a single horizontal line so the header never wraps into multiple rows.
 * When multiple modes are connected and available width cannot fit all pills side-by-side,
 * collapses them into a single summary pill whose dropdown lists all connected modes and SNs.
 */
@Composable
fun ConnectionStatusIndicator(
    connectionState: ConnectionState,
    modifier: Modifier = Modifier,
    connectedTerminals: List<DemoTerminal> = emptyList(),
    selectedTerminalSn: String? = null,
    busyTerminalSns: Set<String> = emptySet(),
    onSelectTerminal: ((String) -> Unit)? = null,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    compact: Boolean = false
) {
    val modeGroups = remember(connectionState, connectedTerminals, selectedTerminalSn) {
        buildConnectedModeGroups(connectionState, connectedTerminals, selectedTerminalSn)
    }
    var expandedModeKey by remember { mutableStateOf<String?>(null) }
    val fontScale = LocalDensity.current.fontScale
    val boxAlignment = when (horizontalAlignment) {
        Alignment.End -> Alignment.CenterEnd
        Alignment.CenterHorizontally -> Alignment.Center
        else -> Alignment.CenterStart
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = boxAlignment
    ) {
        if (modeGroups.isEmpty()) {
            SingleStatusPill(
                connectionState = connectionState,
                compact = compact
            )
            return@BoxWithConstraints
        }

        val hasTransientStatus =
            connectionState is ConnectionState.Connecting || connectionState is ConnectionState.Error
        val availableWidthDp = maxWidth.value
        val collapseMultiModes = shouldCollapseModeGroups(
            modeGroups = modeGroups,
            availableWidthDp = availableWidthDp,
            compact = compact,
            fontScale = fontScale,
            hasTransientStatusPill = hasTransientStatus
        )

        val renderedPillCount = (if (collapseMultiModes) 1 else modeGroups.size) +
            if (hasTransientStatus) 1 else 0
        val rowModifier = if (renderedPillCount > 1) {
            Modifier.horizontalScroll(rememberScrollState())
        } else {
            Modifier
        }

        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp, horizontalAlignment),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (collapseMultiModes) {
                ConnectedMultiModePill(
                    modeGroups = modeGroups,
                    busyTerminalSns = busyTerminalSns,
                    expanded = expandedModeKey == "__ALL__",
                    onToggleExpand = {
                        expandedModeKey = if (expandedModeKey == "__ALL__") null else "__ALL__"
                    },
                    onDismiss = {
                        if (expandedModeKey == "__ALL__") expandedModeKey = null
                    },
                    onSelectTerminal = onSelectTerminal,
                    compact = compact
                )
            } else {
                modeGroups.forEach { group ->
                    ConnectedModePill(
                        group = group,
                        busyTerminalSns = busyTerminalSns,
                        expanded = expandedModeKey == group.modeKey,
                        onToggleExpand = {
                            expandedModeKey = if (expandedModeKey == group.modeKey) null else group.modeKey
                        },
                        onDismiss = {
                            if (expandedModeKey == group.modeKey) expandedModeKey = null
                        },
                        onSelectTerminal = onSelectTerminal,
                        compact = compact
                    )
                }
            }
            if (hasTransientStatus) {
                Box(
                    modifier = Modifier.defaultMinSize(minHeight = if (compact) 32.dp else 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SingleStatusPill(
                        connectionState = connectionState,
                        compact = compact
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectedModePill(
    group: ConnectedModeGroup,
    busyTerminalSns: Set<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit,
    onSelectTerminal: ((String) -> Unit)?,
    compact: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = colors.tertiary
    val backgroundColor = colors.tertiaryContainer.copy(alpha = 0.6f)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "modeExpandChevron"
    )
    val pillLabel = formatModeGroupPillLabel(group)
    val a11yLabel = "${group.label} connected, ${group.terminals.size} terminal" +
        if (group.terminals.size == 1) "" else "s"
    val iconSize = if (compact) 14.dp else 16.dp

    Box {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = if (compact) 32.dp else 48.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Show connected SNs for ${group.label}",
                    onClick = onToggleExpand
                )
                .semantics { contentDescription = a11yLabel },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = backgroundColor,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 12.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                ) {
                    Icon(
                        imageVector = getModeIcon(group.modeKey),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(iconSize)
                    )
                    Text(
                        text = pillLabel,
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier
                            .size(iconSize)
                            .rotate(chevronRotation)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
        ) {
            ModeGroupDropdownSection(
                group = group,
                busyTerminalSns = busyTerminalSns,
                onDismiss = onDismiss,
                onSelectTerminal = onSelectTerminal
            )
        }
    }
}

@Composable
private fun ConnectedMultiModePill(
    modeGroups: List<ConnectedModeGroup>,
    busyTerminalSns: Set<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit,
    onSelectTerminal: ((String) -> Unit)?,
    compact: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = colors.tertiary
    val backgroundColor = colors.tertiaryContainer.copy(alpha = 0.6f)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "multiModeExpandChevron"
    )
    val primaryGroup = selectPrimaryModeGroup(modeGroups)
    val extraModeCount = (modeGroups.size - 1).coerceAtLeast(0)
    val pillLabel = formatModeGroupPillLabel(
        group = primaryGroup,
        extraModeCount = extraModeCount,
        includeTerminalCount = !compact
    )
    val totalTerminals = modeGroups.flatMap { it.terminals }.map { it.sn }.distinct().size
    val a11yLabel = "${modeGroups.joinToString { it.label }} connected, $totalTerminals terminal" +
        if (totalTerminals == 1) "" else "s"
    val iconSize = if (compact) 14.dp else 16.dp

    Box {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = if (compact) 32.dp else 48.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Show connected modes and SNs",
                    onClick = onToggleExpand
                )
                .semantics { contentDescription = a11yLabel },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = backgroundColor,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 12.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                ) {
                    Icon(
                        imageVector = getModeIcon(primaryGroup.modeKey),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(iconSize)
                    )
                    Text(
                        text = pillLabel,
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier
                            .size(iconSize)
                            .rotate(chevronRotation)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
        ) {
            modeGroups.forEachIndexed { index, group ->
                if (index > 0) {
                    HorizontalDivider(color = colors.outlineVariant)
                }
                ModeGroupDropdownSection(
                    group = group,
                    busyTerminalSns = busyTerminalSns,
                    onDismiss = onDismiss,
                    onSelectTerminal = onSelectTerminal
                )
            }
        }
    }
}

@Composable
private fun ModeGroupDropdownSection(
    group: ConnectedModeGroup,
    busyTerminalSns: Set<String>,
    onDismiss: () -> Unit,
    onSelectTerminal: ((String) -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = "${group.label} · Connected SNs",
        style = MaterialTheme.typography.labelMedium,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
    HorizontalDivider(color = colors.outlineVariant)
    if (group.terminals.isEmpty()) {
        DropdownMenuItem(
            text = {
                Text(
                    text = "Connected (SN unavailable)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            onClick = onDismiss
        )
    } else {
        group.terminals.forEach { terminal ->
            val isLocalBusy = terminal.sn in busyTerminalSns
            val statusText = if (isLocalBusy) {
                "Busy (In Progress)"
            } else {
                terminal.availability
                    ?.takeIf { it.isNotBlank() && !it.equals("UNKNOWN", ignoreCase = true) }
                    ?.let(::formatStatusText)
                    ?: terminal.state
                        ?.takeIf { it.isNotBlank() && !it.equals("UNKNOWN", ignoreCase = true) }
                        ?.let(::formatStatusText)
            }
            val warningColor = if (colors.surface.luminance() > 0.5f) Color(0xFF805008) else Color(0xFFEFC078)
            val statusColor = when {
                isLocalBusy -> warningColor
                terminal.availability?.uppercase(Locale.ROOT) == "READY" -> colors.tertiary
                terminal.availability?.uppercase(Locale.ROOT) in setOf("BUSY", "RECOVERING", "NOT_READY") -> warningColor
                else -> colors.onSurfaceVariant
            }
            DropdownMenuItem(
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = terminal.sn,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        if (statusText != null) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                    }
                },
                trailingIcon = if (terminal.isSelected && onSelectTerminal != null) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected terminal",
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else null,
                onClick = {
                    onSelectTerminal?.invoke(terminal.sn)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun SingleStatusPill(
    connectionState: ConnectionState,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val config = getStatusConfig(connectionState)

    val isConnecting = connectionState is ConnectionState.Connecting
    // Animate only while a connection is being established; idle states do no animation work.
    var rotation = 0f
    var pulseAlpha = 1f
    if (isConnecting) {
        val transition = rememberInfiniteTransition(label = "connection")
        val animatedRotation by transition.animateFloat(0f, 360f,
            infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "rotation")
        val animatedAlpha by transition.animateFloat(1f, .3f,
            infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")
        rotation = animatedRotation
        pulseAlpha = animatedAlpha
    }
    val iconSize = if (compact) 14.dp else 16.dp

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = config.backgroundColor,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 12.dp,
                vertical = if (compact) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
        ) {
            Icon(
                imageVector = config.icon,
                contentDescription = null,
                tint = config.contentColor,
                modifier = Modifier
                    .size(iconSize)
                    .then(if (isConnecting) Modifier.rotate(rotation) else Modifier)
            )

            Text(
                text = config.label,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = config.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (isConnecting) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(pulseAlpha)
                        .background(config.contentColor, CircleShape)
                )
            }
        }
    }
}

private fun getModeIcon(modeKey: String): ImageVector = when (normalizeConnectionModeKey(modeKey)) {
    "LAN" -> Icons.Default.Wifi
    "USB", "CROSS_DEVICE" -> Icons.Default.Cable
    "APP_TO_APP", "ON_DEVICE" -> Icons.Default.PhoneAndroid
    "CLOUD" -> Icons.Default.Cloud
    "SUB_SCREEN" -> Icons.Default.Print
    else -> Icons.Default.CheckCircle
}

private fun formatStatusText(value: String): String = value
    .lowercase(Locale.ROOT)
    .replace('_', ' ')
    .replaceFirstChar { it.titlecase(Locale.ROOT) }

/**
 * Configuration holder for connection status visual properties.
 */
private data class ConnectionStatusConfig(
    val icon: ImageVector,
    val label: String,
    val contentColor: Color,
    val backgroundColor: Color
)

/**
 * Returns visual configuration for a given ConnectionState.
 */
@Composable
private fun getStatusConfig(connectionState: ConnectionState): ConnectionStatusConfig {
    return when (connectionState) {
        is ConnectionState.Disconnected -> ConnectionStatusConfig(
            icon = Icons.Default.LinkOff,
            label = "Disconnected",
            contentColor = MaterialTheme.colorScheme.error,
            backgroundColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        )
        is ConnectionState.Connecting -> ConnectionStatusConfig(
            icon = Icons.Default.Sync,
            label = "Connecting",
            contentColor = MaterialTheme.colorScheme.primary,
            backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        )
        is ConnectionState.Connected -> ConnectionStatusConfig(
            icon = Icons.Default.CheckCircle,
            label = formatConnectionModeLabel(connectionState.mode.name),
            contentColor = MaterialTheme.colorScheme.tertiary,
            backgroundColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
        )
        is ConnectionState.Error -> ConnectionStatusConfig(
            icon = Icons.Default.Error,
            label = "Error",
            contentColor = MaterialTheme.colorScheme.error,
            backgroundColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        )
    }
}

// Preview functions
@Preview(showBackground = true)
@Composable
fun ConnectionStatusIndicatorDisconnectedPreview() {
    TaplinkTheme {
        ConnectionStatusIndicator(
            connectionState = ConnectionState.Disconnected,
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ConnectionStatusIndicatorConnectingPreview() {
    TaplinkTheme {
        ConnectionStatusIndicator(
            connectionState = ConnectionState.Connecting,
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ConnectionStatusIndicatorConnectedPreview() {
    TaplinkTheme {
        ConnectionStatusIndicator(
            connectionState = ConnectionState.Connected(
                mode = ConnectionMode.APP_TO_APP,
                deviceId = "DEVICE123",
                version = "1.0.0"
            ),
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ConnectionStatusIndicatorMultiModePreview() {
    TaplinkTheme {
        ConnectionStatusIndicator(
            connectionState = ConnectionState.Connected(
                mode = ConnectionMode.LAN,
                deviceId = "SN-LAN-01",
                version = "1.0.0"
            ),
            connectedTerminals = listOf(
                DemoTerminal("SN-LAN-01", "CONNECTED", "READY", listOf("LAN"), "ONLINE"),
                DemoTerminal("SN-LAN-02", "CONNECTED", "BUSY", listOf("LAN"), "ONLINE"),
                DemoTerminal("SN-USB-01", "CONNECTED", "READY", listOf("USB"), "ONLINE")
            ),
            selectedTerminalSn = "SN-LAN-01",
            onSelectTerminal = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ConnectionStatusIndicatorErrorPreview() {
    TaplinkTheme {
        ConnectionStatusIndicator(
            connectionState = ConnectionState.Error(
                code = "TIMEOUT",
                message = "Connection timeout"
            ),
            modifier = Modifier.padding(8.dp)
        )
    }
}
