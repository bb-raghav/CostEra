
package com.costera.app.data

data class LiveOffer(
    val productId: String = "",
    val productName: String = "",
    val brand: String = "",
    val platform: String = "",
    val quantity: Double = 0.0,
    val unit: String = "",
    val price: Double = 0.0,
    val mrp: Double? = null,
    val available: Boolean = false,
    val productUrl: String = "",
    val imageUrl: String = "",
    val pincode: String = "",
    val updatedAt: String = "",
    val source: String = "",
    val isSampleData: Boolean = false
)

data class OfferSearchResult(
    val query: String = "",
    val pincode: String = "",
    val offers: List<LiveOffer> = emptyList(),
    val failedPlatforms: List<String> = emptyList()
)
