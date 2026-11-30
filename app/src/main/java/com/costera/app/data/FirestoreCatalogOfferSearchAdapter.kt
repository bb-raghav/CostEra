package com.costera.app.data

import com.costera.app.model.Product
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.supervisorScope

/**
 * Reuses the existing Firestore catalog and offer reads. These records do not
 * carry a freshness guarantee, retailer URL, or fee breakdown, so this adapter
 * deliberately exposes only the stored listed price and provenance.
 */
class FirestoreCatalogOfferSearchAdapter(
    private val productRepository: ProductRepository = ProductRepository(),
    private val searchRepository: ProductSearchRepository = ProductSearchRepository(productRepository),
    private val maxCatalogCandidates: Int = 12
) : RetailerSearchAdapter {
    override val descriptor = RetailerProviderDescriptor(
        id = "costera_firestore_catalog",
        displayName = "Costera catalog",
        isConfigured = true
    )

    override suspend fun search(request: RetailerSearchRequest): RetailerSearchBatch {
        val candidates = awaitProducts(request.query)
            .asSequence()
            .filterNot(FirestoreProduct::isSampleData)
            .take(maxCatalogCandidates)
            .toList()
        val offerCandidates = request.intendedProduct?.let { intended ->
            candidates.filter { candidate -> candidate.matchesExactly(intended) }
        } ?: candidates
        val identityMatchUnconfirmed = request.intendedProduct != null &&
            candidates.isNotEmpty() && offerCandidates.isEmpty()

        val results = supervisorScope {
            offerCandidates.map { product ->
                async {
                    val offers = try {
                        Result.success(awaitOffers(product.id))
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                    product to offers
                }
            }.awaitAll()
        }

        val offers = mutableListOf<RetailerOffer>()
        var failedOfferLookups = 0
        var failureReason: RetailerSearchFailureReason? = null
        for ((product, result) in results) {
            val found = result.getOrElse { error ->
                failedOfferLookups += 1
                failureReason = classify(error)
                emptyList()
            }
            offers += found.mapNotNull { offer -> offer.toRetailerOffer(product) }
        }

        val warnings = buildList {
            if (failedOfferLookups > 0) {
                val detail = when (failureReason) {
                RetailerSearchFailureReason.ACCESS_DENIED ->
                    "Firestore denied access to retailer offer records."
                RetailerSearchFailureReason.AUTHENTICATION_REQUIRED ->
                    "Sign in is required to read some retailer offer records."
                RetailerSearchFailureReason.NETWORK ->
                    "Some Firestore offer records could not be reached."
                RetailerSearchFailureReason.TIMEOUT ->
                    "Some Firestore offer reads timed out."
                else -> "Some catalog offer lookups failed."
                }
                add("$failedOfferLookups offer lookup(s) failed. $detail")
            }
            if (identityMatchUnconfirmed) {
                add("A catalog listing did not confirm the scanned product's exact brand, variant, and pack. No offer was compared.")
            }
        }
        return RetailerSearchBatch(
            offers = offers,
            catalogProducts = candidates,
            warnings = warnings,
            failureReason = failureReason,
            identityMatchUnconfirmed = identityMatchUnconfirmed
        )
    }

    private suspend fun awaitProducts(query: String): List<FirestoreProduct> =
        suspendCancellableCoroutine { continuation ->
            searchRepository.searchProducts(
                query = query,
                onSuccess = { if (continuation.isActive) continuation.resume(it) },
                onError = { if (continuation.isActive) continuation.resumeWithException(it) }
            )
        }

    private suspend fun awaitOffers(productId: String): List<Product> =
        suspendCancellableCoroutine { continuation ->
            productRepository.getOffersForProduct(
                productId = productId,
                onSuccess = { if (continuation.isActive) continuation.resume(it) },
                onError = { if (continuation.isActive) continuation.resumeWithException(it) }
            )
        }

    private fun FirestoreProduct.matchesExactly(
        intended: RetailerOfferIdentity
    ): Boolean {
        val catalogIdentity = RetailerOfferIdentity(
            sourceProductId = id,
            name = name,
            brand = brand.takeIf(String::isNotBlank),
            category = category.takeIf(String::isNotBlank),
            packSizeDescription = "$quantity $unit",
            quantity = quantity.takeIf { it > 0.0 && it.isFinite() },
            unit = unit.takeIf(String::isNotBlank)
        )
        return com.costera.app.domain.RetailerOfferGrouping.matchesExactly(catalogIdentity, intended)
    }

    private fun classify(error: Throwable): RetailerSearchFailureReason = when {
        error is FirebaseFirestoreException -> {
            val diagnostic = error.message.orEmpty().uppercase()
            when {
                "PERMISSION_DENIED" in diagnostic -> RetailerSearchFailureReason.ACCESS_DENIED
                "UNAUTHENTICATED" in diagnostic -> RetailerSearchFailureReason.AUTHENTICATION_REQUIRED
                "UNAVAILABLE" in diagnostic -> RetailerSearchFailureReason.NETWORK
                "DEADLINE_EXCEEDED" in diagnostic -> RetailerSearchFailureReason.TIMEOUT
                else -> RetailerSearchFailureReason.PROVIDER_ERROR
            }
        }
        error is SocketTimeoutException -> RetailerSearchFailureReason.TIMEOUT
        error is UnknownHostException || error is IOException -> RetailerSearchFailureReason.NETWORK
        else -> RetailerSearchFailureReason.PROVIDER_ERROR
    }

    private fun Product.toRetailerOffer(product: FirestoreProduct): RetailerOffer? {
        if (!price.isFinite() || price < 0.0 || platform.isBlank()) return null
        return RetailerOffer(
            retailerName = platform,
            sourceName = "Costera Firestore catalog",
            identity = RetailerOfferIdentity(
                sourceProductId = product.id,
                name = product.name,
                brand = product.brand.takeIf(String::isNotBlank),
                category = product.category.takeIf(String::isNotBlank),
                quantity = product.quantity.takeIf { it > 0.0 && it.isFinite() },
                unit = product.unit.takeIf(String::isNotBlank)
            ),
            sellingPrice = price,
            isAvailable = true
        )
    }
}
