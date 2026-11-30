package com.costera.app.ui.screens

import com.costera.app.domain.GroupedRetailerListing
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRetailerFilterTest {
    @Test
    fun noSelectedFilterKeepsEveryRetailer() {
        val offers = listOf(offer("Amazon"), offer("BlinkIt"), offer("Zepto"))

        assertEquals(offers, filterRetailerOffers(offers, null))
    }

    @Test
    fun selectedRetailerFiltersOffersAndGroupedListings() {
        val amazon = offer("Amazon")
        val blinkit = offer("BlinkIt")
        val offers = listOf(amazon, blinkit)
        val listings = offers.map { GroupedRetailerListing(it, unitPrice = null, unitPriceUnit = null) }

        assertEquals(listOf(amazon), filterRetailerOffers(offers, "Amazon"))
        assertEquals(listOf(amazon), filterGroupedRetailerListings(listings, "Amazon").map { it.offer })
    }

    private fun offer(retailer: String) = RetailerOffer(
        retailerName = retailer,
        sourceName = "Fixture",
        identity = RetailerOfferIdentity(
            sourceProductId = "same-product",
            name = "Pasteurized Butter 100 g",
            brand = "Amul",
            variant = "Pasteurized",
            packSizeDescription = "100 g"
        ),
        sellingPrice = 35.0
    )
}
