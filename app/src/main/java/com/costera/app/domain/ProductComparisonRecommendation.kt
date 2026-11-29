package com.costera.app.domain

import com.costera.app.model.Product

/**
 * UI-ready recommendations derived only from existing offer data.
 * Final payable/offline/basket-aware results stay null until providers supply those facts.
 */
data class ProductComparisonRecommendation(
    val cheapestListedOffer: Product?,
    val bestUnitPriceOffer: Product?,
    val finalPayableOffer: Product? = null,
    val offlineOffer: Product? = null,
    val basketAdjustedOffer: Product? = null
)

object ProductComparisonRecommendationBuilder {
    fun from(result: ComparisonResult?, allOffers: List<Product> = result?.sortedProducts.orEmpty()): ProductComparisonRecommendation {
        if (result == null) return ProductComparisonRecommendation(null, null)
        val bestUnit = allOffers.mapNotNull { offer ->
            runCatching { offer to PriceCalculator.calculateStandardUnitPrice(offer) }.getOrNull()
        }.minByOrNull { it.second }?.first
        return ProductComparisonRecommendation(
            cheapestListedOffer = result.cheapestProduct,
            bestUnitPriceOffer = bestUnit
        )
    }
}
