
package com.costera.app.domain

import com.costera.app.model.Product
import kotlin.math.ceil

data class BulkPurchaseResult(
    val productName: String,
    val requiredQuantity: Double,
    val standardUnit: String,
    val individualPackCount: Int,
    val bulkPackCount: Int,
    val individualTotal: Double,
    val bulkTotal: Double,
    val savings: Double,
    val cheaperOption: String
)

object BulkPurchaseCalculator {

    private fun unitCategory(unit: String): String =
        when (unit.trim().lowercase()) {
            "kg", "g" -> "kg"
            "l", "ml" -> "l"
            "piece" -> "piece"
            else -> throw IllegalArgumentException(
                "Unsupported unit: $unit"
            )
        }

    private fun standardQuantity(product: Product): Double {
        require(product.quantity > 0.0 && product.quantity.isFinite())
        require(product.price >= 0.0 && product.price.isFinite())

        return when (product.unit.trim().lowercase()) {
            "kg", "l", "piece" -> product.quantity
            "g", "ml" -> product.quantity / 1000.0
            else -> throw IllegalArgumentException(
                "Unsupported unit: ${product.unit}"
            )
        }
    }

    fun compare(
        individualPack: Product,
        bulkPack: Product,
        requiredQuantity: Double
    ): BulkPurchaseResult {

        require(requiredQuantity > 0.0 && requiredQuantity.isFinite())

        require(
            individualPack.name.equals(bulkPack.name, ignoreCase = true) &&
                    individualPack.brand.equals(bulkPack.brand, ignoreCase = true)
        ) {
            "Both packs must be the same product and brand"
        }

        val individualCategory = unitCategory(individualPack.unit)
        val bulkCategory = unitCategory(bulkPack.unit)

        require(individualCategory == bulkCategory) {
            "Incompatible measurement units"
        }

        val individualQuantity = standardQuantity(individualPack)
        val bulkQuantity = standardQuantity(bulkPack)

        require(bulkQuantity > individualQuantity) {
            "Bulk pack must be larger than individual pack"
        }

        // Round up to whole packs to meet the required quantity
        val individualCountDouble =
            ceil(requiredQuantity / individualQuantity)
        val bulkCountDouble =
            ceil(requiredQuantity / bulkQuantity)

        require(
            individualCountDouble.isFinite() &&
                    bulkCountDouble.isFinite() &&
                    individualCountDouble <= Int.MAX_VALUE &&
                    bulkCountDouble <= Int.MAX_VALUE
        ) {
            "Required pack count is too large"
        }

        val individualCount = individualCountDouble.toInt()
        val bulkCount = bulkCountDouble.toInt()

        val individualTotal =
            individualCount * individualPack.price
        val bulkTotal =
            bulkCount * bulkPack.price

        require(individualTotal.isFinite() && bulkTotal.isFinite()) {
            "Calculated total is too large"
        }

        val savings = kotlin.math.abs(
            individualTotal - bulkTotal
        )

        val cheaperOption = when {
            bulkTotal < individualTotal -> "BULK"
            individualTotal < bulkTotal -> "INDIVIDUAL"
            else -> "EQUAL"
        }

        return BulkPurchaseResult(
            productName = individualPack.name,
            requiredQuantity = requiredQuantity,
            standardUnit = individualCategory,
            individualPackCount = individualCount,
            bulkPackCount = bulkCount,
            individualTotal = individualTotal,
            bulkTotal = bulkTotal,
            savings = savings,
            cheaperOption = cheaperOption
        )
    }
}
