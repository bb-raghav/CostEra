
package com.costera.app.domain

import com.costera.app.model.Product

object PriceCalculator {

    fun calculateUnitPrice(product: Product): Double {

        val normalizedQuantity = when (product.unit.lowercase()) {
            "kg" -> product.quantity * 1000
            "g" -> product.quantity
            "l" -> product.quantity * 1000
            "ml" -> product.quantity
            "piece" -> product.quantity
            else -> throw IllegalArgumentException(
                "Unsupported unit: ${product.unit}"
            )
        }

        return product.price / normalizedQuantity
    }

    fun findCheapest(products: List<Product>): Product? {

        if (products.isEmpty()) return null

        return products.minByOrNull {
            calculateUnitPrice(it)
        }
    }

    fun calculateStandardUnitPrice(product: Product): Double {

        require(product.quantity > 0.0 && product.quantity.isFinite()) {
            "Quantity must be positive and finite"
        }

        require(product.price >= 0.0 && product.price.isFinite()) {
            "Price must be non-negative and finite"
        }

        val standardQuantity = when (product.unit.lowercase()) {
            "kg" -> product.quantity
            "g" -> product.quantity / 1000.0
            "l" -> product.quantity
            "ml" -> product.quantity / 1000.0
            "piece" -> product.quantity
            else -> throw IllegalArgumentException(
                "Unsupported unit: ${product.unit}"
            )
        }

        return product.price / standardQuantity
    }

    fun findBestValuePack(
        products: List<Product>
    ): Product? {

        val validProducts = products.filter {
            it.name.isNotBlank() &&
                    it.brand.isNotBlank() &&
                    it.quantity > 0.0 &&
                    it.quantity.isFinite() &&
                    it.price >= 0.0 &&
                    it.price.isFinite()
        }

        if (validProducts.isEmpty()) return null

        val first = validProducts.first()

        fun unitCategory(unit: String): String =
            when (unit.lowercase()) {
                "kg", "g" -> "mass"
                "l", "ml" -> "volume"
                "piece" -> "count"
                else -> "unsupported"
            }

        val category = unitCategory(first.unit)
        if (category == "unsupported") return null

        val matching = validProducts.filter {
            it.name.equals(first.name, ignoreCase = true) &&
                    it.brand.equals(first.brand, ignoreCase = true) &&
                    unitCategory(it.unit) == category
        }

        return matching.minByOrNull {
            calculateStandardUnitPrice(it)
        }
    }
}
