package com.costera.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.costera.app.data.FirestoreProduct
import com.costera.app.data.FoodProductLookup
import com.costera.app.model.DeliveryArea
import com.costera.app.model.RetailerOffer
import com.costera.app.domain.RetailerOfferRanking
import com.costera.app.ui.theme.CostEraTheme
import com.costera.app.ui.components.CosteraLogo
import com.costera.app.ui.components.CosteraPrimaryButton
import com.costera.app.ui.components.CosteraSectionHeader
import com.costera.app.ui.components.DeliveryAreaPicker
import com.costera.app.ui.components.RemoteProductImage

private data class ShopCategory(
    val name: String,
    val terms: List<String>
)

private data class HomeImageCandidate(
    val name: String,
    val category: String,
    val imageUrl: String
)

@Composable
fun HomeScreen(
    recentQueries: List<String>,
    recentlyViewed: List<FirestoreProduct>,
    catalogProducts: List<FirestoreProduct>,
    recentRetailerOffers: List<RetailerOffer>,
    scannedProduct: FoodProductLookup?,
    cartItemCount: Int,
    deliveryArea: DeliveryArea?,
    deliveryLocationLoading: Boolean,
    onDeliveryAreaSelected: (DeliveryArea) -> Unit,
    onSearch: (String?) -> Unit,
    onOpenCatalogue: (String?) -> Unit,
    onScan: () -> Unit,
    onCart: () -> Unit,
    onAnalysis: () -> Unit,
    onProductSelected: (FirestoreProduct) -> Unit,
    onOfferSelected: (RetailerOffer) -> Unit,
    onSettings: () -> Unit
) {
    CostEraTheme(darkTheme = true) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            HomeContent(
                recentQueries, recentlyViewed, catalogProducts, recentRetailerOffers, scannedProduct,
                cartItemCount, deliveryArea, deliveryLocationLoading, onDeliveryAreaSelected, onSearch,
                onOpenCatalogue, onScan, onCart, onAnalysis, onProductSelected, onOfferSelected, onSettings
            )
        }
    }
}

