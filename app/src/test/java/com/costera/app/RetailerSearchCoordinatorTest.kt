package com.costera.app

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.data.RetailerProviderDescriptor
import com.costera.app.data.RetailerProviderSearchState
import com.costera.app.data.RetailerSearchAdapter
import com.costera.app.data.RetailerSearchBatch
import com.costera.app.data.RetailerSearchCoordinator
import com.costera.app.data.RetailerSearchProgress
import com.costera.app.data.RetailerSearchRequest
import com.costera.app.data.RetailerSearchFailureReason
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RetailerSearchCoordinatorTest {
    @Test
    fun providersRunIndependentlyAndSuccessfulResultsSurviveAnotherProviderFailure() = runBlocking {
        val success = adapter("fast", "Fast provider") {
            delay(5)
            RetailerSearchBatch(offers = listOf(offer("Zepto", 49.0)))
        }
        val failed = adapter("broken", "Broken provider") {
            throw IOException("offline")
        }
        val disabled = RetailerProviderDescriptor(
            id = "disabled",
            displayName = "Not connected",
            isConfigured = false,
            unavailableReason = "Authentication is not configured."
        )

        val updates = RetailerSearchCoordinator(
            adapters = listOf(success, failed),
            unavailableProviders = listOf(disabled)
        ).search(RetailerSearchRequest("milk")).toList()

        assertTrue(updates.any { it.provider.id == "fast" && it.state == RetailerProviderSearchState.SEARCHING })
        assertTrue(updates.any {
            it.provider.id == "fast" &&
                it.state == RetailerProviderSearchState.SUCCEEDED &&
                it.batch.offers.single().sellingPrice == 49.0
        })
        assertTrue(updates.any {
            it.provider.id == "broken" &&
                it.state == RetailerProviderSearchState.FAILED &&
                it.failureReason == RetailerSearchFailureReason.NETWORK
        })
        assertTrue(updates.any {
            it.provider.id == "disabled" && it.state == RetailerProviderSearchState.UNAVAILABLE
        })
    }

    @Test
    fun malformedOfferIsDroppedAndProviderResultIsPartial() = runBlocking {
        val provider = adapter("provider", "Provider") {
            RetailerSearchBatch(
                offers = listOf(
                    offer("Blinkit", 30.0),
                    offer("Blinkit", Double.NaN)
                )
            )
        }
        val update = RetailerSearchCoordinator(listOf(provider))
            .search(RetailerSearchRequest("salt"))
            .toList()
            .last()

        assertEquals(RetailerProviderSearchState.PARTIAL, update.state)
        assertEquals(1, update.batch.offers.size)
        assertTrue(update.message?.contains("invalid offer") == true)
    }

    @Test
    fun intendedVariantAndPackConflictsAreExcludedFromComparison() = runBlocking {
        val provider = adapter("provider", "Provider") {
            RetailerSearchBatch(offers = listOf(offer("Zepto", 49.0)))
        }
        val baseIdentity = offer("User selection", 49.0).identity

        val variantMismatch = RetailerSearchCoordinator(listOf(provider))
            .search(RetailerSearchRequest("milk", intendedProduct = baseIdentity.copy(variant = "Toned")))
            .toList()
            .last()
        assertTrue(variantMismatch.batch.offers.isEmpty())
        assertEquals(1, variantMismatch.batch.unverifiedOffers.size)
        assertTrue(variantMismatch.batch.identityMatchUnconfirmed)

        val packMismatch = RetailerSearchCoordinator(listOf(provider))
            .search(RetailerSearchRequest("milk", intendedProduct = baseIdentity.copy(quantity = 2.0)))
            .toList()
            .last()
        assertTrue(packMismatch.batch.offers.isEmpty())
        assertEquals(1, packMismatch.batch.unverifiedOffers.size)
        assertTrue(packMismatch.batch.identityMatchUnconfirmed)
    }

    @Test
    fun partialBatchKeepsFirestoreAccessFailureVisible() = runBlocking {
        val provider = adapter("catalog", "Costera catalog") {
            RetailerSearchBatch(
                warnings = listOf("Firestore denied access to retailer offer records."),
                failureReason = RetailerSearchFailureReason.ACCESS_DENIED
            )
        }

        val update = RetailerSearchCoordinator(listOf(provider))
            .search(RetailerSearchRequest("milk"))
            .toList()
            .last()

        assertEquals(RetailerProviderSearchState.FAILED, update.state)
        assertEquals(RetailerSearchFailureReason.ACCESS_DENIED, update.failureReason)
        assertTrue(update.message.orEmpty().contains("Firestore denied"))
    }

    @Test
    fun providerTimeoutIsReportedWithoutCancellingTheSearchFlow() = runBlocking {
        val slow = adapter("slow", "Slow provider") {
            delay(1_000)
            RetailerSearchBatch()
        }
        val fast = adapter("fast", "Fast provider") {
            RetailerSearchBatch(offers = listOf(offer("Amazon", 100.0)))
        }

        val updates = RetailerSearchCoordinator(
            adapters = listOf(slow, fast),
            requestTimeoutMillis = 20
        ).search(RetailerSearchRequest("soap")).toList()

        assertTrue(updates.any {
            it.provider.id == "slow" &&
                it.failureReason == RetailerSearchFailureReason.TIMEOUT
        })
        assertTrue(updates.any {
            it.provider.id == "fast" && it.state == RetailerProviderSearchState.SUCCEEDED
        })
    }

    private fun adapter(
        id: String,
        name: String,
        operation: suspend (RetailerSearchRequest) -> RetailerSearchBatch
    ) = object : RetailerSearchAdapter {
        override val descriptor = RetailerProviderDescriptor(id, name, isConfigured = true)
        override suspend fun search(request: RetailerSearchRequest) = operation(request)
    }

    private fun offer(retailer: String, price: Double) = RetailerOffer(
        retailerName = retailer,
        sourceName = "test fixture",
        identity = RetailerOfferIdentity(
            sourceProductId = "milk-1",
            name = "Milk",
            brand = "Brand",
            variant = "Full cream",
            quantity = 1.0,
            unit = "L"
        ),
        sellingPrice = price
    )
}
