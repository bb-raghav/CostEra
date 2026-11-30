package com.costera.app.data

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity

data class RetailerDeliveryLocation(
    val retailerAddressId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    init {
        require((latitude == null) == (longitude == null)) {
            "Latitude and longitude must be provided together."
        }
        if (latitude != null && longitude != null) {
            require(latitude.isFinite() && latitude in -90.0..90.0)
            require(longitude.isFinite() && longitude in -180.0..180.0)
        }
    }
}

data class RetailerSearchRequest(
    val query: String,
    val deliveryLocation: RetailerDeliveryLocation? = null,
    val intendedProduct: RetailerOfferIdentity? = null
) {
    init {
        require(query.isNotBlank()) { "A product search query is required." }
    }
}

data class RetailerSearchBatch(
    val offers: List<RetailerOffer> = emptyList(),
    val unverifiedOffers: List<RetailerOffer> = emptyList(),
    val catalogProducts: List<FirestoreProduct> = emptyList(),
    val warnings: List<String> = emptyList(),
    val failureReason: RetailerSearchFailureReason? = null,
    val identityMatchUnconfirmed: Boolean = false
)

data class RetailerProviderDescriptor(
    val id: String,
    val displayName: String,
    val isConfigured: Boolean,
    val unavailableReason: String? = null
)

enum class RetailerProviderSearchState {
    SEARCHING,
    SUCCEEDED,
    EMPTY,
    PARTIAL,
    UNAVAILABLE,
    FAILED
}

enum class RetailerSearchFailureReason {
    AUTHENTICATION_REQUIRED,
    ACCESS_DENIED,
    LOCATION_REQUIRED,
    NETWORK,
    TIMEOUT,
    PROVIDER_ERROR
}

data class RetailerSearchProgress(
    val provider: RetailerProviderDescriptor,
    val state: RetailerProviderSearchState,
    val batch: RetailerSearchBatch = RetailerSearchBatch(),
    val message: String? = null,
    val failureReason: RetailerSearchFailureReason? = null
)

interface RetailerSearchAdapter {
    val descriptor: RetailerProviderDescriptor
    suspend fun search(request: RetailerSearchRequest): RetailerSearchBatch
}

class RetailerSearchUnavailableException(
    val reason: RetailerSearchFailureReason,
    message: String
) : Exception(message)

/**
 * Implemented by the authenticated server/MCP bridge, never by embedding OAuth
 * credentials in the Android client. The gateway owns PKCE token handling.
 */
fun interface InstamartMcpGateway {
    suspend fun search(
        query: String,
        location: RetailerDeliveryLocation
    ): List<RetailerOffer>
}
