package com.costera.app.ai

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.costera.app.domain.ProductIdentity
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class GeminiDeviceTest {
    @Test fun localAvailability() {
        val status = runBlocking { FirebaseInference.localStatus() }
        Log.i("CosteraInferenceTest", "Local availability: " + status)
        assertTrue(status in setOf("Ready", "Download in progress", "Available to download", "Unavailable on this device"))
    }

    @Test fun hybridRoundTrip() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveGemini") == "true")
        val result = runBlocking {
            ProductIntelligence().interpret(
                ProductIdentity("Amul Gold Full Cream Milk 1 Litre", "Amul", quantity = 1.0, unit = "Litre"), "food"
            )
        }
        Log.i("CosteraInferenceTest", "Actual inference: " + result.source)
        assertTrue(result.source in setOf("On Device", "In Cloud"))
        args.getString("expectedSource")?.let { assertEquals(it, result.source) }
    }

    @Test fun liveProductClassification() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveGemini") == "true")
        val result = runBlocking {
            ProductIntelligence().classify("Amul Gold full cream milk, 1 litre")
        }
        Log.i("CosteraInferenceTest", "Classification source=" + result.source + ", requestedMode=" + result.requestedMode)
        assertEquals("FOOD", result.value.category)
        assertTrue(result.value.confidence in 0.0..1.0)
    }

    @Test fun cloudRoundTrip() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveGemini") == "true")
        assertEquals("costera-898c1", FirebaseApp.getInstance().options.projectId)
        val answer = runBlocking { GeminiGateway.connectivity() }
        assertTrue(answer.isNotBlank())
    }
}
