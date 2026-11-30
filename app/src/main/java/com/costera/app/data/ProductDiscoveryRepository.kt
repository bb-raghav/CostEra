package com.costera.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException

enum class OpenFactsDatabase(
    val displayName: String,
    val baseUrl: String,
    val productType: String,
    val category: CosteraProductCategory
) {
    FOOD("Open Food Facts", "https://world.openfoodfacts.org", "food", CosteraProductCategory.FOOD),
    BEAUTY("Open Beauty Facts", "https://world.openbeautyfacts.org", "beauty", CosteraProductCategory.BEAUTY),
    PET_FOOD("Open Pet Food Facts", "https://world.openpetfoodfacts.org", "petfood", CosteraProductCategory.PET_FOOD),
    PRODUCTS("Open Products Facts", "https://world.openproductsfacts.org", "product", CosteraProductCategory.GENERAL)
}

data class DiscoveredProduct(
    val source: OpenFactsDatabase,
    val sourceId: String,
    val sourceUrl: String,
    val retrievedAtEpochMillis: Long,
    val barcode: String?,
    val name: String,
    val genericName: String?,
    val brand: String?,
    val variant: String?,
    val quantityText: String?,
    val quantity: Double?,
    val unit: String?,
    val categories: String?,
    val category: CosteraProductCategory,
    val imageUrl: String?,
    val imagePhotographer: String?,
    val imageRevision: String?,
    val ingredients: String?,
    val countries: String?,
    val verificationStatus: String = "Community contributed; not manufacturer verified"
) {
    val displayName: String get() = name.ifBlank { genericName.orEmpty() }

    fun retailerSearchQuery(): String =
        listOfNotNull(brand, displayName, variant, quantityText)
            .filter(String::isNotBlank)
            .joinToString(" ")

    fun toRetailerOfferIdentity(): com.costera.app.model.RetailerOfferIdentity =
        com.costera.app.model.RetailerOfferIdentity(
            sourceProductId = "openfacts:${source.name}:$sourceId",
            name = displayName,
            brand = brand,
            variant = variant,
            category = category.name,
            packSizeDescription = quantityText,
            quantity = quantity,
            unit = unit,
            barcode = barcode
        )
}

data class ProductDiscoveryProviderResult(
    val source: OpenFactsDatabase,
    val products: List<DiscoveredProduct>,
    val errorMessage: String? = null,
    val fetchedAtEpochMillis: Long
)

data class ProductDiscoveryResult(
    val query: String,
    val curatedProducts: List<FirestoreProduct>,
    val providers: List<ProductDiscoveryProviderResult>,
    val curatedCatalogError: String? = null
) {
    val discoveredProducts: List<DiscoveredProduct>
        get() = providers.flatMap(ProductDiscoveryProviderResult::products)
            .distinctBy { it.source to it.sourceId }

}

interface OpenFactsProductSearchProvider {
    val source: OpenFactsDatabase
    suspend fun search(query: String): ProductDiscoveryProviderResult
}

fun interface CuratedProductSearch {
    suspend fun search(query: String): List<FirestoreProduct>
}

class OpenFactsSearchRateLimiter(
    private val maxRequests: Int = 10,
    private val windowMillis: Long = 60_000L,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val requests = ArrayDeque<Long>()

    init {
        require(maxRequests > 0 && windowMillis > 0)
    }

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowMillis()
        while (requests.isNotEmpty() && now - requests.first() >= windowMillis) requests.removeFirst()
        if (requests.size >= maxRequests) return false
        requests.addLast(now)
        return true
    }
}

