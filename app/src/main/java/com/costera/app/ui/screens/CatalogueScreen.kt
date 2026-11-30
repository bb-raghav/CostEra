package com.costera.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.costera.app.data.ProductRepository
import com.costera.app.data.DiscoveredProduct
import com.costera.app.data.ProductDiscoveryResult
import com.costera.app.domain.RetailerOfferRanking
import com.costera.app.model.Product
import com.costera.app.model.RetailerOffer
import com.costera.app.ui.components.RemoteProductImage
import com.costera.app.ui.components.DiscoveredProductCard
import com.costera.app.ui.theme.CostEraTheme
import java.util.Locale

private val catalogueCategories = listOf(
    "All", "Dairy", "Snacks", "Staples", "Beverages", "Personal care", "Pet food", "Household",
)

private fun categoryTerms(category: String): List<String> = when (category.lowercase(Locale.ROOT)) {
    "dairy" -> listOf("dairy", "milk", "curd", "yogurt", "cheese", "paneer", "butter")
    "snacks" -> listOf("snack", "chips", "biscuit", "cookie", "namkeen", "chocolate")
    "staples" -> listOf("staple", "atta", "flour", "rice", "dal", "grain", "pulses")
    "beverages" -> listOf("beverage", "drink", "juice", "water", "tea", "coffee")
    "personal care" -> listOf("personal care", "shampoo", "soap", "toothpaste", "skin care", "deodorant")
    "pet food" -> listOf("pet food", "petfood", "dog food", "cat food")
    "household" -> listOf("household", "clean", "detergent", "laundry", "home care")
    else -> listOf(category.lowercase(Locale.ROOT))
}

private fun matchesCategory(category: String, identity: String): Boolean {
    if (category.isBlank() || category.equals("All", ignoreCase = true)) return true
    val terms = categoryTerms(category)
    return terms.any { term -> identity.contains(term, ignoreCase = true) }
}

internal fun matchesCatalogueQuery(query: String, fields: Iterable<String?>): Boolean {
    val tokens = query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter(String::isNotBlank)
    if (tokens.isEmpty()) return true
    val searchableText = fields.filterNotNull().joinToString(" ").lowercase(Locale.ROOT)
    return tokens.all(searchableText::contains)
}

@Composable
fun CatalogueScreen(
    products: List<FirestoreProduct>,
    isLoading: Boolean,
    loadError: String?,
    repository: ProductRepository?,
    retailerOffers: List<RetailerOffer>,
    initialCategory: String?,
    onRetry: () -> Unit,
    onProductSelected: (FirestoreProduct) -> Unit,
    onOfferSelected: (RetailerOffer) -> Unit,
    onSearchQuery: (String) -> Unit,
    discoveryResult: ProductDiscoveryResult? = null,
    discoveryLoading: Boolean = false,
    onDiscoveryQuery: (String) -> Unit = {},
    onDiscoveredProductSelected: (DiscoveredProduct) -> Unit = {}
) {
    CostEraTheme(darkTheme = true) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            CatalogueContent(
                products, isLoading, loadError, repository, retailerOffers,
                initialCategory, onRetry, onProductSelected, onOfferSelected, onSearchQuery,
                discoveryResult, discoveryLoading, onDiscoveryQuery, onDiscoveredProductSelected
            )
        }
    }
}

