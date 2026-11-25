
package com.costera.app.domain

import com.costera.app.model.Product

data class ComparisonResult(
    val cheapestProduct: Product,
    val sortedProducts: List<Product>,
    val highestPrice: Double,
    val savings: Double
)

object ComparisonEngine {

    fun compareProducts(
        products: List<Product>
    ): ComparisonResult? {

        if (products.isEmpty()) return null

        // Filter invalid products
        val validProducts = products.filter {
            it.price >= 0.0 &&
                    it.price.isFinite() &&
                    it.quantity > 0.0 &&
                    it.quantity.isFinite()
        }

        if (validProducts.isEmpty()) return null

        // Compare only identical products
        val first = validProducts.first()

        val matchingProducts = validProducts.filter {
            it.id == first.id &&
                    it.quantity == first.quantity &&
                    it.unit.equals(first.unit, ignoreCase = true)
        }

        // Sort from cheapest to most expensive
        val sorted = matchingProducts.sortedBy { it.price }

        val cheapest = sorted.first()
        val highest = sorted.last().price

        return ComparisonResult(
            cheapestProduct = cheapest,
            sortedProducts = sorted,
            highestPrice = highest,
            savings = highest - cheapest.price
        )
    }
    fun compareAllProducts(
        products: List<Product>
    ): Map<String, ComparisonResult> {

        // Filter out invalid products
        val validProducts = products.filter {
            it.id.isNotBlank() &&
                    it.price >= 0.0 &&
                    it.price.isFinite() &&
                    it.quantity > 0.0 &&
                    it.quantity.isFinite()
        }

        // Group identical products together
        val groups = validProducts.groupBy {
            Triple(
                it.id,
                it.quantity,
                it.unit.lowercase()
            )
        }

        val results = mutableMapOf<String, ComparisonResult>()

        // Compare prices within each product group
        for ((key, offers) in groups) {

            val sorted = offers.sortedBy { it.price }
            val cheapest = sorted.first()
            val highest = sorted.last().price

            val result = ComparisonResult(
                cheapestProduct = cheapest,
                sortedProducts = sorted,
                highestPrice = highest,
                savings = highest - cheapest.price
            )

            val groupKey =
                "${key.first}_${key.second}_${key.third}"

            results[groupKey] = result
        }

        return results
    }

}
