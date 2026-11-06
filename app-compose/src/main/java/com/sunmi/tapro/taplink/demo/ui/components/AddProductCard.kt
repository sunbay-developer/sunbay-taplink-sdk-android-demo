package com.sunmi.tapro.taplink.demo.ui.components

import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick

/**
 * AddProductCard - Special card for adding new products
 * 
 * Matches ProductCard style but displays a large plus icon
 * to indicate the ability to add new products to the catalog.
 * 
 * @param onClick Callback when card is clicked
 * @param modifier Optional modifier
 */
@Composable
fun AddProductCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = rememberDebouncedClick(onClick = onClick),
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().posPressFeedback(interaction),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.brandEmphasis)
            Text("Add product", style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