@Composable
private fun CatalogueContent(
    products: List<FirestoreProduct>,
    isLoading: Boolean,
    loadError: String?,
    repository: ProductRepository?,
    retailerOffers: List<RetailerOffer>,
    initialCategory: String?,
    onRetry: () -> Unit,
    onProductSelected: (FirestoreProduct) -> Unit,
    onOfferSelected: (RetailerOffer) -> Unit,
    onSearchQuery: (String) -> Unit,
    discoveryResult: ProductDiscoveryResult?,
    discoveryLoading: Boolean,
    onDiscoveryQuery: (String) -> Unit,
    onDiscoveredProductSelected: (DiscoveredProduct) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(initialCategory.orEmpty()) }

    LaunchedEffect(initialCategory) {
        selectedCategory = initialCategory.orEmpty()
        if (!initialCategory.isNullOrBlank()) onDiscoveryQuery(categoryTerms(initialCategory).first())
    }

    val discoveryCuratedProducts = discoveryResult?.curatedProducts.orEmpty()
    val visibleProducts = remember(products, discoveryCuratedProducts, query, selectedCategory) {
        (products + discoveryCuratedProducts).distinctBy(FirestoreProduct::id).asSequence()
            .filterNot(FirestoreProduct::isSampleData)
            .filter { product ->
                matchesCategory(
                    selectedCategory,
                    "${product.category} ${product.name} ${product.brand}"
                )
            }
            .filter { product ->
                matchesCatalogueQuery(query, listOf(product.name, product.brand, product.category, product.searchName))
            }
            .sortedBy(FirestoreProduct::name)
            .toList()
    }

    val visibleDiscoveredProducts = remember(discoveryResult, query, selectedCategory) {
        discoveryResult?.discoveredProducts.orEmpty().filter { product ->
            matchesCategory(selectedCategory, "${product.category.name.replace('_', ' ')} ${product.categories.orEmpty()} ${product.name} ${product.brand.orEmpty()}") &&
                matchesCatalogueQuery(query, listOf(product.name, product.genericName, product.brand, product.variant, product.quantityText, product.categories) )
        }
    }

    val visibleOfferGroups = remember(retailerOffers, query, selectedCategory) {
        RetailerOfferRanking.rankExactGroups(retailerOffers)
            .filter { group ->
                val identity = group.first().identity
                matchesCategory(
                    selectedCategory,
                    "${identity.category.orEmpty()} ${identity.name} ${identity.brand.orEmpty()}"
                ) && (
                    matchesCatalogueQuery(
                        query,
                        listOf(
                            identity.name,
                            identity.brand,
                            identity.variant,
                            identity.category,
                            identity.packSizeDescription,
                            identity.barcode
                        )
                    )
                )
            }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Text(
            selectedCategory.ifBlank { "Product catalogue" },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search products, brands or categories") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                if (query.isNotBlank()) onDiscoveryQuery(query.trim())
            }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        )
        TextButton(
            enabled = query.isNotBlank() && !discoveryLoading,
            onClick = { onDiscoveryQuery(query.trim()) }
        ) { Text(if (discoveryLoading) "Searching product sources…" else "Discover products") }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(catalogueCategories) { category ->
                AssistChip(
                    onClick = {
                        selectedCategory = if (category == "All") "" else category
                        query = ""
                        if (category != "All") onDiscoveryQuery(categoryTerms(category).first())
                    },
                    label = { Text(category) }
                )
            }
        }
        if (discoveryResult != null) {
            Text(
                discoveryResult.providers.joinToString(" · ") { provider ->
                    provider.errorMessage?.let { "${provider.source.displayName}: unavailable" }
                        ?: "${provider.source.displayName}: ${provider.products.size} results"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isLoading) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Loading Costera catalogue…", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (loadError != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Costera catalogue unavailable: $loadError",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }

        when {
            visibleProducts.isEmpty() && visibleOfferGroups.isEmpty() && visibleDiscoveredProducts.isEmpty() -> Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    when {
                        isLoading || discoveryLoading -> "The catalogue is loading."
                        (loadError != null && retailerOffers.isEmpty()) ->
                            "No catalogue records or recent retailer listings are available."
                        (products.isNotEmpty() && products.none { !it.isSampleData } && retailerOffers.isEmpty() && discoveryResult?.discoveredProducts.isNullOrEmpty()) ->
                            "No verified catalogue products are available yet. Sample entries stay hidden; search a product to see real retailer listings here."
                        (products.isEmpty() && retailerOffers.isEmpty() && discoveryResult?.discoveredProducts.isNullOrEmpty()) ->
                            "No product records are available yet. Search for a product to see retailer listings here."
                        else -> "No products match this search and category."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (discoveryResult?.curatedCatalogError != null) {
                    Text(
                        "Costera catalogue: ${discoveryResult.curatedCatalogError}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                discoveryResult?.providers?.filter { it.errorMessage != null }?.takeIf { it.isNotEmpty() }?.let { failedSources ->
                    Text(
                        failedSources.joinToString(" · ") { "${it.source.displayName}: ${it.errorMessage}" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (query.isNotBlank() && !isLoading && !discoveryLoading) {
                    TextButton(onClick = { onSearchQuery(query.trim()) }) {
                        Text("Compare retailer offers for \"$query\"")
                    }
                }
            }
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (visibleProducts.isNotEmpty()) {
                    item(key = "catalog_heading") {
                        Text("Costera catalogue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(visibleProducts, key = { "catalog:${it.id}" }) { product ->
                        CatalogueProductCard(product, repository, onProductSelected)
                    }
                }
                if (visibleDiscoveredProducts.isNotEmpty()) {
                    item(key = "open_facts_heading") {
                        Text("Discovered products · source attributed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(
                        visibleDiscoveredProducts,
                        key = { "openfacts:${it.source.name}:${it.sourceId}" }
                    ) { product ->
                        DiscoveredProductCard(product) {
                            onDiscoveredProductSelected(product)
                        }
                    }
                }
                if (discoveryResult?.providers?.any { it.errorMessage != null } == true) {
                    item(key = "open_facts_errors") {
                        Text(
                            discoveryResult.providers.filter { it.errorMessage != null }
                                .joinToString(" · ") { "${it.source.displayName}: ${it.errorMessage}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (visibleOfferGroups.isNotEmpty()) {
                    item(key = "retailer_heading") {
                        Text("Recent retailer listings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(
                        visibleOfferGroups,
                        key = { group ->
                            val identity = group.first().identity
                            "retailer:${identity.sourceProductId.orEmpty()}|${identity.barcode.orEmpty()}|${identity.name}|${identity.brand.orEmpty()}|${identity.variant.orEmpty()}|${identity.quantity}|${identity.unit.orEmpty()}"
                        }
                    ) { group ->
                        RetailerListingCard(
                            offers = group,
                            onOfferSelected = onOfferSelected
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogueProductCard(
    product: FirestoreProduct,
    repository: ProductRepository?,
    onProductSelected: (FirestoreProduct) -> Unit
) {
    var offers by remember(product.id) { mutableStateOf<List<Product>?>(null) }
    var offerError by remember(product.id) { mutableStateOf(value = false) }

    LaunchedEffect(product.id, repository) {
        if (repository == null) {
            offers = emptyList()
            offerError = true
        } else {
            repository.getOffersForProduct(
                product.id,
                onSuccess = { found -> offers = found },
                onError = { offers = emptyList(); offerError = true }
            )
        }
    }

    Card(
        onClick = { onProductSelected(product) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            Modifier.padding(11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteProductImage(
                imageUrl = product.imageUrl,
                contentDescription = product.name,
                modifier = Modifier.size(78.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (product.catalogueType == "curated_demo") {
                    Text("Curated demo catalogue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
                val identity = listOfNotNull(
                    product.brand,
                    product.category,
                    product.packSizeDescription?.takeIf(String::isNotBlank)
                        ?: if (product.quantity > 0 && product.unit.isNotBlank()) "${product.quantity} ${product.unit}" else null
                ).filter(String::isNotBlank).joinToString(" · ")
                if (identity.isNotBlank()) {
                    Text(identity, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when {
                    offers == null && !offerError -> Text("Checking retailer offers…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    offerError -> Text("Retailer offers could not be checked.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    offers.isNullOrEmpty() -> Text("No current retailer offers", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> offers.orEmpty().take(3).forEach { offer ->
                        Text(
                            "${offer.platform} · ₹${String.format(Locale.US, "%.2f", offer.price)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetailerListingCard(
    offers: List<RetailerOffer>,
    onOfferSelected: (RetailerOffer) -> Unit
) {
    val first = offers.first()
    val identity = first.identity
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                RemoteProductImage(
                    imageUrl = first.imageUrl ?: offers.firstNotNullOfOrNull(RetailerOffer::imageUrl),
                    contentDescription = identity.name,
                    modifier = Modifier.size(74.dp).clip(RoundedCornerShape(11.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(identity.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val identityDescription = listOfNotNull(identity.brand, identity.variant, identity.packSizeDescription)
                        .filter(String::isNotBlank)
                        .joinToString(" · ")
                    if (identityDescription.isNotBlank()) {
                        Text(identityDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            offers.forEach { offer ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val listedPrice = offer.sellingPrice?.let { "₹${String.format(Locale.US, "%.2f", it)} listed" }
                            ?: "Price unavailable"
                        val status = when (offer.isAvailable) {
                            true -> "Available"
                            false -> "Unavailable"
                            null -> "Availability unknown"
                        }
                        Text("${offer.retailerName} · $listedPrice", style = MaterialTheme.typography.labelMedium)
                        Text(
                            listOfNotNull(
                                status,
                                offer.estimatedDeliveryMinutes?.let { "ETA $it min" },
                                offer.mrp?.let { "MRP ₹${String.format(Locale.US, "%.2f", it)}" }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onOfferSelected(offer) }) { Text("Compare") }
                }
            }
        }
    }
}

