package com.costera.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.location.Geocoder
import java.util.Locale
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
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
import android.net.Uri
import com.costera.app.domain.RetailerOfferCostCalculator
import com.costera.app.domain.RetailerOfferRanking
import com.costera.app.ui.components.CosteraEmptyState
import com.costera.app.ui.components.CosteraPrimaryButton
import com.costera.app.ui.components.CosteraSectionHeader
import com.costera.app.ui.components.DiscoveredProductCard
import com.costera.app.ui.components.RemoteProductImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onDiscoveredProductSelected: (com.costera.app.data.DiscoveredProduct) -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var addressQuery by remember { mutableStateOf("") }
    var addressSuggestions by remember { mutableStateOf<List<android.location.Address>>(emptyList()) }
    var isFindingAddress by remember { mutableStateOf(false) }
    var locationActionMessage by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = LocalContext.current
    var submittedQuery by remember { mutableStateOf<String?>(null) }
    var submittedIdentity by remember { mutableStateOf<RetailerOfferIdentity?>(null) }
    var searchRun by remember { mutableIntStateOf(0) }
    var hasSearched by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var catalogProducts by remember { mutableStateOf<List<FirestoreProduct>>(emptyList()) }
    var offers by remember { mutableStateOf<List<RetailerOffer>>(emptyList()) }
    var unverifiedOffers by remember { mutableStateOf<List<RetailerOffer>>(emptyList()) }
    var providerProgress by remember { mutableStateOf<List<RetailerSearchProgress>>(emptyList()) }

    val coordinator = remember { runCatching { RetailerSearchConfiguration.createDefault() }.getOrNull() }

    fun selectCurrentLocation(latitude: Double, longitude: Double, label: String) {
        val area = DeliveryArea(label, latitude, longitude)
        if (area.hasValidCoordinates) {
            onDeliveryAreaSelected(area)
            locationActionMessage = "Using $label."
        } else {
            locationActionMessage = "The device returned invalid delivery coordinates; your saved area is unchanged."
        }
    }

    @SuppressLint("MissingPermission") // Called only after the runtime permission check below.
    fun loadCurrentLocation() {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, context.mainExecutor) { location ->
                if (location == null) {
                    locationActionMessage = if (deliveryArea?.hasValidCoordinates == true) {
                        "Could not determine the device's current location. Keeping ${deliveryArea.label} selected."
                    } else "Could not determine the device's current location. Choose a delivery area from the top bar."
                } else selectCurrentLocation(location.latitude, location.longitude, "Current device location")
            }
        } else {
            @Suppress("DEPRECATION")
            val location = runCatching {
                manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }.getOrNull()
            if (location == null) {
                locationActionMessage = if (deliveryArea?.hasValidCoordinates == true) {
                    "Device location is unavailable. Keeping ${deliveryArea.label} selected."
                } else "Device location is unavailable. Choose a delivery area from the top bar."
            } else selectCurrentLocation(location.latitude, location.longitude, "Last known device location")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) loadCurrentLocation()
        else locationActionMessage = "Location permission was denied; the selected delivery area was not changed."
    }

    fun requestCurrentLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) loadCurrentLocation()
        else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun performSearch(
        rawQuery: String,
        intendedProduct: RetailerOfferIdentity? = null,
        discoverProducts: Boolean = true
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
            searchRun += 1
            return
        }
        submittedQuery = clean
        submittedIdentity = intendedProduct
        hasSearched = true
        isLoading = true
        catalogProducts = emptyList()
        offers = emptyList()
        onRetailerOffersChanged(emptyList())
        unverifiedOffers = emptyList()
        providerProgress = emptyList()
        searchRun += 1
        onQueryRecorded(clean)
        if (discoverProducts) onProductDiscoveryRequested(clean)
    }

    LaunchedEffect(deliveryArea) {
        locationActionMessage = null
    }

    val locationMessage = locationActionMessage ?: when {
        deliveryArea == null -> "Choose a delivery area from the top bar to compare local offers."
        !deliveryArea.hasValidCoordinates -> "The selected delivery area has invalid coordinates. Choose it again from the top bar."
        else -> "Using saved delivery area: ${deliveryArea.label}"
    }

    LaunchedEffect(initialQuery, initialProductIdentity) {
        if (!initialQuery.isNullOrBlank() &&
            (initialQuery != query || initialProductIdentity != submittedIdentity)
        ) {
            performSearch(initialQuery, initialProductIdentity, discoverProducts = initialQueryShouldDiscover)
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

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Compare retailers", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Search once. Compare the offers Costera can currently reach.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = {
                if (it != query) submittedIdentity = null
                query = it
            },
            modifier = Modifier.fillMaxWidth(),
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

        Button(onClick = ::requestCurrentLocation, modifier = Modifier.fillMaxWidth()) {
            Text("Use current delivery location")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = addressQuery,
                onValueChange = { addressQuery = it; addressSuggestions = emptyList() },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Search delivery area") },
                placeholder = { Text("Address, area or PIN code") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )
            Button(
                enabled = addressQuery.isNotBlank() && !isFindingAddress,
                onClick = {
                    isFindingAddress = true
                    addressSuggestions = emptyList()
                    scope.launch {
                        val matches = withContext(Dispatchers.IO) {
                            runCatching {
                                if (!Geocoder.isPresent()) emptyList()
                                else Geocoder(context, Locale.getDefault()).getFromLocationName(addressQuery.trim(), 5).orEmpty()
                            }.getOrDefault(emptyList())
                        }
                        addressSuggestions = matches
                        isFindingAddress = false
                        locationActionMessage = if (matches.isEmpty()) "No matching area found. Try a nearby area or PIN code."
                        else "Choose the matching address to update your saved delivery area."
                    }
                }
            ) { Text(if (isFindingAddress) "Searching…" else "Find") }
        }
        addressSuggestions.forEach { address ->
            val label = (0..address.maxAddressLineIndex).mapNotNull { index -> address.getAddressLine(index) }.joinToString(", ")
            androidx.compose.material3.TextButton(onClick = {
                val area = DeliveryArea(label.ifBlank { addressQuery.trim() }, address.latitude, address.longitude)
                addressSuggestions = emptyList()
                if (area.hasValidCoordinates) {
                    onDeliveryAreaSelected(area)
                    locationActionMessage = "Using saved delivery area: ${area.label}"
                } else {
                    locationActionMessage = "That address result does not include valid delivery coordinates."
                }
            }) { Text(label) }
        }
        deliveryArea?.takeIf(DeliveryArea::hasValidCoordinates)?.let {
            Text("Delivery area: ${it.label}", style = MaterialTheme.typography.labelMedium)
        }
        Text(locationMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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

        CosteraPrimaryButton(
            onClick = { performSearch(query, submittedIdentity) },
            enabled = query.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (isLoading) "Searching connected sources…" else "Search retailers")
        }

        AnimatedContent(
            targetState = SearchPresentation(
                loading = isLoading,
                searched = hasSearched,
                products = (catalogProducts + productDiscovery
                    ?.takeIf { it.query.equals(submittedQuery, ignoreCase = true) }
                    ?.curatedProducts.orEmpty()).distinctBy(FirestoreProduct::id),
                offers = offers,
                unverifiedOffers = unverifiedOffers,
                progress = providerProgress,
                discoveredProducts = productDiscovery
                    ?.takeIf { it.query.equals(submittedQuery, ignoreCase = true) }
                    ?.discoveredProducts.orEmpty(),
                discoveryLoading = productDiscoveryLoading && productDiscoveryQuery.equals(submittedQuery, ignoreCase = true),
                discoveryProviders = productDiscovery
                    ?.takeIf { it.query.equals(submittedQuery, ignoreCase = true) }
                    ?.providers.orEmpty(),
                discoveryCatalogError = productDiscovery
                    ?.takeIf { it.query.equals(submittedQuery, ignoreCase = true) }
                    ?.curatedCatalogError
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
                    detail = "Search once. Configured sources run in parallel, and unavailable retailers stay marked as unavailable.",
                    modifier = Modifier.fillMaxSize()
                )
                presentation.loading && presentation.progress.none { it.state == RetailerProviderSearchState.SEARCHING } &&
                    presentation.discoveredProducts.isEmpty() && presentation.products.isEmpty() && !presentation.discoveryLoading ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                else -> {
                    val groupedOffers = remember(presentation.offers) {
                        RetailerOfferRanking.rankExactGroups(presentation.offers)
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.animateContentSize(tween(180))
                    ) {
                        if (presentation.discoveryLoading) {
                            item(key = "product_discovery_loading") {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                                    Text("Searching product catalogues…", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (presentation.discoveredProducts.isNotEmpty()) {
                            item(key = "open_facts_heading") { CosteraSectionHeader("Products from Open Facts") }
                            items(
                                presentation.discoveredProducts,
                                key = { "openfacts:${it.source.name}:${it.sourceId}" }
                            ) { product ->
                                DiscoveredProductCard(product) {
                                    onDiscoveredProductSelected(product)
                                }
                            }
                        }
                        if (presentation.discoveryCatalogError != null) {
                            item(key = "curated_discovery_error") {
                                Text(
                                    "Costera catalogue: ${presentation.discoveryCatalogError}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (presentation.discoveryProviders.any { it.errorMessage != null }) {
                            val providerErrors = presentation.discoveryProviders.filter { it.errorMessage != null }
                            item(key = "open_facts_partial_errors") {
                                Text(
                                    providerErrors.joinToString(" · ") { "${it.source.displayName}: ${it.errorMessage}" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (presentation.progress.isNotEmpty()) {
                            item(key = "provider_heading") { CosteraSectionHeader("Provider status") }
                            items(presentation.progress, key = { it.provider.id }) { status ->
                                ProviderStatusRow(status)
                            }
                        }
                        if (groupedOffers.isNotEmpty()) {
                            item(key = "offers_heading") { CosteraSectionHeader("Exact product matches") }
                            items(groupedOffers, key = { group ->
                                group.first().identity.let {
                                    "${it.barcode.orEmpty()}|${it.name}|${it.brand.orEmpty()}|${it.variant.orEmpty()}|${it.category.orEmpty()}|${it.quantity}|${it.unit}"
                                }
                            }) { group ->
                                RetailerOfferGroupCard(group)
                            }
                        }
                        if (presentation.unverifiedOffers.isNotEmpty()) {
                            item(key = "unverified_heading") {
                                CosteraSectionHeader("Other listings · match not confirmed")
                            }
                            items(presentation.unverifiedOffers, key = { offer ->
                                "unverified:${offer.retailerName}:${offer.identity.sourceProductId}:${offer.identity.name}:${offer.sellingPrice}"
                            }) { offer ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        RemoteProductImage(
                                            imageUrl = offer.imageUrl,
                                            contentDescription = offer.identity.name,
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp).clip(RoundedCornerShape(12.dp)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                        )
                                        Text(offer.identity.name, style = MaterialTheme.typography.titleSmall)
                                        Text(listOfNotNull(offer.identity.brand, offer.identity.packSizeDescription).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                        Text("${offer.retailerName} · ${offer.sellingPrice?.let(::retailerCurrency) ?: "Price unavailable"}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Variant or pack could not be confirmed. Compare carefully.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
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
                        if (!presentation.loading && !presentation.discoveryLoading && groupedOffers.isEmpty() &&
                            presentation.unverifiedOffers.isEmpty() && presentation.products.isEmpty() &&
                            presentation.discoveredProducts.isEmpty()) {
                            item(key = "no_results") {
                                val failed = presentation.progress.any {
                                    it.state == RetailerProviderSearchState.FAILED
                                }
                                CompactSearchEmptyState(
                                    title = if (failed) "No provider returned offers" else "No matching offers yet",
                                    detail = if (failed) {
                                        "Some connected sources failed. Check each provider status above; other sources were still queried."
                                    } else {
                                        "No connected source returned a matching catalog product or retailer offer."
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
                Text(progress.provider.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            progress.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RetailerOfferGroupCard(group: List<RetailerOffer>) {
    val identity = group.first().identity
    val uriHandler = LocalUriHandler.current
    Card(
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteProductImage(
                    imageUrl = group.firstNotNullOfOrNull(RetailerOffer::imageUrl),
                    contentDescription = identity.name,
                    modifier = Modifier.size(width = 104.dp, height = 124.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(identity.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val identityDetails = listOfNotNull(
                        identity.brand?.takeIf(String::isNotBlank),
                        if (identity.quantity != null && !identity.unit.isNullOrBlank()) "${identity.quantity} ${identity.unit}" else null,
                        identity.variant?.takeIf(String::isNotBlank),
                        identity.barcode?.let { "Barcode $it" }
                    )
                    if (identityDetails.isNotEmpty()) {
                        Text(identityDetails.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            RetailerOfferRanking.rankOffers(group).forEach { offer ->
                val finalPayable = RetailerOfferCostCalculator.verifiedFinalPayable(offer)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(offer.retailerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(offer.sourceName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        offer.sellingPrice?.let {
                            Text("Listed ${retailerCurrency(it)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        } ?: Text("Price unavailable", style = MaterialTheme.typography.bodySmall)
                        Text(
                            finalPayable?.let { "Verified total ${retailerCurrency(it)}" } ?: "Final total unavailable",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (finalPayable == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    "Availability: " + when (offer.isAvailable) {
                        true -> "in stock"
                        false -> "unavailable"
                        null -> "not reported"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val priceDetails = listOfNotNull(
                    offer.mrp?.let { "MRP ${retailerCurrency(it)}" },
                    offer.discountAmount?.let { "Discount ${retailerCurrency(it)}" },
                    offer.estimatedDeliveryMinutes?.let { "About ${it} min" }
                )
                if (priceDetails.isNotEmpty()) {
                    Text(priceDetails.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "Fees — delivery ${offer.deliveryFee?.let(::retailerCurrency) ?: "unknown"}, platform ${offer.platformFee?.let(::retailerCurrency) ?: "unknown"}, handling ${offer.handlingFee?.let(::retailerCurrency) ?: "unknown"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (offer.productUrl?.let { runCatching { Uri.parse(it).scheme == "https" }.getOrDefault(false) } == true) {
                    OutlinedButton(onClick = {
                        runCatching { uriHandler.openUri(offer.productUrl) }
                    }) {
                        Text("Open retailer")
                    }
                }
            }
        }
    }
}

private data class SearchPresentation(
    val loading: Boolean,
    val searched: Boolean,
    val products: List<FirestoreProduct>,
    val offers: List<RetailerOffer>,
    val unverifiedOffers: List<RetailerOffer>,
    val progress: List<RetailerSearchProgress>,
    val discoveredProducts: List<com.costera.app.data.DiscoveredProduct>,
    val discoveryLoading: Boolean,
    val discoveryProviders: List<com.costera.app.data.ProductDiscoveryProviderResult>,
    val discoveryCatalogError: String?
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

private fun retailerCurrency(value: Double): String =
    "₹" + String.format(java.util.Locale.US, "%.2f", value)

@Composable
internal fun MessagePanel(title: String, detail: String) {
    CosteraEmptyState(title = title, detail = detail)
}
