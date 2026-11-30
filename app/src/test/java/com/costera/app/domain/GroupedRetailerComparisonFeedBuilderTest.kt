package com.costera.app.domain

import com.costera.app.data.RetailerSearchBatch
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupedRetailerComparisonFeedBuilderTest {
    @Test fun groupsSameIdentityAcrossRetailersAndFindsCheapestListedOffer() {
        val blinkit = offer("BlinkIt", "Amul Pasteurized Butter", "Amul", "100 g", 100.0, "g", 82.0, true)
        val zepto = offer("Zepto", "Amul Pasteurized Butter", "Amul", "100.0 g", 100.0, "g", 79.0, true)
        val feed = GroupedRetailerComparisonFeedBuilder.build(RetailerSearchBatch(offers = listOf(blinkit, zepto)))

        assertEquals(1, feed.products.size)
        assertEquals(listOf("Zepto", "BlinkIt"), feed.products.single().retailerOffers.map { it.offer.retailerName })
        assertEquals("Zepto", feed.products.single().cheapestListedOffer?.retailerName)
        assertEquals(790.0, feed.products.single().retailerOffers.first().unitPrice!!, 0.001)
        assertEquals("kg", feed.products.single().retailerOffers.first().unitPriceUnit)
    }

    @Test fun aggregatesAlreadyAccumulatedProviderOffersThroughUiEntryPoint() {
        val feed = GroupedRetailerComparisonFeedBuilder.build(
            confirmedOffers = listOf(
                offer("BlinkIt", "Amul Pasteurized Butter", "Amul", "100 g", 100.0, "g", 82.0),
                offer("Zepto", "Amul Pasteurized Butter", "Amul", "100 g", 100.0, "g", 79.0)
            ),
            unconfirmedListings = listOf(
                offer("Swiggy", "Salted Butter", "Mother Dairy", "100 g", 100.0, "g", 63.0)
            ),
            warnings = listOf("Some retailer listings were unconfirmed.")
        )

        assertEquals(1, feed.products.size)
        assertEquals(2, feed.products.single().retailerOffers.size)
        assertEquals(1, feed.unconfirmedListings.size)
        assertEquals(listOf("Some retailer listings were unconfirmed."), feed.warnings)
    }

    @Test fun separatesDifferentPackBrandsAndVariants() {
        val offers = listOf(
            offer("A", "Amul Pasteurized Butter", "Amul", "100 g", 100.0, "g", 82.0),
            offer("B", "Amul Pasteurized Butter", "Amul", "200 g", 200.0, "g", 140.0),
            offer("C", "Salted Butter", "Mother Dairy", "100 g", 100.0, "g", 63.0),
            offer("D", "Amul Pasteurized Butter", "Amul", "100 g", 100.0, "g", 85.0, variant = "Salted")
        )
        val feed = GroupedRetailerComparisonFeedBuilder.build(RetailerSearchBatch(offers = offers))
        assertEquals(4, feed.products.size)
    }

    @Test fun preservesUnconfirmedListingsSeparatelyAndUnknownFees() {
        val uncertain = offer("BlinkIt", "Salted Butter", "Amul", "200 g", null, null, 135.0)
        val feed = GroupedRetailerComparisonFeedBuilder.build(
            RetailerSearchBatch(unverifiedOffers = listOf(uncertain), warnings = listOf("identity uncertain"))
        )
        assertTrue(feed.products.isEmpty())
        assertEquals(listOf(uncertain), feed.unconfirmedListings)
        assertNull(RetailerOfferCostCalculator.verifiedFinalPayable(uncertain))
        assertNotNull(uncertain.sellingPrice)
    }

    private fun offer(
        retailer: String,
        name: String,
        brand: String,
        pack: String,
        quantity: Double?,
        unit: String?,
        price: Double,
        available: Boolean? = true,
        variant: String? = null
    ) = RetailerOffer(
        retailerName = retailer,
        sourceName = "captured QuickCommerce fixture",
        identity = RetailerOfferIdentity(null, name, brand, variant, "food", pack, quantity, unit),
        sellingPrice = price,
        isAvailable = available,
        estimatedDeliveryMinutes = 8,
        productUrl = "https://merchant.example/product"
    )
}
