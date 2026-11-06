package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.sunmi.tapro.taplink.demo.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Shared, restrained press feedback. Compose respects the system animator duration scale. */
@Composable
internal fun Modifier.posPressFeedback(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, tween(130), label = "posPress")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Reuses the project's original TapLink POS artwork from ic_launcher-playstore.png. */
@Composable
internal fun TaplinkMark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.taplink_logo),
        contentDescription = "TapLink POS",
        modifier = modifier.size(40.dp).clip(MaterialTheme.shapes.small)
    )
}

@Composable
internal fun PosSectionHeading(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
