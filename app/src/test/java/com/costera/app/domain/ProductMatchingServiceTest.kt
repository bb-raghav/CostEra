package com.costera.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductMatchingServiceTest {
    private fun identity(
        name: String = "Amul Gold Full Cream Milk",
        brand: String? = "Amul",
        variant: String? = "Gold Full Cream",
        quantity: Double? = 1000.0,
        unit: String? = "ml",
        barcode: String? = null
    ) = ProductIdentity(name, brand, variant, quantity = quantity, unit = unit, barcode = barcode)

    @Test fun exactMatch() {
        val result = ProductMatchingService.match(identity(barcode = "123"), identity(barcode = "123"))
        assertEquals(ProductMatchCategory.EXACT_MATCH, result.category)
        assertEquals(1.0, result.confidence, 0.0)
    }

    @Test fun sameProductDifferentPackSize() {
        val result = ProductMatchingService.match(identity(), identity(quantity = 500.0))
        assertEquals(ProductMatchCategory.DIFFERENT_PACK_SIZE, result.category)
    }

    @Test fun differentBrandsAreOnlySimilar() {
        val result = ProductMatchingService.match(identity(), identity(brand = "Mother Dairy"))
        assertEquals(ProductMatchCategory.SIMILAR_PRODUCT, result.category)
        assertTrue(result.explanation.contains("brands differ"))
    }

    @Test fun differentVariantsAreIncompatible() {
        val result = ProductMatchingService.match(identity(), identity(variant = "Slim and Trim"))
        assertEquals(ProductMatchCategory.INCOMPATIBLE, result.category)
    }

    @Test fun missingIdentityDataDoesNotBecomeExact() {
        val result = ProductMatchingService.match(
            identity(brand = null, variant = null, quantity = null, unit = null),
            identity(brand = null, variant = null, quantity = null, unit = null)
        )
        assertEquals(ProductMatchCategory.SIMILAR_PRODUCT, result.category)
    }

    @Test fun incompatibleMeasurementUnitsAreRejected() {
        val result = ProductMatchingService.match(
            identity(quantity = 1.0, unit = "kg"),
            identity(quantity = 1.0, unit = "litre")
        )
        assertEquals(ProductMatchCategory.INCOMPATIBLE, result.category)
    }

    @Test fun equivalentMassUnitsCanMatch() {
        val result = ProductMatchingService.match(
            identity(quantity = 1.0, unit = "kg"),
            identity(quantity = 1000.0, unit = "g")
        )
        assertEquals(ProductMatchCategory.EXACT_MATCH, result.category)
    }
}