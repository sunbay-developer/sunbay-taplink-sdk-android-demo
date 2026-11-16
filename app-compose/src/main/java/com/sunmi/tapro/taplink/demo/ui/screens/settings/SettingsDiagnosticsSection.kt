package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.theme.brandSurface
import com.sunmi.tapro.taplink.sdk.TaplinkSDK

// ─── Diagnostics Section ──────────────────────────────────────────────────────

@Composable
internal fun CheckSectionContent() {
    val context = LocalContext.current
    // Version info is computed when this composable is first composed (i.e. when Diagnostics is expanded).
    val taproVersion = remember {
        try {
            val info = context.packageManager.getPackageInfo("com.sunmi.tapro", 0)
            info.versionName ?: "Unknown"
        } catch (_: Exception) {
            null
        }
    }

    val sdkVersion = remember {
        try {
            TaplinkSDK.getVersion().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    val hardwareVersion = remember {
        try {
            val info = context.packageManager.getPackageInfo("com.sunmi.pay.hardware_v3", 0)
            info.versionName ?: "Unknown"
        } catch (_: Exception) {
            null
        }
    }

    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Surface(color = colors.brandSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = colors.brandEmphasis,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Runtime environment",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.brandEmphasis
                    )
                }
            }

            VersionInfoRow(
                icon = Icons.Default.PhoneAndroid,
                label = "Tapro App",
                subtitle = "com.sunmi.tapro",
                version = taproVersion ?: "Not installed",
                isAvailable = taproVersion != null
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = colors.outlineVariant
            )
            VersionInfoRow(
                icon = Icons.Default.Tune,
                label = "Taplink SDK",
                version = sdkVersion ?: "Unknown",
                isAvailable = sdkVersion != null
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = colors.outlineVariant
            )
            VersionInfoRow(
                icon = Icons.Default.Settings,
                label = "Hardware Service",
                subtitle = "com.sunmi.pay.hardware_v3",
                version = hardwareVersion ?: "Not installed",
                isAvailable = hardwareVersion != null
            )
        }
    }
}

@Composable
private fun VersionInfoRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    version: String,
    isAvailable: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (isAvailable) colors.tertiary else colors.error
    val containerColor = if (isAvailable) colors.tertiaryContainer else colors.errorContainer

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        val stacked = maxWidth / LocalDensity.current.fontScale < 280.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(containerColor, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                if (stacked) {
                    Text(
                        text = version,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Medium,
                        color = tint
                    )
                }
            }
            if (!stacked) {
                Text(
                    text = version,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Medium,
                    color = tint
                )
            }
        }
    }
}

@Composable
fun TestResultCard(
    result: String,
    isSuccess: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accentColor = if (isSuccess) colors.tertiary else colors.error
    val iconBg = if (isSuccess) colors.tertiaryContainer else colors.errorContainer
    val icon = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Error

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .matchParentSize()
                    .background(accentColor, RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 5.dp)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(iconBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = result,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
