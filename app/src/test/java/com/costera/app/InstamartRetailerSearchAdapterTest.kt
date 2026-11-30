package com.costera.app

import com.costera.app.data.InstamartMcpGateway
import com.costera.app.data.InstamartRetailerSearchAdapter
import com.costera.app.data.RetailerDeliveryLocation
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.data.RetailerSearchFailureReason
import com.costera.app.data.RetailerSearchRequest
import com.costera.app.data.RetailerSearchUnavailableException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InstamartRetailerSearchAdapterTest {
    @Test
    fun reportsUnavailableWhenAuthenticatedMcpGatewayIsNotConfigured() {
        val adapter = InstamartRetailerSearchAdapter(gateway = null)
        assertFalse(adapter.descriptor.isConfigured)

        val error = assertThrows(RetailerSearchUnavailableException::class.java) {
            runBlocking { adapter.search(RetailerSearchRequest("milk")) }
        }
        assertEquals(RetailerSearchFailureReason.AUTHENTICATION_REQUIRED, error.reason)
    }

    @Test
    fun requiresSelectedDeliveryLocationBeforeCallingGateway() {
        var called = false
        val gateway = InstamartMcpGateway { _, _ ->
            called = true
            emptyList()
        }
        val adapter = InstamartRetailerSearchAdapter(gateway)

        val error = assertThrows(RetailerSearchUnavailableException::class.java) {
            runBlocking { adapter.search(RetailerSearchRequest("milk")) }
        }
        assertEquals(RetailerSearchFailureReason.LOCATION_REQUIRED, error.reason)
        assertFalse(called)
    }

    @Test
    fun forwardsSearchAndLocationToTheAuthenticatedGateway() = runBlocking {
        var receivedQuery: String? = null
        var receivedLocation: RetailerDeliveryLocation? = null
        val expected = offer()
        val gateway = InstamartMcpGateway { query, location ->
            receivedQuery = query
            receivedLocation = location
            listOf(expected)
        }
        val adapter = InstamartRetailerSearchAdapter(gateway)
        val location = RetailerDeliveryLocation(retailerAddressId = "selected-address")

        val result = adapter.search(RetailerSearchRequest(" Amul milk ", location))

        assertTrue(adapter.descriptor.isConfigured)
        assertEquals("Amul milk", receivedQuery)
        assertEquals(location, receivedLocation)
        assertEquals(listOf(expected), result.offers)
    }

    private fun offer() = RetailerOffer(
        retailerName = "Swiggy Instamart",
        sourceName = "Authenticated MCP",
        identity = RetailerOfferIdentity("sku-1", "Milk", "Amul", quantity = 1.0, unit = "L"),
        sellingPrice = 65.0
    )
}
