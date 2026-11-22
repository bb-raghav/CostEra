
package com.costera.app

import com.costera.app.domain.DeliveryFeeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DeliveryFeeCalculatorTest {

    private val delta = 0.001

    @Test
    fun normalDeliveryAddsAllFees() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 100.0,
            deliveryFee = 25.0,
            platformFee = 5.0,
            handlingFee = 10.0
        )

        assertEquals(140.0, result.finalTotal, delta)
        assertEquals(25.0, result.deliveryFee, delta)
    }

    @Test
    fun freeDeliveryThresholdIsApplied() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 500.0,
            deliveryFee = 40.0,
            freeDeliveryThreshold = 399.0
        )

        assertEquals(0.0, result.deliveryFee, delta)
        assertEquals(500.0, result.finalTotal, delta)
    }

    @Test
    fun deliveryFeeAppliesBelowThreshold() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 300.0,
            deliveryFee = 40.0,
            freeDeliveryThreshold = 399.0
        )

        assertEquals(40.0, result.deliveryFee, delta)
        assertEquals(340.0, result.finalTotal, delta)
    }

    @Test
    fun zeroFeesReturnProductTotal() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 250.0
        )

        assertEquals(250.0, result.finalTotal, delta)
    }

    @Test
    fun platformFeeIsIncluded() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 200.0,
            platformFee = 8.0
        )

        assertEquals(208.0, result.finalTotal, delta)
    }

    @Test
    fun handlingFeeIsIncluded() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 200.0,
            handlingFee = 12.0
        )

        assertEquals(212.0, result.finalTotal, delta)
    }

    @Test
    fun exactThresholdGivesFreeDelivery() {
        val result = DeliveryFeeCalculator.calculate(
            productTotal = 399.0,
            deliveryFee = 30.0,
            freeDeliveryThreshold = 399.0
        )

        assertEquals(0.0, result.deliveryFee, delta)
        assertEquals(399.0, result.finalTotal, delta)
    }

    @Test
    fun negativeDeliveryFeeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DeliveryFeeCalculator.calculate(
                productTotal = 100.0,
                deliveryFee = -10.0
            )
        }
    }

    @Test
    fun negativePlatformFeeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DeliveryFeeCalculator.calculate(
                productTotal = 100.0,
                platformFee = -5.0
            )
        }
    }

    @Test
    fun negativeHandlingFeeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DeliveryFeeCalculator.calculate(
                productTotal = 100.0,
                handlingFee = -5.0
            )
        }
    }

    @Test
    fun negativeProductTotalIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DeliveryFeeCalculator.calculate(
                productTotal = -100.0
            )
        }
    }

    @Test
    fun negativeThresholdIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DeliveryFeeCalculator.calculate(
                productTotal = 100.0,
                freeDeliveryThreshold = -50.0
            )
        }
    }
}
