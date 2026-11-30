package com.costera.app.data

import com.costera.app.model.RetailerOffer

import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class RetailerSearchCoordinator(
    private val adapters: List<RetailerSearchAdapter>,
    private val unavailableProviders: List<RetailerProviderDescriptor> = emptyList(),
    private val requestTimeoutMillis: Long = 20_000L
) {
    init {
        require(requestTimeoutMillis > 0L)
        require((adapters.map { it.descriptor.id } + unavailableProviders.map { it.id }).distinct().size ==
            adapters.size + unavailableProviders.size) {
            "Provider IDs must be unique."
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun search(request: RetailerSearchRequest): Flow<RetailerSearchProgress> = channelFlow {
        val normalized = request.copy(query = request.query.trim())
        unavailableProviders.forEach { provider ->
            send(
                RetailerSearchProgress(
                    provider = provider,
                    state = RetailerProviderSearchState.UNAVAILABLE,
                    message = provider.unavailableReason ?: "This retailer is not connected."
                )
            )
        }

        adapters.forEach { adapter ->
            if (!adapter.descriptor.isConfigured) {
                send(
                    RetailerSearchProgress(
                        provider = adapter.descriptor,
                        state = RetailerProviderSearchState.UNAVAILABLE,
                        message = adapter.descriptor.unavailableReason ?: "This retailer is not connected."
                    )
                )
            } else {
                send(RetailerSearchProgress(adapter.descriptor, RetailerProviderSearchState.SEARCHING))
            }
        }

        adapters.filter { it.descriptor.isConfigured }.forEach { adapter ->
            launch {
                try {
                    val batch = withTimeout(requestTimeoutMillis) { adapter.search(normalized) }
                    val identityFilteredOffers = normalized.intendedProduct?.let { intended ->
                        batch.offers.filter { offer ->
                            com.costera.app.domain.RetailerOfferGrouping.matchesExactly(offer.identity, intended)
                        }
                    } ?: batch.offers
                    val identityMismatchCount = batch.offers.size - identityFilteredOffers.size
                    val validUnverifiedOffers = batch.unverifiedOffers + batch.offers
                        .filterNot { offer -> identityFilteredOffers.contains(offer) }
                        .filter(RetailerOffer::isWellFormed)
                    val validOffers = identityFilteredOffers.filter(RetailerOffer::isWellFormed)
                    val invalidOfferCount = identityFilteredOffers.size - validOffers.size
                    val identityUnconfirmed = batch.identityMatchUnconfirmed || identityMismatchCount > 0
                    val identityWarning = if (identityMismatchCount > 0) {
                        listOf("$identityMismatchCount listing(s) did not match the selected product variant and pack; excluded from comparison.")
                    } else emptyList()
                    val warnings = batch.warnings + identityWarning + if (invalidOfferCount > 0) {
                        listOf("$invalidOfferCount invalid offer record(s) were ignored.")
                    } else {
                        emptyList()
                    }
                    val safeBatch = batch.copy(
                        offers = validOffers,
                        unverifiedOffers = validUnverifiedOffers,
                        warnings = warnings,
                        identityMatchUnconfirmed = identityUnconfirmed
                    )
                    val state = when {
                        warnings.isNotEmpty() && (validOffers.isNotEmpty() || validUnverifiedOffers.isNotEmpty() || batch.catalogProducts.isNotEmpty()) ->
                            RetailerProviderSearchState.PARTIAL
                        warnings.isNotEmpty() -> RetailerProviderSearchState.FAILED
                        validOffers.isEmpty() && batch.catalogProducts.isEmpty() -> RetailerProviderSearchState.EMPTY
                        else -> RetailerProviderSearchState.SUCCEEDED
                    }
                    send(
                        RetailerSearchProgress(
                            provider = adapter.descriptor,
                            state = state,
                            batch = safeBatch,
                            message = warnings.joinToString(" ").ifBlank { null },
                            failureReason = batch.failureReason
                        )
                    )
                } catch (_: TimeoutCancellationException) {
                    send(
                        RetailerSearchProgress(
                            provider = adapter.descriptor,
                            state = RetailerProviderSearchState.FAILED,
                            message = failureMessage(RetailerSearchFailureReason.TIMEOUT),
                            failureReason = RetailerSearchFailureReason.TIMEOUT
                        )
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    val reason = classify(error)
                    send(
                        RetailerSearchProgress(
                            provider = adapter.descriptor,
                            state = RetailerProviderSearchState.FAILED,
                            message = failureMessage(reason),
                            failureReason = reason
                        )
                    )
                }
            }
        }
    }

    private fun classify(error: Exception): RetailerSearchFailureReason = when (error) {
        is RetailerSearchUnavailableException -> error.reason
        is TimeoutCancellationException, is SocketTimeoutException ->
            RetailerSearchFailureReason.TIMEOUT
        is UnknownHostException, is IOException ->
            RetailerSearchFailureReason.NETWORK
        is FirebaseFirestoreException -> {
            // Avoid enum initialization here: Firebase's Code enum accesses Android SparseArray,
            // which is unavailable in local JVM tests. Firestore's diagnostic message carries the
            // canonical status code and is safe to inspect without logging credentials.
            val diagnostic = error.message.orEmpty().uppercase()
            when {
                "PERMISSION_DENIED" in diagnostic -> RetailerSearchFailureReason.ACCESS_DENIED
                "UNAUTHENTICATED" in diagnostic -> RetailerSearchFailureReason.AUTHENTICATION_REQUIRED
                "UNAVAILABLE" in diagnostic -> RetailerSearchFailureReason.NETWORK
                "DEADLINE_EXCEEDED" in diagnostic -> RetailerSearchFailureReason.TIMEOUT
                else -> RetailerSearchFailureReason.PROVIDER_ERROR
            }
        }
        else -> RetailerSearchFailureReason.PROVIDER_ERROR
    }

    private fun failureMessage(reason: RetailerSearchFailureReason): String = when (reason) {
        RetailerSearchFailureReason.AUTHENTICATION_REQUIRED -> "Sign-in is required for this provider."
        RetailerSearchFailureReason.ACCESS_DENIED -> "This provider denied catalog access."
        RetailerSearchFailureReason.LOCATION_REQUIRED -> "Select a delivery location for this provider."
        RetailerSearchFailureReason.NETWORK -> "This provider is temporarily unreachable."
        RetailerSearchFailureReason.TIMEOUT -> "This provider did not respond in time."
        RetailerSearchFailureReason.PROVIDER_ERROR -> "This provider could not complete the search."
    }
}
