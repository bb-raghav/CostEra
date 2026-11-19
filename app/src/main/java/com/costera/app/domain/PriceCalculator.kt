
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
}
