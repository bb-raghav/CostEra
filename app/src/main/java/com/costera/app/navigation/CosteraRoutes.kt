package com.costera.app.navigation

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object CosteraRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val CATALOGUE = "catalogue?category={category}"
    fun catalogue(category: String? = null): String =
        "catalogue?category=" + java.net.URLEncoder.encode(category.orEmpty(), StandardCharsets.UTF_8.toString())
    const val SCAN = "scan"
    const val COMPARISON = "comparison"
    const val CART = "cart"
    const val PRODUCT_PATTERN = "product/{productId}"
    const val FOOD_PRODUCT_DETAILS = "food-product-details"
    const val ANALYSIS = "analysis"
    const val SETTINGS = "settings"
    const val BASKET_COMPARISON = "basket-comparison"

    fun productDetails(productId: String): String =
        "product/" + URLEncoder.encode(productId, StandardCharsets.UTF_8.toString())
}
