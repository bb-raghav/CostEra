package com.costera.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.costera.app.data.FirestoreProduct
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.model.DeliveryArea
import com.costera.app.data.RetailerProviderSearchState
import com.costera.app.data.RetailerSearchConfiguration
import com.costera.app.data.RetailerSearchProgress
import com.costera.app.data.RetailerSearchRequest
import com.costera.app.domain.GroupedRetailerComparisonFeedBuilder
import com.costera.app.domain.GroupedRetailerListing
import com.costera.app.domain.GroupedRetailerProduct
import com.costera.app.domain.RetailerOfferCostCalculator
import com.costera.app.domain.RetailerOfferRanking
import com.costera.app.ui.components.CosteraEmptyState
import com.costera.app.ui.components.CosteraSectionHeader
import com.costera.app.ui.components.RemoteProductImage
import com.costera.app.ui.theme.CosteraRecoveredVisuals
import kotlinx.coroutines.delay

@Suppress("UNUSED_PARAMETER") // Discovery and location editing are owned by Catalogue and the app-wide location selector.
@Composable
fun SearchScreen(
    initialQuery: String?,
    recentQueries: List<String>,
    onQueryRecorded: (String) -> Unit,
    onProductSelected: (FirestoreProduct) -> Unit,
    initialProductIdentity: RetailerOfferIdentity? = null,
    initialQueryShouldDiscover: Boolean = true,
    productDiscovery: com.costera.app.data.ProductDiscoveryResult? = null,
    productDiscoveryQuery: String? = null,
    productDiscoveryLoading: Boolean = false,
    onProductDiscoveryRequested: (String) -> Unit = {},
    deliveryArea: DeliveryArea? = null,
    deliveryLocationInitialized: Boolean = true,
    onDeliveryAreaSelected: (DeliveryArea) -> Unit,
    onRetailerOffersChanged: (List<RetailerOffer>) -> Unit = {},
    onDiscoveredProductSelected: (com.costera.app.data.DiscoveredProduct) -> Unit = {},
    onAddToBasket: (GroupedRetailerProduct) -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf<String?>(null) }
    var submittedIdentity by remember { mutableStateOf<RetailerOfferIdentity?>(null) }
    var searchRun by remember { mutableIntStateOf(0) }
    var hasSearched by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var catalogProducts by remember { mutableStateOf<List<FirestoreProduct>>(emptyList()) }
    var offers by remember { mutableStateOf<List<RetailerOffer>>(emptyList()) }
    var unverifiedOffers by remember { mutableStateOf<List<RetailerOffer>>(emptyList()) }
    var providerProgress by remember { mutableStateOf<List<RetailerSearchProgress>>(emptyList()) }
    var retailerFilter by remember { mutableStateOf<String?>(null) }
    var unitPriceSort by remember { mutableStateOf(false) }
    var availableFirst by remember { mutableStateOf(false) }

    val coordinator = remember { runCatching { RetailerSearchConfiguration.createDefault() }.getOrNull() }

    fun performSearch(
        rawQuery: String,
        intendedProduct: RetailerOfferIdentity? = null
    ) {
        val clean = rawQuery.trim()
        query = clean
        if (clean.isBlank()) {
            submittedQuery = null
            submittedIdentity = null
            hasSearched = false
            isLoading = false
            catalogProducts = emptyList()
            offers = emptyList()
            unverifiedOffers = emptyList()
            providerProgress = emptyList()
            retailerFilter = null
            searchRun += 1
            return
        }
        submittedQuery = clean
        submittedIdentity = intendedProduct
        retailerFilter = null
        hasSearched = true
        isLoading = true
        catalogProducts = emptyList()
        offers = emptyList()
        onRetailerOffersChanged(emptyList())
        unverifiedOffers = emptyList()
        providerProgress = emptyList()
        searchRun += 1
        onQueryRecorded(clean)
    }

    LaunchedEffect(initialQuery, initialProductIdentity) {
        if (!initialQuery.isNullOrBlank() &&
            (initialQuery != query || initialProductIdentity != submittedIdentity)
        ) {
            performSearch(initialQuery, initialProductIdentity)
        }
    }

    LaunchedEffect(searchRun, submittedQuery, coordinator, deliveryLocationInitialized) {
        val searchQuery = submittedQuery ?: return@LaunchedEffect
        if (!deliveryLocationInitialized) {
            isLoading = true
            return@LaunchedEffect
        }
        val activeCoordinator = coordinator
        if (activeCoordinator == null) {
            providerProgress = listOf(
                RetailerSearchProgress(
                    provider = com.costera.app.data.RetailerProviderDescriptor(
                        "costera_search",
                        "Costera search",
                        isConfigured = false,
                        unavailableReason = "Search providers could not be initialized."
                    ),
                    state = RetailerProviderSearchState.UNAVAILABLE,
                    message = "Search providers could not be initialized."
                )
            )
            isLoading = false
            return@LaunchedEffect
        }

        // Requests start only on submission (button or keyboard), not per keystroke.
        delay(250)
        val selectedArea = deliveryArea?.takeIf(DeliveryArea::hasValidCoordinates)
        if (selectedArea == null) {
            providerProgress = listOf(
                RetailerSearchProgress(
                    provider = com.costera.app.data.RetailerProviderDescriptor("quickcommerce_api", "QuickCommerce retailers", true),
                    state = RetailerProviderSearchState.FAILED,
                    message = if (deliveryArea == null) "Choose a delivery area from the top bar."
                        else "The selected delivery area has invalid coordinates. Choose it again from the top bar."
                )
            )
            isLoading = false
            return@LaunchedEffect
        }
        activeCoordinator.search(
            RetailerSearchRequest(
                query = searchQuery,
                deliveryLocation = com.costera.app.data.RetailerDeliveryLocation(latitude = selectedArea.latitude, longitude = selectedArea.longitude),
                intendedProduct = submittedIdentity
            )
        ).collect { update ->
            providerProgress = providerProgress.filterNot { it.provider.id == update.provider.id } + update
            if (update.batch.catalogProducts.isNotEmpty()) {
                catalogProducts = (catalogProducts + update.batch.catalogProducts).distinctBy { it.id }
            }
            if (update.batch.unverifiedOffers.isNotEmpty()) {
                unverifiedOffers = (unverifiedOffers + update.batch.unverifiedOffers).distinctBy {
                    listOf(it.retailerName, it.identity.sourceProductId.orEmpty(), it.identity.name, it.identity.brand.orEmpty(), it.identity.packSizeDescription.orEmpty(), it.sellingPrice?.toString().orEmpty()).joinToString("|")
                }
            }
            if (update.batch.offers.isNotEmpty()) {
                val mergedOffers = (offers + update.batch.offers).distinctBy {
                    listOf(
                        it.sourceName,
                        it.retailerName,
                        it.identity.sourceProductId.orEmpty(),
                        it.identity.barcode.orEmpty(),
                        it.identity.name.trim().lowercase(),
                        it.identity.brand.orEmpty().trim().lowercase(),
                        it.identity.variant.orEmpty().trim().lowercase(),
                        it.identity.category.orEmpty().trim().lowercase(),
                        it.identity.packSizeDescription.orEmpty().trim().lowercase(),
                        it.identity.quantity?.toString().orEmpty(),
                        it.identity.unit.orEmpty().trim().lowercase(),
                        it.productUrl.orEmpty(),
                        it.sellingPrice?.toString().orEmpty(),
                        it.mrp?.toString().orEmpty()
                    ).joinToString("|")
                }
                offers = mergedOffers
                onRetailerOffersChanged(mergedOffers.take(30))
            }
        }
        isLoading = false
    }

    CosteraRecoveredVisuals {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Compare shopping platforms", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Search once. Compare available offers across platforms.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    if (it != query) submittedIdentity = null
                    query = it
                },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Product, brand or category") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        androidx.compose.material3.IconButton(onClick = { performSearch("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { performSearch(query, submittedIdentity) }),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
            Button(
                onClick = { performSearch(query, submittedIdentity) },
                enabled = query.isNotBlank() && !isLoading,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)
            ) {
                Text(if (isLoading) "Searching" else "Search")
            }
        }

        if (!hasSearched && recentQueries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CosteraSectionHeader("Recent searches")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recentQueries.take(6), key = { it }) { recent ->
                        AssistChip(onClick = { performSearch(recent) }, label = { Text(recent) })
                    }
                }
            }
        }

        val groupedFeed = remember(offers, unverifiedOffers, providerProgress) {
            GroupedRetailerComparisonFeedBuilder.build(
                confirmedOffers = offers,
                unconfirmedListings = unverifiedOffers,
                warnings = providerProgress.flatMap { it.batch.warnings }.distinct()
            )
        }
        val retailerChoices = remember(groupedFeed) {
            (groupedFeed.products.flatMap { it.retailerOffers }.map { it.offer.retailerName } +
                groupedFeed.unconfirmedListings.map { it.retailerName }).distinct().sorted()
        }
        val visibleFeed = remember(groupedFeed, retailerFilter, unitPriceSort, availableFirst) {
            val filteredProducts = groupedFeed.products.mapNotNull { product ->
                val listings = filterGroupedRetailerListings(product.retailerOffers, retailerFilter)
                if (listings.isEmpty()) return@mapNotNull null
                val rankedOffers = RetailerOfferRanking.rankOffers(listings.map { it.offer })
                val cheapest = rankedOffers.firstOrNull { it.isAvailable != false && it.sellingPrice != null }
                product.copy(retailerOffers = listings, cheapestListedOffer = cheapest)
            }.sortedWith(
                compareBy<GroupedRetailerProduct>(
                    { if (availableFirst && it.retailerOffers.none { listing -> listing.offer.isAvailable == true }) 1 else 0 },
                    { if (unitPriceSort) it.retailerOffers.firstNotNullOfOrNull(GroupedRetailerListing::unitPriceUnit).orEmpty() else "" },
                    {
                        if (unitPriceSort) it.retailerOffers.mapNotNull(GroupedRetailerListing::unitPrice).minOrNull() ?: Double.POSITIVE_INFINITY
                        else it.cheapestListedOffer?.sellingPrice ?: Double.POSITIVE_INFINITY
                    }
                )
            )
            groupedFeed.copy(
                products = filteredProducts,
                unconfirmedListings = filterRetailerOffers(groupedFeed.unconfirmedListings, retailerFilter)
            )
        }

        AnimatedContent(
            targetState = SearchPresentation(
                loading = isLoading,
                searched = hasSearched,
                products = catalogProducts.distinctBy(FirestoreProduct::id),
                comparisonFeed = visibleFeed,
                retailerChoices = retailerChoices,
                retailerFilter = retailerFilter,
                unitPriceSort = unitPriceSort,
                availableFirst = availableFirst,
                progress = providerProgress
            ),
            modifier = Modifier.fillMaxWidth().weight(1f),
            transitionSpec = {
                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 24 }) togetherWith fadeOut(tween(120))
            },
            label = "retailerSearchResults"
        ) { presentation ->
            when {
                !presentation.searched -> CompactSearchEmptyState(
                    title = "Ready to compare",
                    detail = "Search once. Connected shopping platforms are checked together; unavailable sources stay marked.",
                    modifier = Modifier.fillMaxSize()
                )
                presentation.loading && presentation.progress.none { it.state == RetailerProviderSearchState.SEARCHING } &&
                    presentation.products.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.animateContentSize(tween(180))
                    ) {
                        if (presentation.searched) {
                            val listingCount = presentation.comparisonFeed.products.sumOf { it.retailerOffers.size } +
                                presentation.comparisonFeed.unconfirmedListings.size
                            item(key = "result_summary") {
                                Text(
                                    "${presentation.comparisonFeed.products.size} products · $listingCount offers · ${presentation.retailerChoices.size} platforms",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (presentation.progress.isNotEmpty()) {
                            item(key = "provider_heading") { CosteraSectionHeader("Platform search status") }
                            items(presentation.progress, key = { it.provider.id }) { status ->
                                ProviderStatusRow(status)
                            }
                        }
                        if (presentation.comparisonFeed.products.isNotEmpty() ||
                            presentation.retailerChoices.isNotEmpty()
                        ) {
                            item(key = "comparison_controls") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item(key = "sort_listed") {
                                            androidx.compose.material3.FilterChip(
                                                selected = !presentation.unitPriceSort,
                                                onClick = { unitPriceSort = false },
                                                label = { Text("Listed price") }
                                            )
                                        }
                                        item(key = "sort_unit") {
                                            androidx.compose.material3.FilterChip(
                                                selected = presentation.unitPriceSort,
                                                onClick = { unitPriceSort = true },
                                                label = { Text("Unit price") }
                                            )
                                        }
                                        item(key = "available_first") {
                                            androidx.compose.material3.FilterChip(
                                                selected = presentation.availableFirst,
                                                onClick = { availableFirst = !availableFirst },
                                                label = { Text("Available first") }
                                            )
                                        }
                                    }
                                    if (presentation.retailerChoices.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            item(key = "retailer_filter_all") {
                                                androidx.compose.material3.FilterChip(
                                                    selected = presentation.retailerFilter == null,
                                                    onClick = { retailerFilter = null },
                                                    label = { Text("All platforms") }
                                                )
                                            }
                                            items(presentation.retailerChoices, key = { "retailer_filter:$it" }) { retailer ->
                                                androidx.compose.material3.FilterChip(
                                                    selected = presentation.retailerFilter == retailer,
                                                    onClick = { retailerFilter = retailer },
                                                    label = { Text(retailer) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (presentation.comparisonFeed.products.isNotEmpty()) {
                            item(key = "offers_heading") { CosteraSectionHeader("Exact product matches") }
                            items(
                                presentation.comparisonFeed.products,
                                key = { product ->
                                    val id = product.identity
                                    "${id.barcode.orEmpty()}|${id.name}|${id.brand.orEmpty()}|${id.variant.orEmpty()}|${id.category.orEmpty()}|${id.packSizeDescription.orEmpty()}|${id.quantity}|${id.unit}"
                                }
                            ) { product -> RetailerOfferGroupCard(product, onAddToBasket) }
                        }
                        if (presentation.comparisonFeed.unconfirmedListings.isNotEmpty()) {
                            item(key = "unverified_heading") {
                                CosteraSectionHeader("Other listings · match unconfirmed")
                            }
                            items(presentation.comparisonFeed.unconfirmedListings, key = { offer ->
                                "unverified:${offer.retailerName}:${offer.identity.sourceProductId}:${offer.identity.name}:${offer.identity.packSizeDescription}:${offer.sellingPrice}"
                            }) { offer ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RemoteProductImage(
                                            imageUrl = offer.imageUrl,
                                            contentDescription = offer.identity.name,
                                            modifier = Modifier.size(width = 48.dp, height = 56.dp).clip(RoundedCornerShape(8.dp)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(offer.identity.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text(
                                                listOfNotNull(offer.retailerName, offer.identity.brand, offer.identity.variant, offer.identity.packSizeDescription)
                                                    .joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text("Match unconfirmed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                        Text(
                                            offer.sellingPrice?.let(::retailerCurrency) ?: "Price unavailable",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        if (presentation.products.isNotEmpty()) {
                            item(key = "catalog_heading") { CosteraSectionHeader("Catalog product details") }
                            items(presentation.products, key = { "catalog:${it.id}" }) { product ->
                                Card(
                                    onClick = { onProductSelected(product) },
                                    shape = RoundedCornerShape(15.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RemoteProductImage(
                                            imageUrl = product.imageUrl,
                                            contentDescription = product.name,
                                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                listOf(product.brand, "${product.quantity} ${product.unit}", product.category)
                                                    .filter(String::isNotBlank).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text("Open product details", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                        if (!presentation.loading &&
                            presentation.comparisonFeed.products.isEmpty() &&
                            presentation.comparisonFeed.unconfirmedListings.isEmpty() &&
                            presentation.products.isEmpty()) {
                            item(key = "no_results") {
                                val failed = presentation.progress.any {
                                    it.state == RetailerProviderSearchState.FAILED
                                }
                                CompactSearchEmptyState(
                                    title = if (failed) "No platform results returned" else "No matching offers yet",
                                    detail = if (failed) {
                                        "Check the platform search status above for the failure."
                                    } else {
                                        "No connected shopping platform returned a matching offer."
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ProviderStatusRow(progress: RetailerSearchProgress) {
    val statusLabel = when (progress.state) {
        RetailerProviderSearchState.SEARCHING -> "Searching"
        RetailerProviderSearchState.SUCCEEDED -> "Offers found"
        RetailerProviderSearchState.EMPTY -> "No results"
        RetailerProviderSearchState.PARTIAL -> "Partial results"
        RetailerProviderSearchState.UNAVAILABLE -> "Unavailable"
        RetailerProviderSearchState.FAILED -> "Failed"
    }
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val platformLabel = if (progress.provider.id == "quickcommerce_api") {
                    "QuickCommerce platforms"
                } else progress.provider.displayName
                Text(platformLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            progress.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RetailerOfferGroupCard(
    product: GroupedRetailerProduct,
    onAddToBasket: (GroupedRetailerProduct) -> Unit
) {
    val identity = product.identity
    val addable = remember(product) { com.costera.app.domain.RetailerOfferCartMapper.toProducts(product).isNotEmpty() }
    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteProductImage(
                    imageUrl = product.retailerOffers.firstNotNullOfOrNull { it.offer.imageUrl },
                    contentDescription = identity.name,
                    modifier = Modifier.size(width = 72.dp, height = 84.dp).clip(RoundedCornerShape(9.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(identity.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val pack = identity.packSizeDescription?.takeIf(String::isNotBlank)
                        ?: if (identity.quantity != null && !identity.unit.isNullOrBlank()) identity.quantity.toString() + " " + identity.unit else null
                    val details = listOfNotNull(
                        identity.brand?.takeIf(String::isNotBlank),
                        identity.variant?.takeIf(String::isNotBlank),
                        pack,
                        identity.barcode?.let { "Barcode $it" }
                    )
                    if (details.isNotEmpty()) {
                        Text(
                            details.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            product.cheapestListedOffer?.let { cheapest ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Best listed price · " + cheapest.retailerName, style = MaterialTheme.typography.labelMedium)
                    Text(
                        cheapest.sellingPrice?.let(::retailerCurrency) ?: "Price unavailable",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            product.retailerOffers.forEachIndexed { index, listing ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CompactRetailerOfferRow(
                    listing = listing,
                    isCheapest = product.cheapestListedOffer == listing.offer
                )
            }
            if (addable) {
                TextButton(
                    onClick = { onAddToBasket(product) },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Add to basket") }
            }
        }
    }
}

@Composable
private fun CompactRetailerOfferRow(
    listing: GroupedRetailerListing,
    isCheapest: Boolean
) {
    val offer = listing.offer
    val uriHandler = LocalUriHandler.current
    val finalPayable = RetailerOfferCostCalculator.verifiedFinalPayable(offer)
    val merchantUrl = com.costera.app.domain.MerchantUrlValidator.validHttpsUrl(offer.productUrl)
    val availability = when (offer.isAvailable) {
        true -> "In stock"
        false -> "Unavailable"
        null -> "Stock unknown"
    }
    val availabilityColor = when (offer.isAvailable) {
        true -> MaterialTheme.colorScheme.primary
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val metadata = listOfNotNull(
        availability,
        offer.estimatedDeliveryMinutes?.let { "$it min" },
        listing.unitPrice?.let { retailerCurrency(it) + "/" + listing.unitPriceUnit }
    ).joinToString(" · ")
    val priceNotes = listOfNotNull(
        offer.mrp?.let { "MRP " + retailerCurrency(it) },
        offer.discountAmount?.takeIf { it > 0.0 }?.let { "Discount " + retailerCurrency(it) }
    ).joinToString(" · ")

    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (isCheapest) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.surface
            )
            .padding(start = 9.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(offer.retailerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (isCheapest) {
                    Text("Lowest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(metadata, style = MaterialTheme.typography.labelSmall, color = availabilityColor, maxLines = 2)
            if (priceNotes.isNotEmpty()) {
                Text(priceNotes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                finalPayable?.let { "Verified total " + retailerCurrency(it) } ?: "Final total unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = if (finalPayable == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                offer.sellingPrice?.let(::retailerCurrency) ?: "Price unavailable",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                enabled = merchantUrl != null,
                onClick = { merchantUrl?.let { runCatching { uriHandler.openUri(it) } } }
            ) {
                Text(if (merchantUrl == null) "No link" else "Open")
            }
        }
    }
}

private data class SearchPresentation(
    val loading: Boolean,
    val searched: Boolean,
    val products: List<FirestoreProduct>,
    val comparisonFeed: com.costera.app.domain.RetailerProductComparisonFeed,
    val retailerChoices: List<String>,
    val retailerFilter: String?,
    val unitPriceSort: Boolean,
    val availableFirst: Boolean,
    val progress: List<RetailerSearchProgress>
)

@Composable
private fun CompactSearchEmptyState(
    title: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

internal fun filterRetailerOffers(
    offers: List<RetailerOffer>,
    retailerFilter: String?
): List<RetailerOffer> = offers.filter { retailerFilter == null || it.retailerName == retailerFilter }

internal fun filterGroupedRetailerListings(
    listings: List<GroupedRetailerListing>,
    retailerFilter: String?
): List<GroupedRetailerListing> =
    listings.filter { retailerFilter == null || it.offer.retailerName == retailerFilter }

private fun retailerCurrency(value: Double): String =
    "₹" + String.format(java.util.Locale.US, "%.2f", value)

@Composable
internal fun MessagePanel(title: String, detail: String) {
    CosteraEmptyState(title = title, detail = detail)
}
