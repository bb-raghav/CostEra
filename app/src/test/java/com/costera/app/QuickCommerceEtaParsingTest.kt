package com.costera.app

import com.costera.app.data.parseQuickCommerceEtaMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickCommerceEtaParsingTest {
    @Test
    fun parsesSingleExplicitEstimate() {
        assertEquals(8, parseQuickCommerceEtaMinutes("8 mins"))
        assertEquals(12, parseQuickCommerceEtaMinutes("12 minutes"))
    }

    @Test
    fun rejectsRangesAndUnstructuredEtaText() {
        assertNull(parseQuickCommerceEtaMinutes("8-12 mins"))
        assertNull(parseQuickCommerceEtaMinutes("about 8 mins"))
        assertNull(parseQuickCommerceEtaMinutes(null))
    }
}
