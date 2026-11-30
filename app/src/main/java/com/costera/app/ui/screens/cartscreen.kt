package com.costera.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.costera.app.domain.CartItem
import com.costera.app.domain.CartResult
import com.costera.app.model.Product
import com.costera.app.ui.components.CosteraEmptyState
import com.costera.app.ui.components.CosteraPrimaryButton
import com.costera.app.ui.components.CosteraSectionHeader

@Composable
fun CartScreen(
    cart: List<CartItem>,
    offers: List<Product>,
    results: List<CartResult>,
    onQuantityChange: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onSearch: () -> Unit,
    onCompareBasket: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Your basket", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        if (cart.isEmpty()) {
            CosteraEmptyState(
                title = "Your basket is empty",
                detail = "Search the catalog and add an available offer to start comparing.",
                icon = Icons.Default.Add
            )
            CosteraPrimaryButton(onClick = onSearch, modifier = Modifier.fillMaxWidth()) { Text("Find products") }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                item(key = "basket-items-heading") {
                    CosteraSectionHeader("Basket items")
                }
                items(cart, key = { it.productId }) { item ->
                    val product = offers.firstOrNull { it.id == item.productId }
                    Card(
                        modifier = Modifier.fillMaxWidth().animateItem().animateContentSize(tween(180)),
                        shape = RoundedCornerShape(15.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        product?.name ?: "Product details unavailable",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        product?.let { "${it.quantity} ${it.unit} · ${currency(it.price)} at ${it.platform }" }
                                            ?: "Offer details unavailable",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onRemove(item.productId) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove item")
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { onQuantityChange(item.productId, item.quantity - 1) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                                }
                                AnimatedContent(targetState = item.quantity, label = "cartQuantity") { quantity ->
                                    Text(
                                        "Qty $quantity",
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onQuantityChange(item.productId, item.quantity + 1) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                                }
                            }
                        }
                    }
                }

                item(key = "platform-totals-heading") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CosteraSectionHeader("Platform totals", modifier = Modifier.weight(1f))
                        TextButton(onClick = onCompareBasket) { Text("Full comparison") }
                    }
                }
                if (results.isEmpty()) {
                    item(key = "platform-totals-empty") {
                        CosteraEmptyState(
                            "No offer totals yet",
                            "Available item offers are needed to compare the basket."
                        )
                    }
                } else {
                    items(results, key = { "total:${it.platform}" }) { result ->
                        CartTotalCard(result)
                    }
                }
                item(key = "basket-fee-note") {
                    Text(
                        "Totals use listed offers. Delivery, coupons and platform fees are not available in the current catalog.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            CosteraPrimaryButton(onClick = onCompareBasket, modifier = Modifier.fillMaxWidth()) {
                Text("Compare basket")
            }
        }
    }
}

@Composable
private fun CartTotalCard(result: CartResult) {
    Card(
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (result.isComplete) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(result.platform, fontWeight = FontWeight.SemiBold)
                Text(
                    if (result.isComplete) "All basket items available · listed subtotal"
                    else "Missing ${result.missingProductIds.size} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedContent(targetState = currency(result.subtotal), label = "basketSubtotal") { subtotal ->
                Text(subtotal, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
