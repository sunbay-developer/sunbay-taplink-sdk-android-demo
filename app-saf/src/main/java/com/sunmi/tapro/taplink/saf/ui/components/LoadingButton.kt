package com.sunmi.tapro.taplink.saf.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.saf.ui.utils.rememberDebouncedClick

/**
 * Standard full-width action button for SAF operations.
 *
 * Loading is represented by one compact progress indicator and an action-specific label. The
 * content transition keeps every operation visually consistent while the fixed button width
 * prevents layout shifts.
 */
@Composable
fun LoadingButton(
    text: String,
    loadingText: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    idleIcon: ImageVector? = null,
) {
    val content: @Composable () -> Unit = {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                fadeIn(animationSpec = tween(150)) togetherWith
                    fadeOut(animationSpec = tween(100))
            },
            label = "SAF operation loading state",
        ) { loading ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else if (idleIcon != null) {
                    Icon(
                        imageVector = idleIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(if (loading) loadingText else text)
            }
        }
    }

    if (outlined) {
        OutlinedButton(
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            onClick = rememberDebouncedClick(onClick = onClick),
            modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
            enabled = enabled && !isLoading,
            content = { content() },
        )
    } else {
        Button(
            onClick = rememberDebouncedClick(onClick = onClick),
            modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
            enabled = enabled && !isLoading,
            content = { content() },
        )
    }
}
