package com.costera.app.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.ArrayDeque

enum class CosteraProductCategory {
    FOOD, BEAUTY, PERSONAL_CARE, PET_FOOD, HOUSEHOLD, GENERAL, UNKNOWN
}

data class FoodProductLookup(
    val barcode: String,
    val productName: String?,
    val genericName: String?,
    val brand: String?,
    val quantity: String?,
    val categories: String?,
    val imageFrontUrl: String?,
    val ingredients: String?,
    val variant: String? = null,
    val countries: String? = null,
    val productType: String? = null,
    val category: CosteraProductCategory = CosteraProductCategory.UNKNOWN,
    val dataSource: String = "Open Food Facts",
    val sourceProductUrl: String? = null,
    val verificationStatus: String = "Community contributed; not manufacturer verified"
) {
    val hasCoreIdentity: Boolean get() = !productName.isNullOrBlank() || !genericName.isNullOrBlank()
}

sealed interface ProductLookupResult {
    data class Found(val product: FoodProductLookup, val incomplete: Boolean) : ProductLookupResult
    data object NotFound : ProductLookupResult
    data object InvalidBarcode : ProductLookupResult
    data class NetworkUnavailable(val message: String?) : ProductLookupResult
    data class ApiError(val code: Int?, val message: String?) : ProductLookupResult
}

fun interface OpenFoodFactsTransport {
    @Throws(IOException::class)
    fun get(url: String, userAgent: String): HttpResponse
}

data class HttpResponse(val code: Int, val body: String, val finalUrl: String? = null)

class UrlConnectionOpenFoodFactsTransport : OpenFoodFactsTransport {
    override fun get(url: String, userAgent: String): HttpResponse {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val finalUrl = connection.url.toString()
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            return HttpResponse(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty(), finalUrl)
        } finally {
            connection.disconnect()
        }
    }
}

fun interface ProductLookupDataSource {
    fun lookup(barcode: String): ProductLookupResult
}

