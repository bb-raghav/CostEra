package com.costera.app.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.costera.app.ui.components.DeliveryAreaPicker
import com.costera.app.ui.components.SavedDeliveryArea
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
import com.costera.app.domain.CartComparisonEngine
import com.costera.app.domain.CartItem
import com.costera.app.domain.ComparisonEngine
import com.costera.app.domain.ComparisonResult
import com.costera.app.model.Product
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.ui.components.CosteraBottomBar
import com.costera.app.ui.screens.*
import com.costera.app.ui.theme.CosteraThemeMode

@androidx.camera.core.ExperimentalGetImage
@Composable
fun CosteraNavigation(themeMode: CosteraThemeMode, onThemeModeChange: (CosteraThemeMode) -> Unit) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val locationPrefs = remember { context.getSharedPreferences("costera_delivery_location", android.content.Context.MODE_PRIVATE) }
    var selectedDeliveryArea by remember {
        mutableStateOf(
            locationPrefs.getString("label", null)?.let { label ->
                val lat = locationPrefs.getString("latitude", null)?.toDoubleOrNull()
                val lon = locationPrefs.getString("longitude", null)?.toDoubleOrNull()
                if (lat != null && lon != null) SavedDeliveryArea(label, lat, lon) else null
            }
        )
    }
    val backStack = navController.currentBackStackEntryAsState()
    val destinationRoute = backStack.value?.destination?.route
    val currentRoute = when (destinationRoute) {
        CosteraRoutes.PRODUCT_PATTERN -> CosteraRoutes.SEARCH
        CosteraRoutes.ANALYSIS -> CosteraRoutes.COMPARISON
        else -> destinationRoute
    }
    var selectedProduct by remember { mutableStateOf<FirestoreProduct?>(null) }
    var scannedFoodProduct by remember { mutableStateOf<FoodProductLookup?>(null) }
    var offers by remember { mutableStateOf<List<Product>>(emptyList()) }
    var offersByProduct by remember { mutableStateOf<Map<String, List<Product>>>(emptyMap()) }
    var comparison by remember { mutableStateOf<ComparisonResult?>(null) }
    var offersLoading by remember { mutableStateOf(false) }
    var offersError by remember { mutableStateOf<String?>(null) }
    var cart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var analysisProduct by remember { mutableStateOf<Product?>(null) }
    var searchRequest by remember { mutableStateOf<String?>(null) }
    var searchRequestIdentity by remember { mutableStateOf<RetailerOfferIdentity?>(null) }
    val recentQueries = remember { mutableStateListOf<String>() }
    val recentlyViewed = remember { mutableStateListOf<FirestoreProduct>() }
    val repository = remember { runCatching { ProductRepository() }.getOrNull() }
    val cartOffers = remember(offersByProduct) { offersByProduct.values.flatten().distinctBy { it.id to it.platform } }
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
        navController.navigate(CosteraRoutes.productDetails(product.id))
    }

    Scaffold(
        topBar = {
            DeliveryAreaPicker(selectedArea = selectedDeliveryArea) { area ->
                selectedDeliveryArea = area
                locationPrefs.edit()
                    .putString("label", area.label)
                    .putString("latitude", area.latitude.toString())
                    .putString("longitude", area.longitude.toString())
                    .apply()
            }
        },
        bottomBar = { CosteraBottomBar(currentRoute = currentRoute, onNavigate = ::navigateTab) }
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
                    cartItemCount = cart.sumOf { it.quantity },
                    onSearch = { query -> searchRequest = query; searchRequestIdentity = null; navigateTab(CosteraRoutes.SEARCH) },
                    onScan = { navigateTab(CosteraRoutes.SCAN) },
                    onCart = { navigateTab(CosteraRoutes.CART) },
                    onAnalysis = { navController.navigate(CosteraRoutes.ANALYSIS) },
                    onProductSelected = ::openProduct,
                    onSettings = { navController.navigate(CosteraRoutes.SETTINGS) }
                )
            }
            composable(CosteraRoutes.SEARCH) {
                SearchScreen(
                    initialQuery = searchRequest,
                    recentQueries = recentQueries,
                    onQueryRecorded = ::recordSearch,
                    onProductSelected = ::openProduct,
                    initialProductIdentity = searchRequestIdentity,
                    deliveryLatitude = selectedDeliveryArea?.latitude,
                    deliveryLongitude = selectedDeliveryArea?.longitude,
                    deliveryAreaLabel = selectedDeliveryArea?.label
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
                    onAnalyze = { chosen -> analysisProduct = chosen; navController.navigate(CosteraRoutes.ANALYSIS) },
                    onAlternatives = { product -> searchRequest = product.brand; navigateTab(CosteraRoutes.SEARCH) }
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
                        val productName = foodProduct.productName?.takeIf(String::isNotBlank)
                            ?: foodProduct.genericName.orEmpty()
                        searchRequest = listOfNotNull(
                            foodProduct.brand,
                            productName,
                            foodProduct.variant,
                            foodProduct.quantity
                        ).filter(String::isNotBlank).joinToString(" ")
                        searchRequestIdentity = RetailerOfferIdentity(
                            sourceProductId = null,
                            name = productName,
                            brand = foodProduct.brand,
                            variant = foodProduct.variant,
                            category = foodProduct.category.name,
                            packSizeDescription = foodProduct.quantity,
                            barcode = foodProduct.barcode
                        )
                        navigateTab(CosteraRoutes.SEARCH)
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
