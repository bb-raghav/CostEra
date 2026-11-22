
package com.costera.app

import com.costera.app.domain.ComparisonEngine
import com.costera.app.model.Product
import org.junit.Assert.*
import org.junit.Test

class ComparisonEngineTest {

    @Test
    fun cheapestProductTest() {
        val products = listOf(
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 280.0, "Blinkit"),
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 275.0, "Zepto"),
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 290.0, "Instamart")
        )

        val result = ComparisonEngine.compareProducts(products)

        assertNotNull(result)
        assertEquals("Zepto", result!!.cheapestProduct.platform)
        assertEquals(15.0, result.savings, 0.001)
    }

    @Test
    fun emptyProductListTest() {
        val result = ComparisonEngine.compareProducts(emptyList())
        assertNull(result)
    }

    @Test
    fun differentProductsAreNotCompared() {
        val products = listOf(
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 280.0, "Blinkit"),
            Product("milk1000", "Amul Milk", "Amul",
                1.0, "l", 60.0, "Zepto")
        )

        val result = ComparisonEngine.compareProducts(products)

        assertNotNull(result)
        assertEquals("Blinkit", result!!.cheapestProduct.platform)
        assertEquals(1, result.sortedProducts.size)
    }

    @Test
    fun invalidPricesAreIgnored() {
        val products = listOf(
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", -50.0, "Zepto"),
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 280.0, "Blinkit")
        )

        val result = ComparisonEngine.compareProducts(products)

        assertNotNull(result)
        assertEquals("Blinkit", result!!.cheapestProduct.platform)
    }

    @Test
    fun multipleProductsAreComparedSeparately() {
        val products = listOf(
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 280.0, "Blinkit"),
            Product("butter500", "Amul Butter", "Amul",
                500.0, "g", 275.0, "Zepto"),
            Product("milk1000", "Amul Milk", "Amul",
                1.0, "l", 68.0, "Blinkit"),
            Product("milk1000", "Amul Milk", "Amul",
                1.0, "l", 65.0, "Zepto")
        )

        val results = ComparisonEngine.compareAllProducts(products)

        assertEquals(2, results.size)

        val butter = results["butter500_500.0_g"]
        val milk = results["milk1000_1.0_l"]

        assertNotNull(butter)
        assertNotNull(milk)

        assertEquals("Zepto", butter!!.cheapestProduct.platform)
        assertEquals("Zepto", milk!!.cheapestProduct.platform)
    }
}
