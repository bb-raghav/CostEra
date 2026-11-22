
package com.costera.app

import com.costera.app.domain.PriceCalculator
import com.costera.app.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StandardUnitPriceTest {

    private fun product(
        price: Double,
        quantity: Double,
        unit: String
    ) = Product(
        id = "test-product",
        name = "Test Product",
        brand = "Test",
        quantity = quantity,
        unit = unit,
        price = price,
        platform = "Test Platform"
    )

    @Test
    fun gramsConvertToPricePerKg() {
        val result = PriceCalculator.calculateStandardUnitPrice(
            product(80.0, 500.0, "g")
        )
        assertEquals(160.0, result, 0.001)
    }

    @Test
    fun kilogramsUsePricePerKg() {
        val result = PriceCalculator.calculateStandardUnitPrice(
            product(290.0, 5.0, "kg")
        )
        assertEquals(58.0, result, 0.001)
    }

    @Test
    fun millilitresConvertToPricePerLitre() {
        val result = PriceCalculator.calculateStandardUnitPrice(
            product(120.0, 500.0, "ml")
        )
        assertEquals(240.0, result, 0.001)
    }

    @Test
    fun litresUsePricePerLitre() {
        val result = PriceCalculator.calculateStandardUnitPrice(
            product(180.0, 2.0, "l")
        )
        assertEquals(90.0, result, 0.001)
    }

    @Test
    fun piecesUsePricePerPiece() {
        val result = PriceCalculator.calculateStandardUnitPrice(
            product(60.0, 6.0, "piece")
        )
        assertEquals(10.0, result, 0.001)
    }

    @Test
    fun zeroQuantityIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PriceCalculator.calculateStandardUnitPrice(
                product(100.0, 0.0, "kg")
            )
        }
    }

    @Test
    fun negativePriceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PriceCalculator.calculateStandardUnitPrice(
                product(-50.0, 1.0, "kg")
            )
        }
    }

    @Test
    fun unsupportedUnitIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PriceCalculator.calculateStandardUnitPrice(
                product(100.0, 1.0, "box")
            )
        }
    }

    @Test
    fun largerPackCanOfferBetterValue() {
        val products = listOf(
            Product(
                "salt500", "Tata Salt", "Tata",
                500.0, "g", 16.0, "Blinkit"
            ),
            Product(
                "salt1000", "Tata Salt", "Tata",
                1.0, "kg", 28.0, "Zepto"
            ),
            Product(
                "salt2000", "Tata Salt", "Tata",
                2.0, "kg", 54.0, "Instamart"
            )
        )

        val best = PriceCalculator.findBestValuePack(products)

        assertEquals("salt2000", best?.id)
    }
}
