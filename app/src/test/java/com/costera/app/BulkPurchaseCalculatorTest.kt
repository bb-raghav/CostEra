
package com.costera.app

import com.costera.app.domain.BulkPurchaseCalculator
import com.costera.app.model.Product
import org.junit.Assert.*
import org.junit.Test

class BulkPurchaseCalculatorTest {

    private val delta = 0.001

    private fun pack(
        quantity: Double,
        unit: String,
        price: Double
    ) = Product(
        id = "atta",
        name = "Aashirvaad Atta",
        brand = "Aashirvaad",
        quantity = quantity,
        unit = unit,
        price = price,
        platform = "Test Platform"
    )

    @Test
    fun bulkPackIsCheaper() {
        val result = BulkPurchaseCalculator.compare(
            individualPack = pack(1.0, "kg", 65.0),
            bulkPack = pack(5.0, "kg", 290.0),
            requiredQuantity = 5.0
        )

        assertEquals("BULK", result.cheaperOption)
        assertEquals(325.0, result.individualTotal, delta)
        assertEquals(290.0, result.bulkTotal, delta)
        assertEquals(35.0, result.savings, delta)
    }

    @Test
    fun individualPacksCanBeCheaper() {
        val result = BulkPurchaseCalculator.compare(
            individualPack = pack(1.0, "kg", 50.0),
            bulkPack = pack(5.0, "kg", 300.0),
            requiredQuantity = 5.0
        )

        assertEquals("INDIVIDUAL", result.cheaperOption)
        assertEquals(50.0, result.savings, delta)
    }

    @Test
    fun equalPricesAreRecognized() {
        val result = BulkPurchaseCalculator.compare(
            individualPack = pack(1.0, "kg", 60.0),
            bulkPack = pack(5.0, "kg", 300.0),
            requiredQuantity = 5.0
        )

        assertEquals("EQUAL", result.cheaperOption)
        assertEquals(0.0, result.savings, delta)
    }

    @Test
    fun gramsAndKilogramsAreCompatible() {
        val result = BulkPurchaseCalculator.compare(
            individualPack = pack(500.0, "g", 40.0),
            bulkPack = pack(2.0, "kg", 140.0),
            requiredQuantity = 2.0
        )

        assertEquals(4, result.individualPackCount)
        assertEquals(1, result.bulkPackCount)
        assertEquals("BULK", result.cheaperOption)
    }

    @Test
    fun requiredQuantityRoundsUpToWholePacks() {
        val result = BulkPurchaseCalculator.compare(
            individualPack = pack(1.0, "kg", 65.0),
            bulkPack = pack(5.0, "kg", 290.0),
            requiredQuantity = 6.0
        )

        assertEquals(6, result.individualPackCount)
        assertEquals(2, result.bulkPackCount)
    }

    @Test
    fun incompatibleUnitsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BulkPurchaseCalculator.compare(
                individualPack = pack(500.0, "g", 40.0),
                bulkPack = pack(2.0, "l", 140.0),
                requiredQuantity = 2.0
            )
        }
    }

    @Test
    fun zeroRequiredQuantityIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BulkPurchaseCalculator.compare(
                individualPack = pack(1.0, "kg", 65.0),
                bulkPack = pack(5.0, "kg", 290.0),
                requiredQuantity = 0.0
            )
        }
    }

    @Test
    fun negativePriceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BulkPurchaseCalculator.compare(
                individualPack = pack(1.0, "kg", -65.0),
                bulkPack = pack(5.0, "kg", 290.0),
                requiredQuantity = 5.0
            )
        }
    }

    @Test
    fun bulkPackMustBeLarger() {
        assertThrows(IllegalArgumentException::class.java) {
            BulkPurchaseCalculator.compare(
                individualPack = pack(5.0, "kg", 290.0),
                bulkPack = pack(1.0, "kg", 65.0),
                requiredQuantity = 5.0
            )
        }
    }

    @Test
    fun differentProductsAreRejected() {
        val rice = pack(5.0, "kg", 290.0).copy(
            name = "Basmati Rice",
            brand = "Another Brand"
        )

        assertThrows(IllegalArgumentException::class.java) {
            BulkPurchaseCalculator.compare(
                individualPack = pack(1.0, "kg", 65.0),
                bulkPack = rice,
                requiredQuantity = 5.0
            )
        }
    }
}
