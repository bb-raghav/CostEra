package com.costera.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductDiscoveryRepositoryTest {
    private class FakeTransport(
        private val response: HttpResponse? = null,
        private val failure: Exception? = null
    ) : OpenFoodFactsTransport {
        var url: String? = null
        var userAgent: String? = null
        var calls = 0

        override fun get(url: String, userAgent: String): HttpResponse {
            this.url = url
            this.userAgent = userAgent
            calls++
            failure?.let { throw it }
            return response ?: error("No fake response configured")
        }
    }

    @Test
    fun keywordSearchMapsIdentityImageSourceAndTimestamp() = runBlocking {
        val transport = FakeTransport(HttpResponse(200, """
            {"count":1,"products":[{"code":"0123456789012","product_name":"Milk","generic_name":"Toned milk","brands":"Amul","product_variant":"Toned","quantity":"1 L","categories":"Dairy","product_type":"food","image_front_url":"https://images.example/milk.jpg","photographers_tags":["photographer"],"images":{"front":{"uploader":"uploader","rev":7}},"countries":"India","ingredients_text":"Milk"}]}
        """.trimIndent()))
        val result = OpenFactsTextSearchProvider(
            OpenFactsDatabase.FOOD,
            transport,
            OpenFactsSearchRateLimiter(),
            nowMillis = { 1234L }
        ).search("milk & tea")

        val product = result.products.single()
        assertEquals(OpenFactsDatabase.FOOD, product.source)
        assertEquals("0123456789012", product.sourceId)
        assertEquals("https://world.openfoodfacts.org/product/0123456789012", product.sourceUrl)
        assertEquals(1234L, product.retrievedAtEpochMillis)
        assertEquals("Amul", product.brand)
        assertEquals("Toned", product.variant)
        assertEquals(1.0, product.quantity!!, 0.0)
        assertEquals("l", product.unit)
        assertEquals("https://images.example/milk.jpg", product.imageUrl)
        assertEquals("photographer", product.imagePhotographer)
        assertEquals("7", product.imageRevision)
        assertTrue(transport.url!!.contains("search_terms=milk+%26+tea"))
        assertTrue(transport.url!!.contains("page_size=12"))
        assertTrue(transport.url!!.contains("fields="))
        assertTrue(transport.userAgent!!.startsWith("Costera/"))
    }

    @Test
    fun sourceSpecificBasesCoverOpenFactsDatabases() {
        assertEquals("https://world.openfoodfacts.org", OpenFactsDatabase.FOOD.baseUrl)
        assertEquals("https://world.openbeautyfacts.org", OpenFactsDatabase.BEAUTY.baseUrl)
        assertEquals("https://world.openpetfoodfacts.org", OpenFactsDatabase.PET_FOOD.baseUrl)
        assertEquals("https://world.openproductsfacts.org", OpenFactsDatabase.PRODUCTS.baseUrl)
    }

    @Test
    fun supportedOpenFactsProductTypesMapToTheirCategories() = runBlocking {
        val beauty = OpenFactsTextSearchProvider(
            OpenFactsDatabase.BEAUTY,
            FakeTransport(HttpResponse(200, """{"products":[{"code":"b1","product_name":"Shampoo","product_type":"beauty","categories":"personal care"}]}""")),
            OpenFactsSearchRateLimiter()
        ).search("shampoo").products.single()
        val pet = OpenFactsTextSearchProvider(
            OpenFactsDatabase.PET_FOOD,
            FakeTransport(HttpResponse(200, """{"products":[{"code":"p1","product_name":"Pet food","product_type":"petfood"}]}""")),
            OpenFactsSearchRateLimiter()
        ).search("pet food").products.single()
        val household = OpenFactsTextSearchProvider(
            OpenFactsDatabase.PRODUCTS,
            FakeTransport(HttpResponse(200, """{"products":[{"code":"h1","product_name":"Laundry powder","product_type":"product","categories":"household cleaning"}]}""")),
            OpenFactsSearchRateLimiter()
        ).search("laundry").products.single()

        assertEquals(CosteraProductCategory.PERSONAL_CARE, beauty.category)
        assertEquals(CosteraProductCategory.PET_FOOD, pet.category)
        assertEquals(CosteraProductCategory.HOUSEHOLD, household.category)
    }

    @Test
    fun malformedProviderResponseIsReportedWithoutInventingProducts() = runBlocking {
        val result = OpenFactsTextSearchProvider(
            OpenFactsDatabase.FOOD,
            FakeTransport(HttpResponse(200, "not-json")),
            OpenFactsSearchRateLimiter()
        ).search("milk")
        assertTrue(result.products.isEmpty())
        assertTrue(result.errorMessage!!.contains("read"))
    }

    @Test
    fun invalidOrBlankQueryDoesNotCallProvider() = runBlocking {
        val transport = FakeTransport(HttpResponse(200, """{"products":[]}"""))
        val result = OpenFactsTextSearchProvider(OpenFactsDatabase.FOOD, transport).search("  ")
        assertTrue(result.products.isEmpty())
        assertEquals(0, transport.calls)
    }

    @Test
    fun missingFieldsAreKeptUnknownAndNonHttpsImagesAreDropped() = runBlocking {
        val transport = FakeTransport(HttpResponse(200, """
            {"products":[{"code":"code-1","product_name":"Soap","image_front_url":"http://images.example/soap.jpg"}]}
        """.trimIndent()))
        val product = OpenFactsTextSearchProvider(OpenFactsDatabase.BEAUTY, transport).search("soap").products.single()
        assertNull(product.brand)
        assertNull(product.quantity)
        assertNull(product.unit)
        assertNull(product.variant)
        assertNull(product.imageUrl)
        assertEquals(CosteraProductCategory.BEAUTY, product.category)
    }

    @Test
    fun productsWithConflictingPackOrBrandRemainSeparate() = runBlocking {
        val transport = FakeTransport(HttpResponse(200, """
            {"products":[
              {"code":"one","product_name":"Milk","brands":"Brand A","quantity":"500 ml"},
              {"code":"two","product_name":"Milk","brands":"Brand B","quantity":"1 L"}
            ]}
        """.trimIndent()))
        val products = OpenFactsTextSearchProvider(OpenFactsDatabase.FOOD, transport).search("milk").products
        assertEquals(2, products.size)
        assertEquals(setOf("Brand A", "Brand B"), products.mapNotNull { it.brand }.toSet())
    }

    @Test
    fun multipackTextIsPreservedButNotMisparsedAsSinglePackQuantity() = runBlocking {
        val transport = FakeTransport(HttpResponse(200, """{"products":[{"code":"multi","product_name":"Yogurt","quantity":"2 x 500 g"}]}"""))
        val product = OpenFactsTextSearchProvider(OpenFactsDatabase.FOOD, transport, OpenFactsSearchRateLimiter())
            .search("yogurt").products.single()
        assertEquals("2 x 500 g", product.quantityText)
        assertNull(product.quantity)
        assertNull(product.unit)
    }

    @Test
    fun providerFailureIsIsolatedFromOtherSources() = runBlocking {
        val okProvider = object : OpenFactsProductSearchProvider {
            override val source = OpenFactsDatabase.FOOD
            override suspend fun search(query: String) = ProductDiscoveryProviderResult(
                source, emptyList(), fetchedAtEpochMillis = 100L
            )
        }
        val failingProvider = object : OpenFactsProductSearchProvider {
            override val source = OpenFactsDatabase.BEAUTY
            override suspend fun search(query: String): ProductDiscoveryProviderResult = error("offline")
        }
        val result = ProductDiscoveryRepository(
            providers = listOf(okProvider, failingProvider),
            curatedSearch = CuratedProductSearch { emptyList() }
        ).search("soap")
        assertEquals(2, result.providers.size)
        assertNull(result.providers.first().errorMessage)
        assertEquals(OpenFactsDatabase.BEAUTY, result.providers.last().source)
        assertEquals("offline", result.providers.last().errorMessage)
    }

    @Test
    fun queryResultsAreCachedAndSampleFirestoreProductsAreExcluded() = runBlocking {
        var providerCalls = 0
        val provider = object : OpenFactsProductSearchProvider {
            override val source = OpenFactsDatabase.FOOD
            override suspend fun search(query: String): ProductDiscoveryProviderResult {
                providerCalls++
                return ProductDiscoveryProviderResult(source, emptyList(), fetchedAtEpochMillis = 1L)
            }
        }
        val repository = ProductDiscoveryRepository(
            providers = listOf(provider),
            curatedSearch = CuratedProductSearch {
                listOf(
                    FirestoreProduct(id = "curated", name = "Milk", quantity = 1.0, unit = "L"),
                    FirestoreProduct(id = "sample", name = "Milk sample", quantity = 1.0, unit = "L", isSampleData = true)
                )
            }
        )
        val first = repository.search("milk")
        val cached = repository.search("MILK")
        assertEquals(1, providerCalls)
        assertEquals(listOf("curated"), first.curatedProducts.map { it.id })
        assertEquals(first.curatedProducts, cached.curatedProducts)
        assertFalse(first.curatedProducts.any { it.isSampleData })
    }

    @Test
    fun rateLimiterMatchesDocumentedSearchRequestCeiling() = runBlocking {
        var now = 1_000L
        val limiter = OpenFactsSearchRateLimiter(maxRequests = 1, windowMillis = 60_000L) { now }
        val first = FakeTransport(HttpResponse(200, """{"products":[]}"""))
        val provider = OpenFactsTextSearchProvider(OpenFactsDatabase.FOOD, first, limiter)
        assertNull(provider.search("milk").errorMessage)
        assertTrue(provider.search("bread").errorMessage!!.contains("limit", ignoreCase = true))
        assertEquals(1, first.calls)
        now += 60_000L
        assertNull(provider.search("bread").errorMessage)
        assertEquals(2, first.calls)
    }
}
