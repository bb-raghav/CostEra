
package com.costera.app.domain

import com.costera.app.model.Product

data class CartItem(
    val productId: String,
    val quantity: Int
)

data class PlatformCharges(
    val deliveryFee: Double = 0.0,
    val platformFee: Double = 0.0,
    val handlingFee: Double = 0.0,
    val freeDeliveryThreshold: Double? = null,
    val discountPercent: Double = 0.0,
    val couponAmount: Double = 0.0,
    val minimumOrder: Double = 0.0,
    val maximumCouponDiscount: Double? = null
)

data class CartResult(
    val platform: String,
    val subtotal: Double,
    val discount: Double,
    val deliveryFee: Double,
    val platformFee: Double,
    val handlingFee: Double,
    val finalTotal: Double,
    val missingProductIds: List<String>,
    val isComplete: Boolean
)

object CartComparisonEngine {

    fun compareCarts(
        cart: List<CartItem>,
        offers: List<Product>,
        platformCharges: Map<String, PlatformCharges>
    ): List<CartResult> {

        require(cart.isNotEmpty()) {
            "Cart must not be empty"
        }

        require(cart.all {
            it.productId.isNotBlank() && it.quantity > 0
        }) {
            "Cart items must have valid IDs and quantities"
        }

        require(cart.map { it.productId }.distinct().size == cart.size) {
            "Duplicate cart product IDs are not supported"
        }

        val validOffers = offers.filter {
            it.id.isNotBlank() &&
                    it.price.isFinite() &&
                    it.price >= 0.0 &&
                    it.quantity.isFinite() &&
                    it.quantity > 0.0 &&
                    it.platform.isNotBlank()
        }

        val platforms = (
                platformCharges.keys + validOffers.map { it.platform }
                ).distinct().sorted()

        return platforms.map { platform ->

            val platformOffers = validOffers.filter {
                it.platform == platform
            }

            val missing = mutableListOf<String>()
            var subtotal = 0.0

            for (item in cart) {
                // Same ID must represent the same product/pack.
                val matching = platformOffers.filter {
                    it.id == item.productId
                }

                val cheapest = matching.minByOrNull {
                    it.price
                }

                if (cheapest == null) {
                    missing.add(item.productId)
                } else {
                    subtotal += cheapest.price * item.quantity
                }
            }

            val charges = platformCharges[platform]
                ?: PlatformCharges()

            val discounted = DiscountCalculator.calculate(
                originalPrice = subtotal,
                discountPercent = charges.discountPercent,
                couponAmount = charges.couponAmount,
                minimumOrder = charges.minimumOrder,
                maximumCouponDiscount =
                    charges.maximumCouponDiscount
            )

            val checkout = DeliveryFeeCalculator.calculate(
                productTotal = discounted.finalPrice,
                deliveryFee = charges.deliveryFee,
                platformFee = charges.platformFee,
                handlingFee = charges.handlingFee,
                freeDeliveryThreshold =
                    charges.freeDeliveryThreshold
            )

            CartResult(
                platform = platform,
                subtotal = subtotal,
                discount = discounted.productDiscount +
                        discounted.couponDiscount,
                deliveryFee = checkout.deliveryFee,
                platformFee = checkout.platformFee,
                handlingFee = checkout.handlingFee,
                finalTotal = checkout.finalTotal,
                missingProductIds = missing,
                isComplete = missing.isEmpty()
            )
        }.sortedWith(
            compareByDescending<CartResult> { it.isComplete }
                .thenBy { it.finalTotal }
                .thenBy { it.platform }
        )
    }

    // Only complete carts qualify as the cheapest full cart.
    fun findCheapestCompleteCart(
        results: List<CartResult>
    ): CartResult? {
        return results
            .filter { it.isComplete }
            .minByOrNull { it.finalTotal }
    }
}


