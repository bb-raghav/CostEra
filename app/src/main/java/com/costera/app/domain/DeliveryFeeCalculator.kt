
package com.costera.app.domain

data class CheckoutResult(
    val productTotal: Double,
    val deliveryFee: Double,
    val platformFee: Double,
    val handlingFee: Double,
    val finalTotal: Double
)

object DeliveryFeeCalculator {

    fun calculate(
        productTotal: Double,
        deliveryFee: Double = 0.0,
        platformFee: Double = 0.0,
        handlingFee: Double = 0.0,
        freeDeliveryThreshold: Double? = null
    ): CheckoutResult {

        // Validate all monetary inputs
        require(productTotal.isFinite() && productTotal >= 0.0)
        require(deliveryFee.isFinite() && deliveryFee >= 0.0)
        require(platformFee.isFinite() && platformFee >= 0.0)
        require(handlingFee.isFinite() && handlingFee >= 0.0)

        require(
            freeDeliveryThreshold == null ||
                    (freeDeliveryThreshold.isFinite() &&
                            freeDeliveryThreshold >= 0.0)
        )

        // Delivery becomes free if threshold is reached
        val actualDeliveryFee =
            if (freeDeliveryThreshold != null &&
                productTotal >= freeDeliveryThreshold) {
                0.0
            } else {
                deliveryFee
            }

        // Final checkout total
        val finalTotal =
            productTotal +
                    actualDeliveryFee +
                    platformFee +
                    handlingFee

        return CheckoutResult(
            productTotal = productTotal,
            deliveryFee = actualDeliveryFee,
            platformFee = platformFee,
            handlingFee = handlingFee,
            finalTotal = finalTotal
        )
    }
}


