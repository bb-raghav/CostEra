
package com.costera.app

import com.costera.app.domain.PriceCalculator
import com.costera.app.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceCalculatorTest {

    @Test
    fun calculateUnitPrice_correctlyNormalizesLitres() {
        val product = Product(
            id = "P001",
            name = "Milk",
            brand = "Amul",
            quantity = 2.0,
            unit = "L",
            price = 130.0,
            platform = "Flipkart"
        )

        val result = PriceCalculator.calculateUnitPrice(product)

        assertEquals(0.065, result, 0.0001)
    }

    @Test
    fun findCheapest_returnsLowestUnitPrice() {
        val products = listOf(
            Product("1", "Milk", "Amul", 1.0, "L", 68.0, "Amazon"),
            Product("2", "Milk", "Amul", 2.0, "L", 130.0, "Flipkart"),
            Product("3", "Milk", "Amul", 0.5, "L", 36.0, "Local Store")
        )

        val result = PriceCalculator.findCheapest(products)

        assertEquals("2", result?.id)
    }

    @Test
    fun findCheapest_returnsNullForEmptyList() {
        val result = PriceCalculator.findCheapest(emptyList())

        assertNull(result)
    }
}
