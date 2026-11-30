package com.costera.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoProductCatalogTest {
    @Test
    fun bundledCatalogueHasTenAttributedProductsAndNoOffers() {
        assertEquals(10, DemoProductCatalog.products.size)
        assertTrue(DemoProductCatalog.products.all { it.catalogueType == "curated_demo" })
        assertTrue(DemoProductCatalog.products.all { it.barcode != null && it.sourceUrl!!.endsWith(it.barcode!!) })
        assertTrue(DemoProductCatalog.products.all { it.imageUrl!!.startsWith("https://") && !it.imageAttribution.isNullOrBlank() })
        assertTrue(DemoProductCatalog.products.all { it.variant == null })
        assertEquals(8, DemoProductCatalog.products.count { it.sourceDatabase == "Open Food Facts" })
        assertEquals(2, DemoProductCatalog.products.count { it.sourceDatabase == "Open Beauty Facts" })
    }

    @Test
    fun firestoreRecordsTakePrecedenceByBarcodeAndSamplesAreExcluded() {
        val duplicate = FirestoreProduct(id = "remote", barcode = "8901262010016", name = "Remote curated")
        val sample = FirestoreProduct(id = "sample", name = "sample", isSampleData = true)
        val merged = DemoProductCatalog.mergeWithFirestore(listOf(duplicate, sample))
        assertEquals(1, merged.count { it.barcode == "8901262010016" })
        assertTrue(merged.first { it.barcode == "8901262010016" } === duplicate)
        assertFalse(merged.any { it.isSampleData })
        assertEquals(10, merged.size)
    }
}
