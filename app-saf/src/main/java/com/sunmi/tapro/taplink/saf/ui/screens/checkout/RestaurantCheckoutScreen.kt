package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCategory
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuItem
import com.sunmi.tapro.taplink.saf.ui.utils.ScreenSize
import com.sunmi.tapro.taplink.saf.ui.utils.rememberScreenConfig
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantCheckoutScreen(
    viewModel: RestaurantCheckoutViewModel,
    onReviewCheck: () -> Unit,
    onOpenRecentChecks: () -> Unit,
    onOpenSafQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUsbDevices: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val screenConfig = rememberScreenConfig()
    val onIntent = viewModel::handleIntent
    var showCart by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onIntent(RestaurantCheckoutIntent.RefreshTerminalState)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Icon(
                                Icons.Default.Restaurant,
                                contentDescription = null,
                                modifier = Modifier.padding(8.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Column {
                            Text("Sunbay Bistro", fontWeight = FontWeight.Bold)
                            CheckoutStatusStrip(
                                connectionState = state.connectionState,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenUsbDevices) {
                        Icon(Icons.Default.Usb, contentDescription = "USB devices")
                    }
                    IconButton(onClick = onOpenRecentChecks) {
                        Icon(Icons.Default.History, contentDescription = "Recent checks")
                    }
                    IconButton(onClick = onOpenSafQueue) {
                        SafStatusIcon(
                            saleMode = state.saleMode,
                            terminalOfflineModeEnabled = state.terminalOfflineModeEnabled,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        bottomBar = {
            if (!screenConfig.isLandscape) {
                MobileCartBar(
                    itemCount = state.quantities.values.sum(),
                    subtotalCents = state.subtotalCents,
                    enabled = state.subtotalCents > 0,
                    onOpenCart = { showCart = true },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) { padding ->
        if (screenConfig.isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                OrderWorkspace(
                    state = state,
                    onIntent = onIntent,
                    columns = if (screenConfig.widthSize == ScreenSize.Expanded) 3 else 2,
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                )
                CartPanel(
                    state = state,
                    onIntent = onIntent,
                    onReviewCheck = onReviewCheck,
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight(),
                )
            }
        } else {
            OrderWorkspace(
                state = state,
                onIntent = onIntent,
                columns = 2,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        }
    }

    if (showCart) {
        ModalBottomSheet(
            onDismissRequest = { showCart = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            CartContent(
                state = state,
                onIntent = onIntent,
                onReviewCheck = {
                    showCart = false
                    onReviewCheck()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun OrderWorkspace(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    columns: Int,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 14.dp),
    ) {
        Row(
            modifier = Modifier.padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = {
                    onIntent(RestaurantCheckoutIntent.SetSearchQuery(it))
                },
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                placeholder = { Text("Search menu") },
                singleLine = true,
            )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        "Current check",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        RestaurantAmount.formatCents(state.subtotalCents),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RestaurantMenuCategory.entries) { category ->
                FilterChip(
                    selected = state.selectedCategory == category,
                    onClick = {
                        onIntent(RestaurantCheckoutIntent.SetCategory(category))
                    },
                    leadingIcon = if (category == RestaurantMenuCategory.FAVORITES) {
                        {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    label = { Text(category.displayName) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (state.visibleMenuItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("No menu items found", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Try another category or search term.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.visibleMenuItems, key = { it.id }) { menuItem ->
                    MenuProductCard(
                        item = menuItem,
                        quantity = state.quantities[menuItem.id] ?: 0,
                        onAdd = {
                            onIntent(
                                RestaurantCheckoutIntent.ChangeQuantity(menuItem.id, 1)
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuProductCard(
    item: RestaurantMenuItem,
    quantity: Int,
    onAdd: () -> Unit,
) {
    Card(
        onClick = onAdd,
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(menuAccent(item.category)),
            ) {
                Icon(
                    imageVector = menuIcon(item.category),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp),
                    tint = Color.White,
                )
                if (quantity > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            "$quantity in check",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        RestaurantAmount.formatCents(item.priceCents),
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add ${item.name}",
                            modifier = Modifier.padding(5.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartPanel(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onReviewCheck: () -> Unit,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier.padding(10.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        CartContent(
            state = state,
            onIntent = onIntent,
            onReviewCheck = onReviewCheck,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun CartContent(
    state: RestaurantCheckoutState,
    onIntent: (RestaurantCheckoutIntent) -> Unit,
    onReviewCheck: () -> Unit,
    modifier: Modifier,
) {
    val selectedItems = state.menuItems.filter { (state.quantities[it.id] ?: 0) > 0 }
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.ShoppingCart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Current Check",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${state.quantities.values.sum()} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        if (selectedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                    Text("Your check is empty", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Add an item from the menu.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(selectedItems, key = { it.id }) { item ->
                    CartLineItem(
                        item = item,
                        quantity = state.quantities[item.id] ?: 0,
                        onDecrease = {
                            onIntent(RestaurantCheckoutIntent.ChangeQuantity(item.id, -1))
                        },
                        onIncrease = {
                            onIntent(RestaurantCheckoutIntent.ChangeQuantity(item.id, 1))
                        },
                        onDelete = {
                            onIntent(RestaurantCheckoutIntent.RemoveItem(item.id))
                        },
                    )
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Subtotal", modifier = Modifier.weight(1f))
            Text(
                RestaurantAmount.formatCents(state.subtotalCents),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            "Tax and tip are added during checkout.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onReviewCheck,
            enabled = selectedItems.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Review Check")
        }
    }
}

@Composable
private fun CartLineItem(
    item: RestaurantMenuItem,
    quantity: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onDelete: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.SemiBold)
                Text(
                    RestaurantAmount.formatCents(item.priceCents * quantity),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onDecrease, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease ${item.name}")
            }
            Text(quantity.toString(), fontWeight = FontWeight.Bold)
            IconButton(onClick = onIncrease, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Increase ${item.name}")
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Remove ${item.name}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun MobileCartBar(
    itemCount: Int,
    subtotalCents: Long,
    enabled: Boolean,
    onOpenCart: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$itemCount item(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    RestaurantAmount.formatCents(subtotalCents),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(onClick = onOpenCart, enabled = enabled) {
                Icon(Icons.Default.ShoppingCart, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("View Cart")
            }
        }
    }
}

private fun menuAccent(category: RestaurantMenuCategory): Color = when (category) {
    RestaurantMenuCategory.ENTREES -> Color(0xFFB85C38)
    RestaurantMenuCategory.SIDES -> Color(0xFF648B52)
    RestaurantMenuCategory.DRINKS -> Color(0xFF3E7C8F)
    else -> Color(0xFF76558F)
}

private fun menuIcon(category: RestaurantMenuCategory): ImageVector = when (category) {
    RestaurantMenuCategory.DRINKS -> Icons.Default.Restaurant
    else -> Icons.Default.Restaurant
}
