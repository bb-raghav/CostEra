package com.costera.app.domain

import com.costera.app.model.RetailerOffer

/**
 * Returns a payable amount only when the provider supplied all applicable fees.
 * Selling price is already the provider's discounted price, so no discount is
 * applied a second time.
 */
object RetailerOfferCostCalculator {
    fun verifiedFinalPayable(offer: RetailerOffer): Double? {
        if (!offer.hasCompleteFeeInformation) return null
        val sellingPrice = offer.sellingPrice ?: return null
        val deliveryFee = offer.deliveryFee ?: return null
        val platformFee = offer.platformFee ?: return null
        val handlingFee = offer.handlingFee ?: return null
        if (listOf(sellingPrice, deliveryFee, platformFee, handlingFee).any {
                !it.isFinite() || it < 0.0
            }) return null

        return DeliveryFeeCalculator.calculate(
            productTotal = sellingPrice,
            deliveryFee = deliveryFee,
            platformFee = platformFee,
            handlingFee = handlingFee
        ).finalTotal
    }
}
