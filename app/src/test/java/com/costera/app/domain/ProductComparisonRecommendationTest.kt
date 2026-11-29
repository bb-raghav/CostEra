package com.costera.app.domain

import com.costera.app.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductComparisonRecommendationTest {
    private fun offer(platform: String, quantity: Double, unit: String, price: Double) =
        Product("tea", "Tea", "Brand", quantity, unit, price, platform)

    @Test fun identifiesListedAndUnitPriceRecommendationsSeparately() {
        val offers = listOf(offer("small", 100.0, "g", 20.0), offer("bulk", 500.0, "g", 80.0))
        val result = ComparisonEngine.compareProducts(offers)!!
        val recommendation = ProductComparisonRecommendationBuilder.from(result, offers)
        assertEquals("small", recommendation.cheapestListedOffer?.platform)
        assertEquals("bulk", recommendation.bestUnitPriceOffer?.platform)
    }

    @Test fun checkoutAndOfflineRecommendationsRemainUnavailableWithoutData() {
        val offers = listOf(offer("a", 250.0, "g", 40.0))
        val result = ComparisonEngine.compareProducts(offers)
        val recommendation = ProductComparisonRecommendationBuilder.from(result, offers)
        assertNull(recommendation.finalPayableOffer)
        assertNull(recommendation.offlineOffer)
        assertNull(recommendation.basketAdjustedOffer)
    }

    @Test fun emptyComparisonHasNoRecommendation() {
        val recommendation = ProductComparisonRecommendationBuilder.from(null)
        assertNull(recommendation.cheapestListedOffer)
        assertNull(recommendation.bestUnitPriceOffer)
    }
}