class OpenFoodFactsRepository(
    private val transport: OpenFoodFactsTransport = UrlConnectionOpenFoodFactsTransport(),
    private val baseUrl: String = "https://world.openfoodfacts.org",
    private val userAgent: String = "Costera/1.0 (Android; com.costera.app)"
) : ProductLookupDataSource {
    private val requestTimes = ArrayDeque<Long>()

    override fun lookup(barcode: String): ProductLookupResult {
        val normalized = barcode.trim()
        if (normalized.length !in setOf(8, 12, 13, 14) || !normalized.all(Char::isDigit)) return ProductLookupResult.InvalidBarcode
        if (isRateLimited()) return ProductLookupResult.ApiError(429, "Open Facts request limit reached. Please wait before scanning again.")
        val encoded = URLEncoder.encode(normalized, Charsets.UTF_8.name())
        val fields = "code,product_type,product_name,abbreviated_product_name,generic_name,brands,quantity,product_quantity,product_quantity_unit,product_variant,categories,categories_tags,image_front_url,ingredients_text,countries"
        val response = try {
            transport.get("$baseUrl/api/v3/product/$encoded?product_type=all&fields=$fields", userAgent)
        } catch (error: IOException) {
            return ProductLookupResult.NetworkUnavailable(error.message)
        } catch (error: Exception) {
            return ProductLookupResult.NetworkUnavailable(error.message)
        }

        if (response.code == 404) return ProductLookupResult.NotFound
        if (response.code !in 200..299) return ProductLookupResult.ApiError(response.code, "Open Facts returned HTTP ${response.code}.")

        return try {
            val root = JSONObject(response.body)
            when (root.optString("status")) {
                "success", "success_with_warnings" -> Unit
                "failure" -> return ProductLookupResult.NotFound
                else -> return ProductLookupResult.ApiError(response.code, "Open Facts returned an unrecognized response status.")
            }
            val product = root.optJSONObject("product") ?: return ProductLookupResult.NotFound
            val sourceUrl = response.finalUrl ?: "$baseUrl/api/v3/product/$encoded?product_type=all"
            val hostType = productTypeFromHost(sourceUrl)
            val productType = (root.optionalText("product_type") ?: product.optionalText("product_type") ?: hostType)
                ?.lowercase()?.substringAfterLast(':')
            val categories = product.optionalText("categories")
            val categoriesTags = product.optJSONArray("categories_tags")?.let { array ->
                (0 until array.length()).joinToString(" ") { array.optString(it) }
            }
            val source = sourceName(sourceUrl, productType)
            val lookup = FoodProductLookup(
                barcode = product.optionalText("code") ?: normalized,
                productName = product.optionalText("product_name") ?: product.optionalText("abbreviated_product_name"),
                genericName = product.optionalText("generic_name"),
                brand = product.optionalText("brands"),
                quantity = product.optionalText("quantity") ?: quantityFromFields(product),
                categories = categories,
                imageFrontUrl = product.optionalText("image_front_url"),
                ingredients = product.optionalText("ingredients_text"),
                variant = product.optionalText("product_variant"),
                countries = product.optionalText("countries"),
                productType = productType,
                category = categoryFor(productType, categories, categoriesTags),
                dataSource = source,
                sourceProductUrl = sourceUrl
            )
            ProductLookupResult.Found(
                lookup,
                incomplete = !lookup.hasCoreIdentity || listOf(lookup.brand, lookup.quantity, lookup.categories).any { it.isNullOrBlank() }
            )
        } catch (_: Exception) {
            ProductLookupResult.ApiError(response.code, "Open Facts returned an unreadable response.")
        }
    }

    private fun quantityFromFields(product: JSONObject): String? {
        val amount = product.optionalText("product_quantity") ?: return null
        val unit = product.optionalText("product_quantity_unit")
        return listOfNotNull(amount, unit).joinToString(" ")
    }

    private fun productTypeFromHost(url: String): String? {
        val host = runCatching { URL(url).host.lowercase() }.getOrDefault("")
        return when {
            host.contains("openbeautyfacts") -> "beauty"
            host.contains("openpetfoodfacts") -> "petfood"
            host.contains("openproductsfacts") -> "product"
            else -> null
        }
    }

    private fun sourceName(url: String, productType: String?): String {
        val host = runCatching { URL(url).host.lowercase() }.getOrDefault("")
        return when {
            host.contains("openbeautyfacts") || productType == "beauty" -> "Open Beauty Facts"
            host.contains("openpetfoodfacts") || productType == "petfood" -> "Open Pet Food Facts"
            host.contains("openproductsfacts") || productType == "product" -> "Open Products Facts"
            else -> "Open Food Facts"
        }
    }

    private fun categoryFor(type: String?, categories: String?, tags: String?): CosteraProductCategory {
        when (type) {
            "food" -> return CosteraProductCategory.FOOD
            "beauty" -> {
                val text = "${categories.orEmpty()} ${tags.orEmpty()}".lowercase().replace('-', ' ')
                return if (listOf("personal care", "deodorant", "shampoo", "toothpaste", "body care").any(text::contains)) {
                    CosteraProductCategory.PERSONAL_CARE
                } else CosteraProductCategory.BEAUTY
            }
            "petfood" -> return CosteraProductCategory.PET_FOOD
            "product" -> {
                val text = "${categories.orEmpty()} ${tags.orEmpty()}".lowercase().replace('-', ' ')
                return if (listOf("household", "cleaning", "detergent", "laundry").any(text::contains)) {
                    CosteraProductCategory.HOUSEHOLD
                } else CosteraProductCategory.GENERAL
            }
        }
        return CosteraProductCategory.UNKNOWN
    }

    @Synchronized
    private fun isRateLimited(now: Long = System.currentTimeMillis()): Boolean {
        while (requestTimes.isNotEmpty() && now - requestTimes.first() >= 60_000L) requestTimes.removeFirst()
        if (requestTimes.size >= 15) return true
        requestTimes.addLast(now)
        return false
    }

    private fun JSONObject.optionalText(key: String): String? =
        optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }
}