@Composable
private fun HomeContent(
    recentQueries: List<String>,
    recentlyViewed: List<FirestoreProduct>,
    catalogProducts: List<FirestoreProduct>,
    recentRetailerOffers: List<RetailerOffer>,
    scannedProduct: FoodProductLookup?,
    cartItemCount: Int,
    deliveryArea: DeliveryArea?,
    deliveryLocationLoading: Boolean,
    onDeliveryAreaSelected: (DeliveryArea) -> Unit,
    onSearch: (String?) -> Unit,
    onOpenCatalogue: (String?) -> Unit,
    onScan: () -> Unit,
    onCart: () -> Unit,
    onAnalysis: () -> Unit,
    onProductSelected: (FirestoreProduct) -> Unit,
    onOfferSelected: (RetailerOffer) -> Unit,
    onSettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val border by animateColorAsState(
        if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        tween(150),
        label = "homeSearchBorder"
    )
    val categories = listOf(
        ShopCategory("Dairy", listOf("dairy", "milk", "curd", "cheese")),
        ShopCategory("Snacks", listOf("snack", "chips", "biscuit")),
        ShopCategory("Staples", listOf("staple", "atta", "rice", "dal")),
        ShopCategory("Beverages", listOf("beverage", "drink", "juice", "water", "tea", "coffee")),
        ShopCategory("Personal care", listOf("personal care", "shampoo", "soap", "toothpaste")),
        ShopCategory("Household", listOf("household", "clean", "home"))
    )
    val realProducts = catalogProducts.filterNot(FirestoreProduct::isSampleData)
    val imageCandidates = buildList {
        (recentlyViewed + realProducts).distinctBy(FirestoreProduct::id).forEach { product ->
            product.imageUrl?.takeIf(String::isNotBlank)?.let {
                add(HomeImageCandidate(product.name, product.category, it))
            }
        }
        recentRetailerOffers.forEach { offer ->
            offer.imageUrl?.takeIf(String::isNotBlank)?.let {
                add(HomeImageCandidate(offer.identity.name, offer.identity.category.orEmpty(), it))
            }
        }
        scannedProduct?.imageFrontUrl?.takeIf(String::isNotBlank)?.let {
            add(
                HomeImageCandidate(
                    scannedProduct.productName ?: scannedProduct.genericName.orEmpty(),
                    scannedProduct.categories.orEmpty(),
                    it
                )
            )
        }
    }.distinctBy(HomeImageCandidate::imageUrl)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            CosteraLogo(Modifier.weight(0.85f), compact = true, showTagline = false)
            DeliveryAreaPicker(
                selectedArea = deliveryArea,
                onAreaSelected = onDeliveryAreaSelected,
                enabled = !deliveryLocationLoading,
                compact = true,
                modifier = Modifier.weight(1.15f)
            )
            IconButton(onClick = onSettings, modifier = Modifier.size(42.dp)) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "COMPARE MORE.\nSPEND LESS.",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                lineHeight = MaterialTheme.typography.displaySmall.lineHeight
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(26.dp),
                placeholder = { Text("Search milk, atta or your favourite brand", maxLines = 1) },
                leadingIcon = {
                    IconButton(
                        onClick = { onSearch(query.trim().takeIf(String::isNotBlank)) },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Open product search")
                    }
                },
                trailingIcon = {
                    IconButton(onClick = onScan) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan barcode")
                    }
                },
                interactionSource = interactionSource,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query.trim().takeIf(String::isNotBlank)) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = border,
                    unfocusedBorderColor = border,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }

        EditorialBanner(
            imageUrl = imageCandidates.firstOrNull()?.imageUrl,
            onClick = { onSearch(query.trim().takeIf(String::isNotBlank)) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Shop by category",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { onOpenCatalogue(null) }) { Text("View all") }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.take(4).forEach { category ->
                    val image = imageCandidates.firstOrNull { candidate ->
                        category.terms.any { term ->
                            candidate.category.contains(term, true) || candidate.name.contains(term, true)
                        }
                    }?.imageUrl
                    CategoryTile(category, image, Modifier.weight(1f)) { onOpenCatalogue(category.name) }
                }
            }
            if (realProducts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CosteraSectionHeader("From the catalogue", modifier = Modifier.weight(1f))
                    TextButton(onClick = { onOpenCatalogue(null) }) { Text("View all") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    realProducts.take(6).forEach { product ->
                        Surface(
                            onClick = { onProductSelected(product) },
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(Modifier.width(136.dp).padding(9.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                RemoteProductImage(
                                    product.imageUrl, product.name,
                                    Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(10.dp)),
                                    androidx.compose.ui.layout.ContentScale.Fit
                                )
                                Text(product.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(
                                    listOf(product.brand, if (product.quantity > 0) "${product.quantity} ${product.unit}" else null)
                                        .filterNotNull().filter(String::isNotBlank).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction("Scan & compare", "Identify a product", Icons.Default.QrCodeScanner, Modifier.weight(1f), false, onScan)
            QuickAction(
                "Compare basket",
                if (cartItemCount == 0) "Your basket is empty" else "$cartItemCount items",
                Icons.Default.ShoppingBasket,
                Modifier.weight(1f),
                true,
                onCart
            )
        }

        if (recentRetailerOffers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recent retailer listings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    RetailerOfferRanking.rankExactGroups(recentRetailerOffers).take(6).forEach { group ->
                        val identity = group.first().identity
                        Surface(
                            onClick = { onOfferSelected(group.first()) },
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                Modifier.width(142.dp).padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                RemoteProductImage(
                                    group.firstNotNullOfOrNull(RetailerOffer::imageUrl),
                                    identity.name,
                                    Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(10.dp)),
                                    androidx.compose.ui.layout.ContentScale.Fit
                                )
                                Text(identity.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(
                                    "${group.size} retailer offer${if (group.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            CosteraSectionHeader("Recent searches")
            if (recentQueries.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    recentQueries.take(8).forEach { term ->
                        AssistChip(
                            onClick = { onSearch(term) },
                            label = { Text(term, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(16.dp)) }
                        )
                    }
                }
            } else {
                Text(
                    "Search terms will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (recentlyViewed.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CosteraSectionHeader("Recently viewed")
                recentlyViewed.take(3).forEach { product ->
                    CatalogPreviewRow(product, onClick = { onProductSelected(product) })
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Assess a price", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Check a purchase against your budget.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CosteraPrimaryButton(onClick = onAnalysis) { Text("Open") }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun EditorialBanner(imageUrl: String?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (imageUrl != null) {
            Row(
                Modifier.fillMaxWidth().padding(15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EditorialCopy(onClick, Modifier.weight(1.1f))
                RemoteProductImage(
                    imageUrl,
                    "Product image from Costera's catalog, retailer listing or product lookup",
                    Modifier.weight(0.9f).height(154.dp).clip(RoundedCornerShape(14.dp)),
                    androidx.compose.ui.layout.ContentScale.Fit
                )
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                EditorialCopy(onClick, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun EditorialCopy(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PRICE COMPARISON", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text("Same groceries.\nBetter prices.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, lineHeight = MaterialTheme.typography.headlineSmall.lineHeight)
        Text("See available retailer offers for your area.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CosteraPrimaryButton(onClick = onClick) {
            Text("Start comparing")
            Spacer(Modifier.width(5.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CategoryTile(
    category: ShopCategory,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (imageUrl != null) {
                RemoteProductImage(imageUrl, "${category.name} product", Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(11.dp)), androidx.compose.ui.layout.ContentScale.Fit)
            } else {
                Box(
                    Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No photo available",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            Text(
                category.name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickAction(
    title: String,
    supporting: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = if (highlighted) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(supporting, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

@Composable
private fun CatalogPreviewRow(product: FirestoreProduct, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.padding(9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteProductImage(product.imageUrl, product.name, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)), androidx.compose.ui.layout.ContentScale.Fit)
            Column(Modifier.weight(1f)) {
                Text(product.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(listOf(product.brand, "${product.quantity} ${product.unit}").filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