class OpenFactsTextSearchProvider(
    private val database: OpenFactsDatabase,
    private val transport: OpenFoodFactsTransport = UrlConnectionOpenFoodFactsTransport(),
    private val rateLimiter: OpenFactsSearchRateLimiter = sharedRateLimiter,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val userAgent: String = "Costera/1.0 (raghavpf30@gmail.com)"
) : OpenFactsProductSearchProvider {
    override val source: OpenFactsDatabase get() = database

    override suspend fun search(query: String): ProductDiscoveryProviderResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().take(MAX_QUERY_LENGTH)
        val fetchedAt = nowMillis()
        if (cleanQuery.isBlank()) return@withContext ProductDiscoveryProviderResult(database, emptyList(), fetchedAtEpochMillis = fetchedAt)
        if (!rateLimiter.tryAcquire()) {
            return@withContext ProductDiscoveryProviderResult(
                database, emptyList(),
                "Open Facts search limit reached. Wait before searching again.",
                fetchedAt
            )
        }

        val encodedQuery = URLEncoder.encode(cleanQuery, Charsets.UTF_8.name())
        val encodedFields = URLEncoder.encode(SEARCH_FIELDS, Charsets.UTF_8.name())
        val requestUrl = "${database.baseUrl}/cgi/search.pl?search_terms=$encodedQuery&search_simple=1&action=process&json=1&page_size=$PAGE_SIZE&fields=$encodedFields"
        val response = try {
            transport.get(requestUrl, userAgent)
        } catch (error: Exception) {
            return@withContext ProductDiscoveryProviderResult(
                database, emptyList(), error.message ?: "Could not reach ${database.displayName}.", fetchedAt
            )
        }

        if (response.code !in 200..299) {
            return@withContext ProductDiscoveryProviderResult(
                database, emptyList(), "${database.displayName} returned HTTP ${response.code}.", fetchedAt
            )
        }

        try {
            val productsJson = org.json.JSONObject(response.body).optJSONArray("products")
                ?: return@withContext ProductDiscoveryProviderResult(database, emptyList(), fetchedAtEpochMillis = fetchedAt)
            val mapped = buildList {
                for (index in 0 until productsJson.length()) {
                    val json = productsJson.optJSONObject(index) ?: continue
                    val sourceId = json.text("code") ?: json.text("id") ?: continue
                    val name = json.text("product_name") ?: json.text("abbreviated_product_name")
                    val generic = json.text("generic_name")
                    if (name == null && generic == null) continue
                    val quantityText = json.text("quantity") ?: quantityFromFields(json)
                    val parsedQuantity = parseQuantity(quantityText)
                    val barcode = json.text("code")?.takeIf { it.all(Char::isDigit) }
                    val image = (json.text("image_front_url") ?: json.text("image_url"))
                        ?.takeIf { it.startsWith("https://", ignoreCase = true) }
                    val imagePhotographer = json.optJSONArray("photographers_tags")
                        ?.let { tags -> (0 until tags.length()).map(tags::optString).filter(String::isNotBlank).joinToString(", ") }
                        ?.takeIf(String::isNotBlank)
                        ?: json.optJSONObject("images")?.optJSONObject("front")?.text("uploader")
                    val imageRevision = json.optJSONObject("images")?.optJSONObject("front")?.text("rev")
                    val productType = json.text("product_type")?.lowercase()
                    val category = categoryFor(database, productType, json.text("categories"))
                    add(
                        DiscoveredProduct(
                            source = database,
                            sourceId = sourceId,
                            sourceUrl = "${database.baseUrl}/product/${URLEncoder.encode(sourceId, Charsets.UTF_8.name())}",
                            retrievedAtEpochMillis = fetchedAt,
                            barcode = barcode,
                            name = name ?: generic.orEmpty(),
                            genericName = generic,
                            brand = json.text("brands"),
                            variant = json.text("product_variant"),
                            quantityText = quantityText,
                            quantity = parsedQuantity.first,
                            unit = parsedQuantity.second,
                            categories = json.text("categories"),
                            category = category,
                            imageUrl = image,
                            imagePhotographer = imagePhotographer,
                            imageRevision = imageRevision,
                            ingredients = json.text("ingredients_text"),
                            countries = json.text("countries")
                        )
                    )
                }
            }.distinctBy { it.source to it.sourceId }

            ProductDiscoveryProviderResult(database, mapped, fetchedAtEpochMillis = fetchedAt)
        } catch (_: Exception) {
            ProductDiscoveryProviderResult(database, emptyList(), "Could not read ${database.displayName} results.", fetchedAt)
        }
    }

    private fun quantityFromFields(product: org.json.JSONObject): String? {
        val quantity = product.text("product_quantity") ?: return null
        val unit = product.text("product_quantity_unit")
        return listOfNotNull(quantity, unit).joinToString(" ")
    }

    private fun categoryFor(database: OpenFactsDatabase, productType: String?, categories: String?): CosteraProductCategory {
        val type = productType?.takeIf(String::isNotBlank) ?: database.productType
        return when (type) {
            "food" -> CosteraProductCategory.FOOD
            "beauty" -> {
                val tags = categories.orEmpty().lowercase().replace('-', ' ')
                if (listOf("personal care", "deodorant", "shampoo", "toothpaste", "body care").any(tags::contains)) {
                    CosteraProductCategory.PERSONAL_CARE
                } else CosteraProductCategory.BEAUTY
            }
            "petfood" -> CosteraProductCategory.PET_FOOD
            "product" -> {
                val tags = categories.orEmpty().lowercase()
                if (listOf("household", "cleaning", "detergent", "laundry").any(tags::contains)) {
                    CosteraProductCategory.HOUSEHOLD
                } else CosteraProductCategory.GENERAL
            }
            else -> CosteraProductCategory.UNKNOWN
        }
    }

    private fun parseQuantity(text: String?): Pair<Double?, String?> {
        if (text.isNullOrBlank() || MULTIPACK_REGEX.containsMatchIn(text)) return null to null
        val match = QUANTITY_REGEX.find(text) ?: return null to null
        val value = match.groupValues[1].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null to null
        val unit = match.groupValues[2].lowercase()
        return value to when (unit) {
            "milliliters", "millilitres" -> "ml"
            "liters", "litres" -> "l"
            "grams" -> "g"
            "kilograms" -> "kg"
            else -> unit
        }
    }

    private fun org.json.JSONObject.text(key: String): String? =
        optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }

    companion object {
        private const val MAX_QUERY_LENGTH = 120
        private const val PAGE_SIZE = 12
        private const val SEARCH_FIELDS = "code,id,product_type,product_name,abbreviated_product_name,generic_name,brands,quantity,product_quantity,product_quantity_unit,product_variant,categories,categories_tags,image_front_url,image_url,ingredients_text,countries,photographers_tags,images"
        private val QUANTITY_REGEX = Regex("""(?i)(\d+(?:[.,]\d+)?)\s*(kg|g|mg|l|ml|cl|pcs?|pieces?|units?|milliliters?|millilitres?|liters?|litres?)\b""")
        private val MULTIPACK_REGEX = Regex("""(?i)\d+\s*[x×]\s*\d+""")
        private val sharedRateLimiter = OpenFactsSearchRateLimiter()
    }
}

