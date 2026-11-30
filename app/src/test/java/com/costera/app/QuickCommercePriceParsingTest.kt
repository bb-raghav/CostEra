package com.costera.app

import com.costera.app.data.parseQuickCommercePrice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickCommercePriceParsingTest {
    @Test
    fun parsesPositiveNumericAndStringPrices() {
        assertEquals(36.5, parseQuickCommercePrice(36.5)!!, 0.0)
        assertEquals(36.5, parseQuickCommercePrice(" 36.5 ")!!, 0.0)
        assertEquals(36.0, parseQuickCommercePrice(36)!!, 0.0)
    }

    @Test
    fun missingMalformedZeroAndNegativePricesRemainUnknown() {
        assertNull(parseQuickCommercePrice(null))
        assertNull(parseQuickCommercePrice("not a price"))
        assertNull(parseQuickCommercePrice(""))
        assertNull(parseQuickCommercePrice(0))
        assertNull(parseQuickCommercePrice(0.0))
        assertNull(parseQuickCommercePrice(-1))
        assertNull(parseQuickCommercePrice("-0.01"))
        assertNull(parseQuickCommercePrice(Double.NaN))
        assertNull(parseQuickCommercePrice(Double.POSITIVE_INFINITY))
    }
}
