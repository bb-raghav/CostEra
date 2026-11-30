package com.costera.app

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetailerOfferPriceValidationTest {
    @Test
    fun acceptsUnknownPriceButDoesNotTurnItIntoZero() {
        assertTrue(offer(sellingPrice = null).isWellFormed())
    }

    @Test
    fun rejectsZeroAndNegativeSellingPrices() {
        assertFalse(offer(sellingPrice = 0.0).isWellFormed())
        assertFalse(offer(sellingPrice = -1.0).isWellFormed())
    }

    @Test
    fun rejectsZeroAndNegativeMrpButAllowsKnownZeroFees() {
        assertFalse(offer(sellingPrice = 10.0, mrp = 0.0).isWellFormed())
        assertFalse(offer(sellingPrice = 10.0, mrp = -1.0).isWellFormed())
        assertTrue(offer(sellingPrice = 10.0, deliveryFee = 0.0).isWellFormed())
    }

    private fun offer(
        sellingPrice: Double?,
        mrp: Double? = null,
        deliveryFee: Double? = null
    ) = RetailerOffer(
        retailerName = "Retailer",
        sourceName = "Fixture",
        identity = RetailerOfferIdentity(
            sourceProductId = "product-1",
            name = "Milk",
            brand = "Brand"
        ),
        sellingPrice = sellingPrice,
        mrp = mrp,
        deliveryFee = deliveryFee
    )
}
