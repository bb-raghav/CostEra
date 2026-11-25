
package com.costera.app

import com.costera.app.domain.CartComparisonEngine
import com.costera.app.domain.CartItem
import com.costera.app.domain.PlatformCharges
import com.costera.app.model.Product
import org.junit.Assert.*
import org.junit.Test

class CartComparisonEngineTest {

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
    fun cheapestCompleteCartIsSelected() {
        val cart = listOf(
            CartItem("salt", 1),
            CartItem("atta", 1)
        )

        val offers = listOf(
            product("salt", 28.0, "Blinkit"),
            product("atta", 290.0, "Blinkit"),
            product("salt", 26.0, "Zepto"),
            product("atta", 280.0, "Zepto")
        )

        val charges = mapOf(
            "Blinkit" to PlatformCharges(deliveryFee = 20.0),
            "Zepto" to PlatformCharges(deliveryFee = 40.0)
        )

        val results = CartComparisonEngine.compareCarts(
            cart, offers, charges
        )

        val cheapest =
            CartComparisonEngine.findCheapestCompleteCart(results)

        assertEquals("Blinkit", cheapest?.platform)
        assertEquals(338.0, cheapest!!.finalTotal, delta)
    }

    @Test
    fun missingProductsMakeCartIncomplete() {
        val cart = listOf(
            CartItem("salt", 1),
            CartItem("atta", 1)
        )

        val offers = listOf(
            product("salt", 28.0, "Blinkit"),
            product("salt", 26.0, "Zepto"),
            product("atta", 280.0, "Zepto")
        )

        val results = CartComparisonEngine.compareCarts(
            cart, offers, emptyMap()
        )

        val blinkit = results.first { it.platform == "Blinkit" }

        assertFalse(blinkit.isComplete)
        assertEquals(listOf("atta"), blinkit.missingProductIds)
    }

    @Test
    fun quantitiesAreMultipliedCorrectly() {
        val cart = listOf(CartItem("salt", 3))
        val offers = listOf(
            product("salt", 28.0, "Blinkit")
        )

        val results = CartComparisonEngine.compareCarts(
            cart, offers, emptyMap()
        )

        assertEquals(84.0, results.first().subtotal, delta)
    }

    @Test
    fun discountsAndFeesAreIncluded() {
        val cart = listOf(CartItem("atta", 1))
        val offers = listOf(
            product("atta", 500.0, "Blinkit")
        )

        val charges = mapOf(
            "Blinkit" to PlatformCharges(
                deliveryFee = 30.0,
                platformFee = 5.0,
                handlingFee = 10.0,
                discountPercent = 10.0,
                couponAmount = 30.0
            )
        )

        val result = CartComparisonEngine.compareCarts(
            cart, offers, charges
        ).first()

        assertEquals(80.0, result.discount, delta)
        assertEquals(465.0, result.finalTotal, delta)
    }

    @Test
    fun incompleteCartCannotWin() {
        val cart = listOf(
            CartItem("salt", 1),
            CartItem("atta", 1)
        )

        val offers = listOf(
            product("salt", 10.0, "Blinkit"),
            product("salt", 28.0, "Zepto"),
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
    fun emptyCartIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            CartComparisonEngine.compareCarts(
                emptyList(),
                emptyList(),
                emptyMap()
            )
        }
    }

    @Test
    fun invalidCartQuantityIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            CartComparisonEngine.compareCarts(
                listOf(CartItem("salt", 0)),
                emptyList(),
                emptyMap()
            )
        }
    }

    @Test
    fun duplicateCartItemsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            CartComparisonEngine.compareCarts(
                listOf(
                    CartItem("salt", 1),
                    CartItem("salt", 2)
                ),
                emptyList(),
                emptyMap()
            )
        }
    }

    @Test
    fun freeDeliveryThresholdWorks() {
        val cart = listOf(CartItem("atta", 1))
        val offers = listOf(
            product("atta", 500.0, "Blinkit")
        )

        val charges = mapOf(
            "Blinkit" to PlatformCharges(
                deliveryFee = 40.0,
                freeDeliveryThreshold = 399.0
            )
        )

        val result = CartComparisonEngine.compareCarts(
            cart, offers, charges
        ).first()

        assertEquals(0.0, result.deliveryFee, delta)
        assertEquals(500.0, result.finalTotal, delta)
    }

    @Test
    fun noCompleteCartReturnsNull() {
        val cart = listOf(
            CartItem("salt", 1),
            CartItem("atta", 1)
        )

        val offers = listOf(
            product("salt", 28.0, "Blinkit"),
            product("atta", 290.0, "Zepto")
        )

        val results = CartComparisonEngine.compareCarts(
            cart, offers, emptyMap()
        )

        assertNull(
            CartComparisonEngine.findCheapestCompleteCart(results)
        )
    }
}
