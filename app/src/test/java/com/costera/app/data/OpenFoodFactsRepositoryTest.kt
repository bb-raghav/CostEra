package com.costera.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class OpenFoodFactsRepositoryTest {
    private class FakeTransport(
        private val response: HttpResponse? = null,
        private val failure: Exception? = null
    ) : OpenFoodFactsTransport {
        var requestedUrl: String? = null
        var userAgent: String? = null
        override fun get(url: String, userAgent: String): HttpResponse {
            requestedUrl = url
            this.userAgent = userAgent
            failure?.let { throw it }
            return response ?: error("Missing fake response")
        }
    }

    private fun response(type: String, categories: String = "Sample", finalUrl: String? = null) =
        HttpResponse(200, """{"status":"success","product":{"code":"0123456789012","product_type":"$type","product_name":"Verified field name","generic_name":"Generic field","brands":"Brand field","quantity":"100 ml","categories":"$categories","categories_tags":["en:$categories"],"image_front_url":"https://images.example/front.jpg","ingredients_text":"Ingredients field","countries":"India","product_variant":"Variant field"}}""", finalUrl)

    @Test fun mapsFoodProductAndProvenance() {
        val transport = FakeTransport(response("food"))
        val result = OpenFoodFactsRepository(transport).lookup("0123456789012") as ProductLookupResult.Found
        assertEquals("Verified field name", result.product.productName)
        assertEquals("Generic field", result.product.genericName)
        assertEquals("Brand field", result.product.brand)
        assertEquals("100 ml", result.product.quantity)
        assertEquals("India", result.product.countries)
        assertEquals("Variant field", result.product.variant)
        assertEquals(CosteraProductCategory.FOOD, result.product.category)
        assertEquals("Open Food Facts", result.product.dataSource)
        assertTrue(result.product.verificationStatus.contains("not manufacturer verified"))
        assertFalse(result.incomplete)
        assertTrue(transport.requestedUrl!!.contains("product_type=all"))
        assertTrue(transport.requestedUrl!!.contains("fields="))
        assertTrue(transport.userAgent!!.startsWith("Costera/"))
    }

    @Test fun redirectedBeautyDatabaseIsIdentified() {
        val transport = FakeTransport(response("beauty", "personal care", "https://world.openbeautyfacts.org/api/v3/product/0123456789012"))
        val product = (OpenFoodFactsRepository(transport).lookup("0123456789012") as ProductLookupResult.Found).product
        assertEquals("Open Beauty Facts", product.dataSource)
        assertEquals(CosteraProductCategory.PERSONAL_CARE, product.category)
        assertEquals("https://world.openbeautyfacts.org/api/v3/product/0123456789012", product.sourceProductUrl)
    }

    @Test fun sourceDatabaseRedirectCanSupplyProductType() {
        val payload = """{"status":"success","product":{"code":"0123456789012","product_name":"Pet item"}}"""
        val transport = FakeTransport(HttpResponse(200, payload, "https://world.openpetfoodfacts.org/api/v3/product/0123456789012"))
        val product = (OpenFoodFactsRepository(transport).lookup("0123456789012") as ProductLookupResult.Found).product
        assertEquals("Open Pet Food Facts", product.dataSource)
        assertEquals("petfood", product.productType)
        assertEquals(CosteraProductCategory.PET_FOOD, product.category)
    }

    @Test fun identifiesBeautyCategory() {
        val product = (OpenFoodFactsRepository(FakeTransport(response("beauty"))).lookup("0123456789012") as ProductLookupResult.Found).product
        assertEquals(CosteraProductCategory.BEAUTY, product.category)
    }

    @Test fun identifiesPetFood() {
        val product = (OpenFoodFactsRepository(FakeTransport(response("petfood"))).lookup("0123456789012") as ProductLookupResult.Found).product
        assertEquals("Open Pet Food Facts", product.dataSource)
        assertEquals(CosteraProductCategory.PET_FOOD, product.category)
    }

    @Test fun identifiesGeneralAndHouseholdProducts() {
        val general = (OpenFoodFactsRepository(FakeTransport(response("product"))).lookup("0123456789012") as ProductLookupResult.Found).product
        val household = (OpenFoodFactsRepository(FakeTransport(response("product", "household cleaning"))).lookup("0123456789012") as ProductLookupResult.Found).product
        assertEquals("Open Products Facts", general.dataSource)
        assertEquals(CosteraProductCategory.GENERAL, general.category)
        assertEquals(CosteraProductCategory.HOUSEHOLD, household.category)
    }

    @Test fun unknownProductTypeStaysUnknown() {
        val product = (OpenFoodFactsRepository(FakeTransport(HttpResponse(200, """{"status":"success","product":{"code":"0123456789012","product_name":"Item"}}"""))).lookup("0123456789012") as ProductLookupResult.Found).product
        assertEquals(CosteraProductCategory.UNKNOWN, product.category)
    }

    @Test fun missingFieldsReturnIncompleteWithoutInventingValues() {
        val repo = OpenFoodFactsRepository(FakeTransport(HttpResponse(200, """{"status":"success_with_warnings","product":{"code":"0123456789012","product_name":"Tea"}}""")))
        val result = repo.lookup("0123456789012") as ProductLookupResult.Found
        assertTrue(result.incomplete)
        assertEquals(null, result.product.brand)
        assertEquals(null, result.product.quantity)
        assertEquals(null, result.product.imageFrontUrl)
        assertEquals(CosteraProductCategory.UNKNOWN, result.product.category)
    }

    @Test fun emptyIdentityIsIncompleteProduct() {
        val result = OpenFoodFactsRepository(FakeTransport(HttpResponse(200, """{"status":"success","product":{"code":"0123456789012"}}"""))).lookup("0123456789012") as ProductLookupResult.Found
        assertTrue(result.incomplete)
    }

    @Test fun apiStatusFailureIsNotFound() {
        assertEquals(ProductLookupResult.NotFound, OpenFoodFactsRepository(FakeTransport(HttpResponse(200, """{"status":"failure","product":null}"""))).lookup("0123456789012"))
    }

    @Test fun invalidBarcodeDoesNotMakeRequest() {
        val transport = FakeTransport(HttpResponse(200, "{}"))
        assertEquals(ProductLookupResult.InvalidBarcode, OpenFoodFactsRepository(transport).lookup("abc"))
        assertEquals(null, transport.requestedUrl)
    }

    @Test fun networkFailureIsReported() {
        val result = OpenFoodFactsRepository(FakeTransport(failure = IOException("offline"))).lookup("0123456789012")
        assertTrue(result is ProductLookupResult.NetworkUnavailable)
    }

    @Test fun serverErrorsAreDistinct() {
        val result = OpenFoodFactsRepository(FakeTransport(HttpResponse(503, "unavailable"))).lookup("0123456789012")
        assertTrue(result is ProductLookupResult.ApiError)
        assertEquals(503, (result as ProductLookupResult.ApiError).code)
    }
}
