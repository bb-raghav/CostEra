package com.costera.app.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueSearchMatchingTest {
    @Test
    fun multiWordQueryMatchesAcrossProductFields() {
        assertTrue(matchesCatalogueQuery("Amul milk", listOf("Amul", "Toned milk", "1 L")))
    }

    @Test
    fun allQueryTermsMustMatchAvailableProductFields() {
        assertFalse(matchesCatalogueQuery("Amul almond milk", listOf("Amul", "Toned milk", "1 L")))
    }

    @Test
    fun queryMatchingIsCaseInsensitiveAndBlankQueryMatchesAll() {
        assertTrue(matchesCatalogueQuery("AASHIRVAAD atta", listOf("Aashirvaad", "Whole wheat atta")))
        assertTrue(matchesCatalogueQuery("  ", listOf(null, "Any product")))
    }
}
