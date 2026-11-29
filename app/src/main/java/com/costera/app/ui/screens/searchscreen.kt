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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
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
    deliveryLatitude: Double? = null,
    deliveryLongitude: Double? = null,
    deliveryAreaLabel: String? = null
) {
    var query by remember { mutableStateOf("") }
    var latitudeText by remember { mutableStateOf(deliveryLatitude?.toString().orEmpty()) }
    var longitudeText by remember { mutableStateOf(deliveryLongitude?.toString().orEmpty()) }
    var addressQuery by remember { mutableStateOf("") }
    var addressSuggestions by remember { mutableStateOf<List<android.location.Address>>(emptyList()) }
    var selectedAddress by remember { mutableStateOf<String?>(null) }
    var isFindingAddress by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = LocalContext.current
    var submittedQuery by remember { mutableStateOf<String?>(null) }
    var submittedIdentity by remember { mutableStateOf<RetailerOfferIdentity?>(null) }
    var searchRun by remember { mutableIntStateOf(0) }
    var hasSearched by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var catalogProducts by remember { mutableStateOf<List<FirestoreProduct>>(emptyList()) }
    var offers by remember { mutableStateOf<List<RetailerOffer>>(emptyList()) }
    var providerProgress by remember { mutableStateOf<List<RetailerSearchProgress>>(emptyList()) }

    val coordinator = remember { runCatching { RetailerSearchConfiguration.createDefault() }.getOrNull() }

    @SuppressLint("MissingPermission") // Called only after the runtime permission check below.
    fun loadCurrentLocation() {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, context.mainExecutor) { location ->
                if (location == null) locationMessage = "Could not determine location. Enter coordinates manually."
                else {
                    latitudeText = location.latitude.toString()
                    longitudeText = location.longitude.toString()
                    selectedAddress = "Current device location"
                    locationMessage = "Using this device's current location."
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val location = runCatching {
                manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }.getOrNull()
            if (location == null) locationMessage = "Location unavailable. Enter coordinates manually."
            else {
                latitudeText = location.latitude.toString()
                longitudeText = location.longitude.toString()
                selectedAddress = "Last known device location"
                locationMessage = "Using last known device location."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) loadCurrentLocation()
        else locationMessage = "Location permission denied. Enter delivery coordinates manually."
    }

    fun requestCurrentLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) loadCurrentLocation()
        else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun performSearch(rawQuery: String, intendedProduct: RetailerOfferIdentity? = null) {
        val clean = rawQuery.trim()
        query = clean
        if (clean.isBlank()) {
            submittedQuery = null
            submittedIdentity = null
            hasSearched = false
            isLoading = false
            catalogProducts = emptyList()
            offers = emptyList()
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
        providerProgress = emptyList()
        searchRun += 1
        onQueryRecorded(clean)
    }

    LaunchedEffect(deliveryLatitude, deliveryLongitude, deliveryAreaLabel) {
        latitudeText = deliveryLatitude?.toString().orEmpty()
        longitudeText = deliveryLongitude?.toString().orEmpty()
        selectedAddress = deliveryAreaLabel
        locationMessage = deliveryAreaLabel?.let { "Using saved delivery area: $it" }
    }

    LaunchedEffect(initialQuery, initialProductIdentity) {
        if (!initialQuery.isNullOrBlank() &&
            (initialQuery != query || initialProductIdentity != submittedIdentity)
        ) {
            performSearch(initialQuery, initialProductIdentity)
        }
    }

    LaunchedEffect(searchRun, submittedQuery, coordinator) {
        val searchQuery = submittedQuery ?: return@LaunchedEffect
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
        val latitude = latitudeText.toDoubleOrNull()
        val longitude = longitudeText.toDoubleOrNull()
        if (latitude == null || longitude == null ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            providerProgress = listOf(
                RetailerSearchProgress(
                    provider = com.costera.app.data.RetailerProviderDescriptor("quickcommerce_api", "QuickCommerce retailers", true),
                    state = RetailerProviderSearchState.FAILED,
                    message = "Enter valid delivery latitude and longitude."
                )
            )
            isLoading = false
            return@LaunchedEffect
        }
        activeCoordinator.search(
            RetailerSearchRequest(
                query = searchQuery,
                deliveryLocation = com.costera.app.data.RetailerDeliveryLocation(latitude = latitude, longitude = longitude),
                intendedProduct = submittedIdentity
            )
        ).collect { update ->
            providerProgress = providerProgress.filterNot { it.provider.id == update.provider.id } + update
            if (update.batch.catalogProducts.isNotEmpty()) {
                catalogProducts = (catalogProducts + update.batch.catalogProducts).distinctBy { it.id }
            }
            if (update.batch.offers.isNotEmpty()) {
                offers = (offers + update.batch.offers).distinctBy {
                    listOf(
                        it.sourceName,
                        it.retailerName,
                        it.identity.sourceProductId.orEmpty(),
                        it.identity.barcode.orEmpty(),
                        it.sellingPrice?.toString().orEmpty()
                    ).joinToString("|")
                }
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
                onValueChange = { addressQuery = it; addressSuggestions = emptyList(); selectedAddress = null },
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
                        locationMessage = if (matches.isEmpty()) "No matching area found. Try a nearby area or PIN code."
                        else "Choose your delivery area."
                    }
                }
            ) { Text(if (isFindingAddress) "Searching…" else "Find") }
        }
        addressSuggestions.forEach { address ->
            val label = (0..address.maxAddressLineIndex).mapNotNull { index -> address.getAddressLine(index) }.joinToString(", ")
            androidx.compose.material3.TextButton(onClick = {
                latitudeText = address.latitude.toString()
                longitudeText = address.longitude.toString()
                selectedAddress = label
                addressSuggestions = emptyList()
                locationMessage = "Comparing offers near $label"
            }) { Text(label) }
        }
        selectedAddress?.let { Text("Delivery area: $it", style = MaterialTheme.typography.labelMedium) }
        locationMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            ?: Text("Choose a delivery area from the top bar to compare local offers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
            targetState = SearchPresentation(isLoading, hasSearched, catalogProducts, offers, providerProgress),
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
                presentation.loading && presentation.progress.none { it.state == RetailerProviderSearchState.SEARCHING } ->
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
                        if (presentation.progress.isNotEmpty()) {
                            item(key = "provider_heading") { CosteraSectionHeader("Provider status") }
                            items(presentation.progress, key = { it.provider.id }) { status ->
                                ProviderStatusRow(status)
                            }
                        }
                        if (groupedOffers.isNotEmpty()) {
                            item(key = "offers_heading") { CosteraSectionHeader("Matched retailer offers") }
                            items(groupedOffers, key = { group ->
                                group.first().identity.let {
                                    "${it.barcode.orEmpty()}|${it.name}|${it.brand.orEmpty()}|${it.variant.orEmpty()}|${it.category.orEmpty()}|${it.quantity}|${it.unit}"
                                }
                            }) { group ->
                                RetailerOfferGroupCard(group)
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
                                        Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        if (!presentation.loading && groupedOffers.isEmpty() && presentation.products.isEmpty()) {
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

private fun retailerCurrency(value: Double): String =
    "₹" + String.format(java.util.Locale.US, "%.2f", value)

@Composable
internal fun MessagePanel(title: String, detail: String) {
    CosteraEmptyState(title = title, detail = detail)
}
