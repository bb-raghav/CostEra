
package com.costera.app

import com.costera.app.domain.DiscountCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DiscountCalculatorTest {

    private val delta = 0.001

    @Test
    fun percentageDiscountIsCalculated() {
        val result = DiscountCalculator.calculate(
            originalPrice = 500.0,
            discountPercent = 10.0
        )

        assertEquals(50.0, result.productDiscount, delta)
        assertEquals(450.0, result.finalPrice, delta)
    }

    @Test
    fun fixedCouponIsApplied() {
        val result = DiscountCalculator.calculate(
            originalPrice = 500.0,
            couponAmount = 100.0
        )

        assertEquals(100.0, result.couponDiscount, delta)
        assertEquals(400.0, result.finalPrice, delta)
    }

    @Test
    fun discountAndCouponWorkTogether() {
        val result = DiscountCalculator.calculate(
            originalPrice = 500.0,
            discountPercent = 10.0,
            couponAmount = 30.0
        )

        assertEquals(50.0, result.productDiscount, delta)
        assertEquals(30.0, result.couponDiscount, delta)
        assertEquals(420.0, result.finalPrice, delta)
    }

    @Test
    fun couponRequiresMinimumOrder() {
        val result = DiscountCalculator.calculate(
            originalPrice = 300.0,
            couponAmount = 50.0,
            minimumOrder = 500.0
        )

        assertEquals(0.0, result.couponDiscount, delta)
        assertEquals(300.0, result.finalPrice, delta)
    }

    @Test
    fun couponAppliesAtMinimumOrder() {
        val result = DiscountCalculator.calculate(
            originalPrice = 500.0,
            couponAmount = 50.0,
            minimumOrder = 500.0
        )

        assertEquals(450.0, result.finalPrice, delta)
    }

    @Test
    fun maximumCouponLimitIsRespected() {
        val result = DiscountCalculator.calculate(
            originalPrice = 1000.0,
            couponAmount = 200.0,
            maximumCouponDiscount = 100.0
        )

        assertEquals(100.0, result.couponDiscount, delta)
        assertEquals(900.0, result.finalPrice, delta)
    }

    @Test
    fun finalPriceNeverBecomesNegative() {
        val result = DiscountCalculator.calculate(
            originalPrice = 100.0,
            couponAmount = 500.0
        )

        assertEquals(100.0, result.couponDiscount, delta)
        assertEquals(0.0, result.finalPrice, delta)
    }

    @Test
    fun zeroDiscountKeepsOriginalPrice() {
        val result = DiscountCalculator.calculate(
            originalPrice = 500.0
        )

        assertEquals(0.0, result.productDiscount, delta)
        assertEquals(0.0, result.couponDiscount, delta)
        assertEquals(500.0, result.finalPrice, delta)
    }

    @Test
    fun hundredPercentDiscountMakesPriceZero() {
        val result = DiscountCalculator.calculate(
            originalPrice = 500.0,
            discountPercent = 100.0
        )

        assertEquals(500.0, result.productDiscount, delta)
        assertEquals(0.0, result.finalPrice, delta)
    }

    @Test
    fun negativePriceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DiscountCalculator.calculate(
                originalPrice = -100.0
            )
        }
    }

    @Test
    fun invalidDiscountPercentageIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DiscountCalculator.calculate(
                originalPrice = 500.0,
                discountPercent = 120.0
            )
        }
    }

    @Test
    fun negativeCouponIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DiscountCalculator.calculate(
                originalPrice = 500.0,
                couponAmount = -20.0
            )
        }
    }
}
