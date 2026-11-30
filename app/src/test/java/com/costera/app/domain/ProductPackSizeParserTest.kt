package com.costera.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductPackSizeParserTest {
    @Test fun parsesOpenFactsQuantityTextAndUnit() {
        assertEquals(ProductPackSizeParser.parse(null, null, "1 pack (500 ml)"), ParsedPackSize(500.0, "ml"))
        assertEquals(ProductPackSizeParser.parse(null, null, "1 L"), ParsedPackSize(1.0, "l"))
    }

    @Test fun prefersStructuredVerifiedQuantity() {
        assertEquals(ParsedPackSize(250.0, "g"), ProductPackSizeParser.parse(250.0, "grams", "250 g"))
    }

    @Test fun refusesAmbiguousMultipackAndInvalidValues() {
        assertNull(ProductPackSizeParser.parse(null, null, "2 x 250 ml"))
        assertNull(ProductPackSizeParser.parse(null, null, "100 ml + 50 ml"))
        assertNull(ProductPackSizeParser.parse(-1.0, "g", null))
    }
}
