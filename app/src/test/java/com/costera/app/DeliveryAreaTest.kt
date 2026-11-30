package com.costera.app

import com.costera.app.model.DeliveryArea
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryAreaTest {
    @Test
    fun acceptsValidSelectedLocation() {
        assertTrue(DeliveryArea("Bengaluru", 12.9716, 77.5946).hasValidCoordinates)
    }

    @Test
    fun rejectsMissingOrInvalidCoordinates() {
        assertFalse(DeliveryArea("Bengaluru", Double.NaN, 77.5946).hasValidCoordinates)
        assertFalse(DeliveryArea("Bengaluru", 91.0, 77.5946).hasValidCoordinates)
        assertFalse(DeliveryArea("Bengaluru", 12.9716, -181.0).hasValidCoordinates)
        assertFalse(DeliveryArea(" ", 12.9716, 77.5946).hasValidCoordinates)
    }

    @Test
    fun rejectsInfiniteCoordinates() {
        assertFalse(DeliveryArea("Bengaluru", Double.POSITIVE_INFINITY, 77.5946).hasValidCoordinates)
    }
}
