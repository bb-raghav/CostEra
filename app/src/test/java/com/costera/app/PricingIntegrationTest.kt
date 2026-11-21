
package com.costera.app

import com.costera.app.domain.CartComparisonEngine
import com.costera.app.domain.CartItem
import com.costera.app.domain.PlatformCharges
import com.costera.app.domain.DiscountCalculator
import com.costera.app.domain.DeliveryFeeCalculator
import com.costera.app.domain.PurchaseWorthinessCalculator
import com.costera.app.domain.PurchaseVerdict
import com.costera.app.model.Product
import org.junit.Assert.*
import org.junit.Test

class PricingIntegrationTest {

    private val delta = 0.001

    private fun product(
        id: String,
        price: Double,
        platform: String
    ) = Product(
        id = id,
        name = id,
        brand = "Test",
        quantity = 1.0,
        unit = "piece",
        price = price,
        platform = platform
    )

    @Test
    fun discountAndDeliveryProduceCorrectTotal() {
        val discount = DiscountCalculator.calculate(
            originalPrice = 500.0,
            discountPercent = 10.0,
            couponAmount = 30.0
        )

        val checkout = DeliveryFeeCalculator.calculate(
            productTotal = discount.finalPrice,
            deliveryFee = 30.0,
            platformFee = 5.0,
            handlingFee = 10.0
        )

        assertEquals(420.0, discount.finalPrice, delta)
        assertEquals(465.0, checkout.finalTotal, delta)
    }

    @Test
    fun cartComparisonUsesDiscountsAndFees() {
        val cart = listOf(
            CartItem("salt", 1),
            CartItem("atta", 1)
        )

        val offers = listOf(
            product("salt", 30.0, "Blinkit"),
            product("atta", 300.0, "Blinkit"),
            product("salt", 28.0, "Zepto"),
            product("atta", 290.0, "Zepto")
        )

        val charges = mapOf(
            "Blinkit" to PlatformCharges(
                deliveryFee = 20.0,
                discountPercent = 10.0
            ),
            "Zepto" to PlatformCharges(
                deliveryFee = 50.0
            )
        )

        val results = CartComparisonEngine.compareCarts(
            cart, offers, charges
        )

        val cheapest =
            CartComparisonEngine.findCheapestCompleteCart(results)

        assertEquals("Blinkit", cheapest?.platform)
        assertEquals(317.0, cheapest!!.finalTotal, delta)
    }

    @Test
    fun finalCheckoutCanBeEvaluatedForWorthiness() {
        val discounted = DiscountCalculator.calculate(
            originalPrice = 350.0,
            discountPercent = 10.0
        )

        val checkout = DeliveryFeeCalculator.calculate(
            productTotal = discounted.finalPrice,
            deliveryFee = 10.0
        )

        val worthiness = PurchaseWorthinessCalculator.evaluate(
            currentPrice = checkout.finalTotal,
            referencePrice = 400.0,
            budget = 350.0
        )

        assertEquals(325.0, checkout.finalTotal, delta)
        assertEquals(PurchaseVerdict.GOOD_DEAL, worthiness.verdict)
    }

    @Test
    fun unavailableProductsCannotWinCartComparison() {
        val cart = listOf(
            CartItem("milk", 1),
            CartItem("atta", 1)
        )

        val offers = listOf(
            product("milk", 60.0, "Blinkit"),
            product("milk", 65.0, "Zepto"),
            product("atta", 290.0, "Zepto")
        )

        val results = CartComparisonEngine.compareCarts(
            cart, offers, emptyMap()
        )

        val cheapest =
            CartComparisonEngine.findCheapestCompleteCart(results)

        assertEquals("Zepto", cheapest?.platform)
    }

    @Test
    fun couponAndFreeDeliveryCanWorkTogether() {
        val discount = DiscountCalculator.calculate(
            originalPrice = 600.0,
            couponAmount = 50.0,
            minimumOrder = 500.0
        )

        val checkout = DeliveryFeeCalculator.calculate(
            productTotal = discount.finalPrice,
            deliveryFee = 40.0,
            freeDeliveryThreshold = 500.0
        )

        assertEquals(550.0, discount.finalPrice, delta)
        assertEquals(0.0, checkout.deliveryFee, delta)
        assertEquals(550.0, checkout.finalTotal, delta)
    }
}
