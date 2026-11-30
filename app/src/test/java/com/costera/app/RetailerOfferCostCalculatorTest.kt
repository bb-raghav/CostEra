package com.costera.app

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.domain.RetailerOfferCostCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RetailerOfferCostCalculatorTest {
    @Test
    fun computesFinalPayableOnlyWhenEveryApplicableFeeIsProvided() {
        val offer = offer(
            sellingPrice = 80.0,
            deliveryFee = 10.0,
            platformFee = 4.0,
            handlingFee = 2.0
        )
        assertEquals(96.0, RetailerOfferCostCalculator.verifiedFinalPayable(offer)!!, 0.0)
    }

    @Test
    fun unknownFeeDoesNotBecomeZero() {
        assertNull(
            RetailerOfferCostCalculator.verifiedFinalPayable(
                offer(80.0, deliveryFee = 0.0, platformFee = null, handlingFee = 0.0)
            )
        )
    }

    @Test
    fun providerSellingPriceIsNotDiscountedTwice() {
        val offer = offer(
            sellingPrice = 80.0,
            mrp = 100.0,
            discountAmount = 20.0,
            deliveryFee = 0.0,
            platformFee = 0.0,
            handlingFee = 0.0
        )
        assertEquals(80.0, RetailerOfferCostCalculator.verifiedFinalPayable(offer)!!, 0.0)
    }

    private fun offer(
        sellingPrice: Double,
        mrp: Double? = null,
        discountAmount: Double? = null,
        deliveryFee: Double?,
        platformFee: Double?,
        handlingFee: Double?
    ) = RetailerOffer(
        retailerName = "Zepto",
        sourceName = "test fixture",
        identity = RetailerOfferIdentity("p1", "Milk", "Amul", "Gold", quantity = 1.0, unit = "L"),
        sellingPrice = sellingPrice,
        mrp = mrp,
        discountAmount = discountAmount,
        deliveryFee = deliveryFee,
        platformFee = platformFee,
        handlingFee = handlingFee
    )
}
