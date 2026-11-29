package com.costera.app.data

class InstamartRetailerSearchAdapter(
    private val gateway: InstamartMcpGateway?
) : RetailerSearchAdapter {
    override val descriptor = RetailerProviderDescriptor(
        id = "swiggy_instamart",
        displayName = "Swiggy Instamart",
        isConfigured = gateway != null,
        unavailableReason = if (gateway == null) {
            "The MCP client requires an authenticated OAuth 2.1/PKCE bridge and selected delivery location in Android."
        } else null
    )

    override suspend fun search(request: RetailerSearchRequest): RetailerSearchBatch {
        val activeGateway = gateway ?: throw RetailerSearchUnavailableException(
            RetailerSearchFailureReason.AUTHENTICATION_REQUIRED,
            "Swiggy Instamart authentication is not configured."
        )
        val location = request.deliveryLocation ?: throw RetailerSearchUnavailableException(
            RetailerSearchFailureReason.LOCATION_REQUIRED,
            "Select a serviceable Swiggy address before searching Instamart."
        )
        return RetailerSearchBatch(offers = activeGateway.search(request.query.trim(), location))
    }
}
