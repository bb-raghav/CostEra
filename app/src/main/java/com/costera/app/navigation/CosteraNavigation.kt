package com.costera.app.navigation

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.costera.app.ui.theme.CosteraGraphiteBackground
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import com.costera.app.ui.components.DeliveryAreaPicker
import com.costera.app.data.DeliveryAreaStore
import com.costera.app.model.DeliveryArea
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.costera.app.data.FirestoreProduct
import com.costera.app.data.FoodProductLookup
import com.costera.app.data.ProductRepository
import com.costera.app.data.ProductDiscoveryRepository
import com.costera.app.data.DemoProductCatalog
import com.costera.app.data.ProductDiscoveryResult
import com.costera.app.domain.CartComparisonEngine
import com.costera.app.domain.CartItem
import com.costera.app.domain.ComparisonEngine
import com.costera.app.domain.ComparisonResult
import com.costera.app.model.Product
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.ui.components.CosteraBottomBar
import com.costera.app.ui.screens.*
import com.costera.app.ui.theme.CosteraThemeMode

private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@androidx.camera.core.ExperimentalGetImage
@Composable
fun CosteraNavigation(themeMode: CosteraThemeMode, onThemeModeChange: (CosteraThemeMode) -> Unit) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val deliveryAreaStore = remember(context) { DeliveryAreaStore(context) }
    var selectedDeliveryArea by remember(deliveryAreaStore) { mutableStateOf<DeliveryArea?>(null) }
    var deliveryLocationInitialized by remember(deliveryAreaStore) { mutableStateOf(false) }

    LaunchedEffect(deliveryAreaStore) {
        selectedDeliveryArea = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            deliveryAreaStore.load()
        }
        deliveryLocationInitialized = true
    }

    fun selectDeliveryArea(area: DeliveryArea) {
        if (!area.hasValidCoordinates) return
        val selected = area.copy(label = area.label.trim())
        deliveryAreaStore.save(selected)
        selectedDeliveryArea = selected
    }
    val backStack = navController.currentBackStackEntryAsState()
    val destinationRoute = backStack.value?.destination?.route
    val currentRoute = when (destinationRoute) {
        CosteraRoutes.PRODUCT_PATTERN -> CosteraRoutes.SEARCH
        CosteraRoutes.ANALYSIS -> CosteraRoutes.COMPARISON
        else -> destinationRoute
    }
    val darkAppearance = currentRoute == CosteraRoutes.HOME ||
        currentRoute == CosteraRoutes.CATALOGUE || when (themeMode) {
        CosteraThemeMode.DARK -> true
        CosteraThemeMode.LIGHT -> false
        CosteraThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        val activity = view.context.findActivity()
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkAppearance
                isAppearanceLightNavigationBars = !darkAppearance
            }
        }
    }
    var selectedProduct by remember { mutableStateOf<FirestoreProduct?>(null) }
    var scannedFoodProduct by remember { mutableStateOf<FoodProductLookup?>(null) }
    var offers by remember { mutableStateOf<List<Product>>(emptyList()) }
    var offersByProduct by remember { mutableStateOf<Map<String, List<Product>>>(emptyMap()) }
    var comparison by remember { mutableStateOf<ComparisonResult?>(null) }
    var offersLoading by remember { mutableStateOf(false) }
    var offersError by remember { mutableStateOf<String?>(null) }
    var cart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var retailerCartProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var analysisProduct by remember { mutableStateOf<Product?>(null) }
    var searchRequest by remember { mutableStateOf<String?>(null) }
    var searchRequestIdentity by remember { mutableStateOf<RetailerOfferIdentity?>(null) }
    var searchRequestShouldDiscover by remember { mutableStateOf(true) }
    val productDiscoveryRepository = remember { ProductDiscoveryRepository() }
    var productDiscoveryQuery by remember { mutableStateOf("") }
    var productDiscoveryRun by remember { mutableIntStateOf(0) }
    var productDiscoveryResult by remember { mutableStateOf<ProductDiscoveryResult?>(null) }
    var productDiscoveryLoading by remember { mutableStateOf(false) }
    val recentQueries = remember { mutableStateListOf<String>() }
    val recentlyViewed = remember { mutableStateListOf<FirestoreProduct>() }
    val repository = remember { runCatching { ProductRepository() }.getOrNull() }
    var catalogProducts by remember { mutableStateOf(DemoProductCatalog.products) }
    var catalogLoading by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var catalogRetry by remember { mutableIntStateOf(0) }
    var recentRetailerOffers by remember { mutableStateOf<List<com.costera.app.model.RetailerOffer>>(emptyList()) }

    LaunchedEffect(repository, catalogRetry) {
        catalogLoading = true
        catalogError = null
        if (repository == null) {
            catalogLoading = false
            catalogError = "The Costera catalog is not configured in this build."
        } else {
            val deferred = CompletableDeferred<List<FirestoreProduct>>(currentCoroutineContext()[Job])
            repository.getProducts(
                onSuccess = { deferred.complete(it) },
                onError = { deferred.completeExceptionally(it) }
            )
            runCatching { deferred.await() }
                .onSuccess { products ->
                    catalogProducts = DemoProductCatalog.mergeWithFirestore(products)
                    catalogLoading = false
                }
                .onFailure { error ->
                    catalogProducts = DemoProductCatalog.mergeWithFirestore(emptyList())
                    catalogError = error.localizedMessage ?: "The catalog could not be loaded."
                    catalogLoading = false
                }
        }
    }

    fun retryCatalog() { catalogRetry += 1 }

    fun requestProductDiscovery(query: String) {
        val clean = query.trim().take(120)
        if (clean.isBlank()) return
        productDiscoveryQuery = clean
        productDiscoveryResult = null
        productDiscoveryLoading = true
        productDiscoveryRun += 1
    }

    LaunchedEffect(productDiscoveryRun) {
        if (productDiscoveryRun == 0 || productDiscoveryQuery.isBlank()) return@LaunchedEffect
        val requestedQuery = productDiscoveryQuery
        val requestedRun = productDiscoveryRun
        val result = runCatching { productDiscoveryRepository.search(requestedQuery) }
        if (requestedRun == productDiscoveryRun && requestedQuery == productDiscoveryQuery) {
            productDiscoveryResult = result.getOrElse {
                ProductDiscoveryResult(
                    query = requestedQuery,
                    curatedProducts = emptyList(),
                    providers = com.costera.app.data.OpenFactsDatabase.entries.map { source ->
                        com.costera.app.data.ProductDiscoveryProviderResult(
                            source = source,
                            products = emptyList(),
                            errorMessage = "Product discovery is temporarily unavailable.",
                            fetchedAtEpochMillis = System.currentTimeMillis()
                        )
                    },
                    curatedCatalogError = "The curated catalogue could not be searched."
                )
            }
            productDiscoveryLoading = false
        }
    }

    val cartOffers = remember(offersByProduct, retailerCartProducts) {
        (offersByProduct.values.flatten() + retailerCartProducts).distinctBy { it.id to it.platform }
    }
    val cartResults = remember(cart, cartOffers) {
        runCatching {
            if (cart.isEmpty()) emptyList()
            else CartComparisonEngine.compareCarts(cart, cartOffers, emptyMap())
        }.getOrDefault(emptyList())
    }

    fun recordSearch(query: String) {
        recentQueries.removeAll { it.equals(query, ignoreCase = true) }
        recentQueries.add(0, query)
        while (recentQueries.size > 6) recentQueries.removeAt(recentQueries.lastIndex)
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun loadOffers(product: FirestoreProduct) {
        selectedProduct = product
        if (product.catalogueType == "curated_demo") {
            offers = emptyList()
            comparison = null
            offersError = null
            offersLoading = false
            return
        }
        offers = offersByProduct[product.id].orEmpty()
        comparison = ComparisonEngine.compareProducts(offers)
        offersError = null
        offersLoading = true
        val repo = repository
        if (repo == null) {
            offersLoading = false
            offersError = "Firebase is not configured for this build."
            return
        }
        runCatching {
            repo.getOffersForProduct(product.id, onSuccess = { found ->
                offers = found
                offersByProduct = offersByProduct + (product.id to found)
                comparison = ComparisonEngine.compareProducts(found)
                offersLoading = false
            }, onError = { error ->
                offersError = error.localizedMessage ?: "Could not load offers."
                offersLoading = false
            })
        }.onFailure { error ->
            offersError = error.localizedMessage ?: "Could not load offers."
            offersLoading = false
        }
    }

    fun openProduct(product: FirestoreProduct) {
        recentlyViewed.removeAll { it.id == product.id }
        recentlyViewed.add(0, product)
        while (recentlyViewed.size > 6) recentlyViewed.removeAt(recentlyViewed.lastIndex)
        loadOffers(product)
        navController.navigate(CosteraRoutes.productDetails(product.id)) {
            launchSingleTop = true
        }
    }

    Scaffold(
        containerColor = if (currentRoute == CosteraRoutes.HOME || currentRoute == CosteraRoutes.CATALOGUE) {
            CosteraGraphiteBackground
        } else MaterialTheme.colorScheme.background,
        topBar = {
            if (currentRoute != CosteraRoutes.HOME) {
                if (currentRoute == CosteraRoutes.CATALOGUE) {
                    com.costera.app.ui.theme.CostEraTheme(darkTheme = true) {
                        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
                            DeliveryAreaPicker(
                                selectedArea = selectedDeliveryArea,
                                onAreaSelected = ::selectDeliveryArea,
                                enabled = deliveryLocationInitialized
                            )
                        }
                    }
                } else {
                    DeliveryAreaPicker(
                        selectedArea = selectedDeliveryArea,
                        onAreaSelected = ::selectDeliveryArea,
                        enabled = deliveryLocationInitialized
                    )
                }
            }
        },
        bottomBar = {
            CosteraBottomBar(
                currentRoute = currentRoute,
                onNavigate = ::navigateTab,
                darkStyle = currentRoute == CosteraRoutes.HOME || currentRoute == CosteraRoutes.CATALOGUE
            )
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = CosteraRoutes.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(230)) + slideInHorizontally(tween(230)) { it / 28 } },
            exitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -it / 32 } },
            popEnterTransition = { fadeIn(tween(210)) + slideInHorizontally(tween(210)) { -it / 28 } },
            popExitTransition = { fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { it / 32 } }
        ) {
            composable(CosteraRoutes.HOME) {
                HomeScreen(
                    recentQueries = recentQueries,
                    recentlyViewed = recentlyViewed,
                    catalogProducts = catalogProducts,
                    recentRetailerOffers = recentRetailerOffers,
                    cartItemCount = cart.sumOf { it.quantity },
                    deliveryArea = selectedDeliveryArea,
                    deliveryLocationLoading = !deliveryLocationInitialized,
                    onDeliveryAreaSelected = ::selectDeliveryArea,
                    onOpenCatalogue = { category ->
                        navController.navigate(CosteraRoutes.catalogue(category)) { launchSingleTop = true }
                    },
                    onSearch = { query ->
                        searchRequest = query
                        searchRequestIdentity = null
                        searchRequestShouldDiscover = true
                        navigateTab(CosteraRoutes.SEARCH)
                    },
                    onScan = { navigateTab(CosteraRoutes.SCAN) },
                    onCart = { navigateTab(CosteraRoutes.CART) },
                    onAnalysis = { navController.navigate(CosteraRoutes.ANALYSIS) { launchSingleTop = true } },
                    onProductSelected = ::openProduct,
                    onOfferSelected = { offer ->
                        searchRequest = offer.identity.name
                        searchRequestIdentity = offer.identity
                        searchRequestShouldDiscover = false
                        navigateTab(CosteraRoutes.SEARCH)
                    },
                    onSettings = { navController.navigate(CosteraRoutes.SETTINGS) { launchSingleTop = true } }
                )
            }
            composable(CosteraRoutes.CATALOGUE, arguments = listOf(
                navArgument("category") { type = NavType.StringType; defaultValue = "" }
            )) { entry ->
                CatalogueScreen(
                    products = catalogProducts,
                    isLoading = catalogLoading,
                    loadError = catalogError,
                    repository = repository,
                    retailerOffers = recentRetailerOffers,
                    initialCategory = entry.arguments?.getString("category"),
                    onRetry = ::retryCatalog,
                    onProductSelected = ::openProduct,
                    discoveryResult = productDiscoveryResult,
                    discoveryLoading = productDiscoveryLoading,
                    onDiscoveryQuery = ::requestProductDiscovery,
                    onDiscoveredProductSelected = { product ->
                        searchRequest = product.retailerSearchQuery()
                        searchRequestIdentity = product.toRetailerOfferIdentity()
                        searchRequestShouldDiscover = false
                        navigateTab(CosteraRoutes.SEARCH)
                    },
                    onSearchQuery = { query ->
                        searchRequest = query
                        searchRequestIdentity = null
                        searchRequestShouldDiscover = true
                        navigateTab(CosteraRoutes.SEARCH)
                    },
                    onOfferSelected = { offer ->
                        searchRequest = offer.identity.name
                        searchRequestIdentity = offer.identity
                        searchRequestShouldDiscover = false
                        navigateTab(CosteraRoutes.SEARCH)
                    }
                )
            }
            composable(CosteraRoutes.SEARCH) {
                SearchScreen(
                    initialQuery = searchRequest,
                    recentQueries = recentQueries,
                    onQueryRecorded = ::recordSearch,
                    onProductSelected = ::openProduct,
                    initialProductIdentity = searchRequestIdentity,
                    initialQueryShouldDiscover = searchRequestShouldDiscover,
                    productDiscovery = productDiscoveryResult,
                    productDiscoveryQuery = productDiscoveryQuery,
                    productDiscoveryLoading = productDiscoveryLoading,
                    onProductDiscoveryRequested = ::requestProductDiscovery,
                    onDiscoveredProductSelected = { product ->
                        searchRequest = product.retailerSearchQuery()
                        searchRequestIdentity = product.toRetailerOfferIdentity()
                        searchRequestShouldDiscover = false
                    },
                    onRetailerOffersChanged = { offers ->
                        recentRetailerOffers = offers
                    },
                    onAddToBasket = { group ->
                        val mapped = com.costera.app.domain.RetailerOfferCartMapper.toProducts(group)
                        if (mapped.isNotEmpty()) {
                            val productId = com.costera.app.domain.RetailerOfferCartMapper.cartProductId(group.identity)
                            val existing = cart.firstOrNull { it.productId == productId }
                            cart = if (existing == null) cart + CartItem(productId, 1)
                            else cart.map { if (it.productId == productId) it.copy(quantity = it.quantity + 1) else it }
                            retailerCartProducts = (retailerCartProducts.filterNot { it.id == productId } + mapped)
                            navigateTab(CosteraRoutes.CART)
                        }
                    },
                    deliveryArea = selectedDeliveryArea,
                    deliveryLocationInitialized = deliveryLocationInitialized,
                    onDeliveryAreaSelected = ::selectDeliveryArea
                )
            }
            composable(
                route = CosteraRoutes.PRODUCT_PATTERN,
                arguments = listOf(navArgument("productId") { type = NavType.StringType }),
                deepLinks = listOf(navDeepLink { uriPattern = "costera://product/{productId}" })
            ) { entry ->
                val routeProductId = entry.arguments?.getString("productId")
                LaunchedEffect(routeProductId) {
                    if (selectedProduct?.id != routeProductId && !routeProductId.isNullOrBlank()) {
                        repository?.getProducts(
                            onSuccess = { products -> products.firstOrNull { it.id == routeProductId }?.let { loadOffers(it) } },
                            onError = { offersError = it.localizedMessage ?: "Product could not be loaded." }
                        )
                    }
                }
                ProductDetailsScreen(
                    product = selectedProduct,
                    offers = offers,
                    isLoading = offersLoading,
                    errorMessage = offersError,
                    onCompare = { navigateTab(CosteraRoutes.COMPARISON) },
                    onAddToCart = { chosen ->
                        val existing = cart.firstOrNull { it.productId == chosen.id }
                        cart = if (existing == null) cart + CartItem(chosen.id, 1) else cart
                        navigateTab(CosteraRoutes.CART)
                    },
                    onAnalyze = { chosen ->
                        analysisProduct = chosen
                        navController.navigate(CosteraRoutes.ANALYSIS) { launchSingleTop = true }
                    },
                    onAlternatives = { product -> searchRequest = product.brand; navigateTab(CosteraRoutes.SEARCH) },
                    onCompareOnline = { product ->
                        searchRequest = com.costera.app.domain.RetailerSearchQueryBuilder.build(
                            name = product.name,
                            brand = product.brand,
                            variant = product.variant,
                            packSize = product.packSizeDescription ?: "${product.quantity} ${product.unit}".takeIf { product.quantity > 0.0 && product.unit.isNotBlank() }
                        )
                        searchRequestIdentity = RetailerOfferIdentity(
                            sourceProductId = product.sourceProductId ?: product.id,
                            name = product.name,
                            brand = product.brand,
                            variant = product.variant,
                            category = product.category,
                            packSizeDescription = product.packSizeDescription ?: "${product.quantity} ${product.unit}",
                            quantity = product.quantity,
                            unit = product.unit,
                            barcode = product.barcode
                        )
                        searchRequestShouldDiscover = false
                        navigateTab(CosteraRoutes.SEARCH)
                    }
                )
            }
            composable(CosteraRoutes.FOOD_PRODUCT_DETAILS) {
                ProductDetailsScreen(
                    product = null,
                    offers = emptyList(),
                    isLoading = false,
                    errorMessage = null,
                    onCompare = {},
                    onAddToCart = {},
                    onAnalyze = {},
                    onAlternatives = {},
                    foodProduct = scannedFoodProduct,
                    onSearchRetailers = { foodProduct ->
                        searchRequestShouldDiscover = false
                        val productName = foodProduct.productName?.takeIf(String::isNotBlank)
                            ?: foodProduct.genericName.orEmpty()
                        searchRequest = com.costera.app.domain.RetailerSearchQueryBuilder.build(
                            name = productName,
                            brand = foodProduct.brand,
                            variant = foodProduct.variant,
                            packSize = foodProduct.quantity
                        )
                        val parsedPack = com.costera.app.domain.ProductPackSizeParser.parse(
                            quantity = null,
                            unit = null,
                            description = foodProduct.quantity
                        )
                        searchRequestIdentity = RetailerOfferIdentity(
                            sourceProductId = null,
                            name = productName,
                            brand = foodProduct.brand,
                            variant = foodProduct.variant,
                            category = foodProduct.category.name,
                            packSizeDescription = foodProduct.quantity,
                            quantity = parsedPack?.quantity,
                            unit = parsedPack?.unit,
                            barcode = foodProduct.barcode
                        )
                        navigateTab(CosteraRoutes.SEARCH)
                    },
                    onScanAnother = {
                        navController.navigate(CosteraRoutes.SCAN) {
                            popUpTo(CosteraRoutes.SCAN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(CosteraRoutes.COMPARISON) {
                ComparisonScreen(comparison, offersLoading, offersError, offers)
            }
            composable(CosteraRoutes.CART) {
                CartScreen(
                    cart = cart,
                    offers = cartOffers,
                    results = cartResults,
                    onQuantityChange = { id, quantity ->
                        cart = if (quantity <= 0) cart.filterNot { it.productId == id }
                        else cart.map { if (it.productId == id) it.copy(quantity = quantity) else it }
                    },
                    onRemove = { id -> cart = cart.filterNot { it.productId == id } },
                    onSearch = { searchRequest = null; searchRequestIdentity = null; navigateTab(CosteraRoutes.SEARCH) },
                    onCompareBasket = { navigateTab(CosteraRoutes.BASKET_COMPARISON) }
                )
            }
            composable(CosteraRoutes.BASKET_COMPARISON) {
                BasketComparisonScreen(cartResults, offersLoading, offersError)
            }
            composable(CosteraRoutes.SCAN) {
                ScannerScreen(
                    onManualSearch = { searchRequest = null; searchRequestIdentity = null; navigateTab(CosteraRoutes.SEARCH) },
                    onBarcodeScanned = { result ->
                        navController.currentBackStackEntry?.savedStateHandle?.apply {
                            set("barcode_value", result.value)
                            set("barcode_format", result.format.name)
                        }
                    },
                    onProductFound = { foodProduct ->
                        scannedFoodProduct = foodProduct
                        navController.navigate(CosteraRoutes.FOOD_PRODUCT_DETAILS) { launchSingleTop = true }
                    }
                )
            }
            composable(CosteraRoutes.ANALYSIS) {
                PurchaseAnalysisScreen(analysisProduct) { searchRequest = null; searchRequestIdentity = null; navigateTab(CosteraRoutes.SEARCH) }
            }
            composable(CosteraRoutes.SETTINGS) {
                SettingsScreen(themeMode = themeMode, onThemeModeChange = onThemeModeChange)
            }
        }
    }
}
