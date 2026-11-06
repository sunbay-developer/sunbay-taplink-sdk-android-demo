package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.model.Product

/** Product catalog that adapts to its pane width, including split-screen windows. */
@Composable
fun ProductGrid(
    products: List<Product>,
    onProductClick: (Product) -> Unit,
    onAddProductClick: () -> Unit,
    modifier: Modifier = Modifier,
    quantities: Map<String, Int> = emptyMap()
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
//        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
//            PosSectionHeading("Product library", "${products.size} products · Tap to add to order",
//                Modifier.padding(bottom = 8.dp))
//        }
        items(items = products, key = { product -> product.id }) { product ->
            ProductCard(product = product, onClick = { onProductClick(product) },
                quantity = quantities[product.id] ?: 0)
        }
        // Add product button as last item
        item { AddProductCard(onClick = onAddProductClick) }
    }
}
