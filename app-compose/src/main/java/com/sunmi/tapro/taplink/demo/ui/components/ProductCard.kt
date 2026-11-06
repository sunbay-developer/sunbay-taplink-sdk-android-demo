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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.Product
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.util.AmountFormatter

@Composable
fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    quantity: Int = 0,
) {
    PosProductTile(
        name = product.name,
        price = AmountFormatter.format(product.price),
        quantity = quantity,
        quantityDescription = "$quantity in order",
        onClick = rememberDebouncedClick(onClick = onClick),
        modifier = modifier,
    )
}

/** Shared catalog hierarchy: name, amount, then selection/action feedback. */
@Composable
internal fun PosProductTile(
    name: String,
    price: String,
    quantity: Int,
    quantityDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().posPressFeedback(interaction)
            .semantics { stateDescription = quantityDescription },
        colors = CardDefaults.cardColors(containerColor = if (quantity > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, if (quantity > 0) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(name, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(price, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold)
                if (quantity > 0) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.small) {
                        Text(quantity.toString(), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary)
                    }
                } else {
                    Icon(Icons.Default.Add, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.brandEmphasis)
                }
            }
        }
    }
}
