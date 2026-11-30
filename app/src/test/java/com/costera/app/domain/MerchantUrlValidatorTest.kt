package com.costera.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantUrlValidatorTest {
    @Test fun acceptsRealHttpsDestinationsWithoutRewritingTheHost() {
        assertEquals("https://shop.example.com/item?id=42", MerchantUrlValidator.validHttpsUrl("https://shop.example.com/item?id=42"))
    }

    @Test fun rejectsMissingMalformedOrNonHttpsDestinations() {
        assertNull(MerchantUrlValidator.validHttpsUrl(null))
        assertNull(MerchantUrlValidator.validHttpsUrl("javascript:alert(1)"))
        assertNull(MerchantUrlValidator.validHttpsUrl("https:///missing-host"))
        assertNull(MerchantUrlValidator.validHttpsUrl("https://user:pass@shop.example.com/item"))
        assertNull(MerchantUrlValidator.validHttpsUrl("not a URL"))
    }
}
