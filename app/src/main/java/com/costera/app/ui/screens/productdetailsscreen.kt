package com.costera.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.costera.app.domain.ProductIdentity
import com.costera.app.ui.components.ProductIntelligenceActions
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.costera.app.data.FirestoreProduct
import com.costera.app.data.FoodProductLookup
import com.costera.app.ui.components.OpenFoodFactsProductContent
import com.costera.app.model.Product
import com.costera.app.ui.components.CosteraPrimaryButton
import com.costera.app.ui.components.CosteraSectionHeader

@Composable
fun ProductDetailsScreen(
    product: FirestoreProduct?,
    offers: List<Product>,
    isLoading: Boolean,
    errorMessage: String?,
    onCompare: () -> Unit,
    onAddToCart: (Product) -> Unit,
    onAnalyze: (Product) -> Unit,
    onAlternatives: (FirestoreProduct) -> Unit,
    foodProduct: FoodProductLookup? = null,
    onSearchRetailers: ((FoodProductLookup) -> Unit)? = null,
    onCompareOnline: ((FirestoreProduct) -> Unit)? = null
) {
    if (foodProduct != null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("PRODUCT DETAILS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            OpenFoodFactsProductContent(foodProduct, incomplete = !foodProduct.hasCoreIdentity)
            if (foodProduct.hasCoreIdentity) {
                ProductIntelligenceActions(
                    ProductIdentity(
                        name = foodProduct.productName?.takeIf(String::isNotBlank) ?: foodProduct.genericName.orEmpty(),
                        brand = foodProduct.brand, variant = foodProduct.variant,
                        packSize = foodProduct.quantity, barcode = foodProduct.barcode
                    ),
                    foodProduct.category.name.replace('_', ' ')
                )
            }
            Text("Retailer prices are not part of the Open Facts catalog record.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (foodProduct.hasCoreIdentity && onSearchRetailers != null) {
                CosteraPrimaryButton(
                    onClick = { onSearchRetailers(foodProduct) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Compare online prices")
                }
            }
        }
        return
    }
    if (product == null) {
        MessagePanel("Product unavailable", "Return to Search and select a catalog product.")
        return
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        product.imageUrl?.let { imageUrl ->
            com.costera.app.ui.components.RemoteProductImage(
                imageUrl = imageUrl,
                contentDescription = product.name,
                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(18.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("PRODUCT DETAILS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(product.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            when {
                product.isSampleData -> Text(
                    "Sample catalog entry · offer data may be illustrative",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
                product.catalogueType == "curated_demo" -> Text(
                    "Curated demo catalogue",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            val details = listOfNotNull(
                product.brand.takeIf(String::isNotBlank),
                product.variant,
                product.category.takeIf(String::isNotBlank),
                "${product.quantity} ${product.unit}".takeIf { product.quantity > 0 && product.unit.isNotBlank() },
                product.barcode?.let { "Barcode $it" }
            )
            if (details.isNotEmpty()) {
                Text(details.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            product.sourceDatabase?.let { source ->
                Text(
                    "Source: $source · community-contributed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            product.imageAttribution?.let { credit ->
                Text("Image credits: $credit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            product.sourceUrl?.let { sourceUrl ->
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                TextButton(onClick = { runCatching { uriHandler.openUri(sourceUrl) } }) {
                    Text("Open source product record")
                }
            }
        }

        ProductIntelligenceActions(
            ProductIdentity(
                product.name,
                brand = product.brand,
                variant = product.variant,
                quantity = product.quantity,
                unit = product.unit,
                barcode = product.barcode
            ),
            product.category
        )
        if (product.catalogueType == "curated_demo" && onCompareOnline != null) {
            CosteraPrimaryButton(
                onClick = { onCompareOnline(product) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Compare online prices") }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CosteraSectionHeader("Available offers", modifier = Modifier.weight(1f))
            TextButton(onClick = { onAlternatives(product) }) { Text("Alternatives") }
        }

        when {
            isLoading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            errorMessage != null -> MessagePanel("Offers unavailable", errorMessage)
            offers.isEmpty() -> MessagePanel("No offers found", "The catalog has no available offers for this product.")
            else -> LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(offers, key = { "${it.platform}:${it.id}" }) { offer ->
                    Card(
                        modifier = Modifier.fillMaxWidth().animateContentSize(tween(180)),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(offer.platform, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${offer.quantity} ${offer.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(currency(offer.price), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                CosteraPrimaryButton(onClick = { onAddToCart(offer) }, modifier = Modifier.weight(1f)) {
                                    Text("Add to basket")
                                }
                                OutlinedButton(onClick = { onAnalyze(offer) }, modifier = Modifier.weight(1f)) {
                                    Text("Assess price")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (offers.isNotEmpty() && !isLoading) {
            OutlinedButton(onClick = onCompare, modifier = Modifier.fillMaxWidth()) {
                Text("Compare all offers")
            }
        }
    }
}
