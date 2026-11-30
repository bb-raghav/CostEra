package com.costera.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RetailerSearchQueryBuilderTest {
    @Test fun doesNotRepeatBrandAlreadyInProductName() {
        assertEquals(
            "Amul Pasteurized Butter 100 g",
            RetailerSearchQueryBuilder.build(
                name = "Amul Pasteurized Butter",
                brand = "Amul",
                variant = null,
                packSize = "100.0 g"
            )
        )
    }

    @Test fun prefixesBrandWhenNameDoesNotContainIt() {
        assertEquals(
            "Amul Butter 100 g",
            RetailerSearchQueryBuilder.build("Butter", "Amul", null, "100.0 g")
        )
    }

    @Test fun retainsVariantAndBarcodeIsNotPartOfTextQuery() {
        assertEquals(
            "Amul Pasteurized Butter Unsalted 100 g",
            RetailerSearchQueryBuilder.build("Amul Pasteurized Butter", "Amul", "Unsalted", "100 g")
        )
    }
}
