package com.costera.app

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.domain.RetailerOfferRanking
import org.junit.Assert.assertEquals
import org.junit.Test

class RetailerOfferRankingTest {
    @Test
    fun ranksByListedPriceWithoutAssumingUnknownFeesAreZero() {
        val offers = listOf(
            offer("Lowest listed", listed = 5.0, feesKnown = false),
            offer("Higher listed", listed = 90.0, feesKnown = true, delivery = 10.0),
            offer("Middle listed", listed = 80.0, feesKnown = true, delivery = 2.0)
        )

        val ranked = RetailerOfferRanking.rankOffers(offers)

        assertEquals(listOf("Lowest listed", "Middle listed", "Higher listed"), ranked.map { it.retailerName })
    }

    private fun offer(
        retailer: String,
        listed: Double,
        feesKnown: Boolean,
        delivery: Double = 0.0
    ) = RetailerOffer(
        retailerName = retailer,
        sourceName = "test fixture",
        identity = RetailerOfferIdentity(
            sourceProductId = retailer,
            name = "Tea",
            brand = "Brand",
            variant = "Original",
            category = "food",
            quantity = 500.0,
            unit = "g"
        ),
        sellingPrice = listed,
        deliveryFee = if (feesKnown) delivery else null,
        platformFee = if (feesKnown) 0.0 else null,
        handlingFee = if (feesKnown) 0.0 else null
    )
}
