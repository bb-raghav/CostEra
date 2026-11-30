package com.costera.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductMatchingServiceTest {
    private fun identity(
        name: String = "Amul Gold Full Cream Milk",
        brand: String? = "Amul",
        variant: String? = "Gold Full Cream",
        packSize: String? = null,
        quantity: Double? = 1000.0,
        unit: String? = "ml",
        barcode: String? = null
    ) = ProductIdentity(
        name = name,
        brand = brand,
        variant = variant,
        packSize = packSize,
        quantity = quantity,
        unit = unit,
        barcode = barcode
    )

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

    @Test fun amulButterDifferentBrandCannotBeExact() {
        val result = ProductMatchingService.match(
            ProductIdentity("Amul Pasteurized Butter", "Amul", quantity = 100.0, unit = "g"),
            ProductIdentity("Salted Butter", "Mother Dairy", quantity = 100.0, unit = "g")
        )
        assertTrue(result.category != ProductMatchCategory.EXACT_MATCH)
    }

    @Test fun amulButterDifferentPackCannotBeExact() {
        val result = ProductMatchingService.match(
            ProductIdentity("Amul Pasteurized Butter", "Amul", packSize = "100.0 g", quantity = 100.0, unit = "g"),
            ProductIdentity("Amul Pasteurized Butter", "Amul", packSize = "200 g", quantity = 200.0, unit = "g")
        )
        assertEquals(ProductMatchCategory.DIFFERENT_PACK_SIZE, result.category)
    }

    @Test fun normalizesRepeatedBrandPrefixesPunctuationAndEquivalentPackText() {
        val result = ProductMatchingService.match(
            identity(
                name = "Amul Amul Lactose Free Milk",
                variant = "Lactose-Free",
                packSize = "250ml",
                quantity = 250.0,
                unit = "ml"
            ),
            identity(
                name = "Amul Lactose-Free Milk",
                variant = "lactose free",
                packSize = "250 ml",
                quantity = 250.0,
                unit = "ml"
            )
        )

        assertEquals(ProductMatchCategory.EXACT_MATCH, result.category)
    }

    @Test fun tetraPackCartonAndPouchDescriptorsDoNotSplitSameFormulationAndPack() {
        val base = identity(
            name = "Amul Lactose Free Milk Tetra Pack",
            variant = "Lactose Free",
            packSize = "250 ml",
            quantity = 250.0,
            unit = "ml"
        )
        val carton = base.copy(name = "Amul Lactose-Free Milk Carton")
        val pouch = base.copy(name = "Lactose Free Milk Pouch")

        assertEquals(ProductMatchCategory.EXACT_MATCH, ProductMatchingService.match(base, carton).category)
        assertEquals(ProductMatchCategory.EXACT_MATCH, ProductMatchingService.match(base, pouch).category)
    }

    @Test fun conflictingStructuredQuantityPreventsExactMatchEvenWhenPackTextMatches() {
        val result = ProductMatchingService.match(
            identity(name = "Amul Lactose Free Milk", packSize = "250 ml", quantity = 250.0, unit = "ml"),
            identity(name = "Amul Lactose Free Milk", packSize = "250 ml", quantity = 500.0, unit = "ml")
        )

        assertEquals(ProductMatchCategory.DIFFERENT_PACK_SIZE, result.category)
    }

    @Test fun packagingCountDoesNotCollapseDifferentPackConfigurations() {
        val multiPack = ProductMatchingService.match(
            identity(name = "Amul Lactose Free Milk", packSize = "2 x 250 ml", quantity = 500.0, unit = "ml"),
            identity(name = "Amul Lactose Free Milk", packSize = "500ml", quantity = 500.0, unit = "ml")
        )

        assertEquals(ProductMatchCategory.DIFFERENT_PACK_SIZE, multiPack.category)
    }

    @Test fun productStrengthMeasurementsRemainMeaningfulWhenPackSizeIsKnown() {
        val result = ProductMatchingService.match(
            identity(
                name = "Amul Protein Milk 20 g Protein 250 ml",
                variant = null,
                packSize = "250 ml",
                quantity = 250.0,
                unit = "ml"
            ),
            identity(
                name = "Amul Protein Milk 10 g Protein 250ml",
                variant = null,
                packSize = "250ml",
                quantity = 250.0,
                unit = "ml"
            )
        )

        assertTrue(result.category != ProductMatchCategory.EXACT_MATCH)
    }

    @Test fun similarNamesWithMissingFormulationEvidenceRemainUnconfirmed() {
        val result = ProductMatchingService.match(
            identity(name = "Amul Lactose Free Milk", variant = null, packSize = "250 ml"),
            identity(name = "Amul Lactose Milk", variant = null, packSize = "250ml")
        )

        assertEquals(ProductMatchCategory.SIMILAR_PRODUCT, result.category)
    }

    @Test fun normalizedPackDescriptionsCanMatchButVariantConflictCannot() {
        val samePack = ProductMatchingService.match(
            ProductIdentity("Amul Pasteurized Butter", "Amul", packSize = "100.0 g"),
            ProductIdentity("Amul Pasteurized Butter", "Amul", packSize = "100 g")
        )
        assertEquals(ProductMatchCategory.EXACT_MATCH, samePack.category)

        val conflict = ProductMatchingService.match(
            ProductIdentity("Amul Pasteurized Butter", "Amul", variant = "Pasteurized", packSize = "100 g"),
            ProductIdentity("Amul Pasteurized Butter", "Amul", variant = "Salted", packSize = "100 g")
        )
        assertEquals(ProductMatchCategory.INCOMPATIBLE, conflict.category)
    }
}