class ProductDiscoveryRepository(
    private val providers: List<OpenFactsProductSearchProvider> = OpenFactsDatabase.entries.map {
        OpenFactsTextSearchProvider(it)
    },
    private val curatedSearch: CuratedProductSearch = FirestoreCuratedProductSearch(),
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val cacheWindowMillis: Long = 60_000L
) {
    private data class Cached(val createdAt: Long, val result: ProductDiscoveryResult)
    private val cache = LinkedHashMap<String, Cached>(16, 0.75f, true)
    private val searchGeneration = AtomicLong()

    suspend fun search(query: String): ProductDiscoveryResult {
        val normalized = query.trim().lowercase()
        if (normalized.isBlank()) return ProductDiscoveryResult(query, emptyList(), emptyList())
        val now = nowMillis()
        synchronized(cache) {
            cache[normalized]?.takeIf { now - it.createdAt < cacheWindowMillis }?.let { return it.result }
        }
        val generation = searchGeneration.incrementAndGet()
        return coroutineScope {
            val curatedDeferred = async {
                try {
                    Result.success(curatedSearch.search(query.trim()).filterNot(FirestoreProduct::isSampleData))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
            }
            val externalDeferred = providers.map { provider ->
                async {
                    try {
                        Result.success(provider.search(query.trim()))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                }
            }
            val curated = curatedDeferred.await()
            val providerAttempts = externalDeferred.awaitAll()
            val result = ProductDiscoveryResult(
                query = query.trim(),
                curatedProducts = curated.getOrDefault(emptyList()).distinctBy(FirestoreProduct::id),
                providers = providers.zip(providerAttempts).map { (provider, attempt) ->
                    attempt.getOrElse { error ->
                        ProductDiscoveryProviderResult(
                            source = provider.source,
                            products = emptyList(),
                            errorMessage = error.message ?: "Provider search failed.",
                            fetchedAtEpochMillis = nowMillis()
                        )
                    }
                },
                curatedCatalogError = curated.exceptionOrNull()?.localizedMessage
            )
            if (generation == searchGeneration.get()) {
                synchronized(cache) {
                    cache[normalized] = Cached(nowMillis(), result)
                    while (cache.size > 20) cache.remove(cache.keys.first())
                }
            }
            result
        }
    }

    fun clearCache() = synchronized(cache) { cache.clear() }
}

private class FirestoreCuratedProductSearch(
    private val repository: ProductSearchRepository = ProductSearchRepository()
) : CuratedProductSearch {
    override suspend fun search(query: String): List<FirestoreProduct> =
        suspendCancellableCoroutine { continuation ->
            repository.searchProducts(
                query = query,
                onSuccess = { if (continuation.isActive) continuation.resume(it) },
                onError = { if (continuation.isActive) continuation.resumeWithException(it) }
            )
        }
}
