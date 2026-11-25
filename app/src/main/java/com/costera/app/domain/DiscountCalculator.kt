
package com.costera.app.domain

import kotlin.math.min

data class DiscountResult(
    val originalPrice: Double,
    val productDiscount: Double,
    val couponDiscount: Double,
    val finalPrice: Double
)

object DiscountCalculator {

    fun calculate(
        originalPrice: Double,
        discountPercent: Double = 0.0,
        couponAmount: Double = 0.0,
        minimumOrder: Double = 0.0,
        maximumCouponDiscount: Double? = null
    ): DiscountResult {

        require(originalPrice.isFinite() && originalPrice >= 0.0)
        require(discountPercent.isFinite() && discountPercent in 0.0..100.0)
        require(couponAmount.isFinite() && couponAmount >= 0.0)
        require(minimumOrder.isFinite() && minimumOrder >= 0.0)
        require(
            maximumCouponDiscount == null ||
                    (maximumCouponDiscount.isFinite() &&
                            maximumCouponDiscount >= 0.0)
        )

        // Apply the product discount first
        val productDiscount =
            originalPrice * discountPercent / 100.0

        val discountedPrice =
            (originalPrice - productDiscount).coerceAtLeast(0.0)

        // Check coupon eligibility
        val couponEligible = originalPrice >= minimumOrder

        // Apply coupon without exceeding the remaining price
        val couponDiscount = if (couponEligible) {
            min(
                discountedPrice,
                min(
                    couponAmount,
                    maximumCouponDiscount ?: couponAmount
                )
            )
        } else {
            0.0
        }

        return DiscountResult(
            originalPrice = originalPrice,
            productDiscount = productDiscount,
            couponDiscount = couponDiscount,
            finalPrice = discountedPrice - couponDiscount
        )
    }
}


