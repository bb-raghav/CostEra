package com.costera.app.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

object AIConfiguration {
    const val CLOUD_MODEL = "gemini-3.5-flash-lite"
}

enum class AIError(val hint: String) {
    NETWORK("Could not reach Gemini. Check your connection and retry."),
    QUOTA("Gemini is busy or the request quota is exhausted. Try again later."),
    CONFIGURATION("Firebase access was denied. Check AI Logic and App Check registration."),
    EMPTY("Gemini returned no answer. Try again."),
    INVALID("The answer could not be verified against the supplied information."),
    UNAVAILABLE("Inference is currently unavailable. Try again later.")
}

class AIException(val reason: AIError) : Exception(reason.name)

suspend fun <T : Any> aiRequest(timeoutMillis: Long = 45_000, block: suspend () -> T): T {
    try {
        return withTimeoutOrNull(timeoutMillis) { block() } ?: throw AIException(AIError.NETWORK)
    } catch (e: CancellationException) {
        throw e
    } catch (e: AIException) {
        throw e
    } catch (e: Exception) {
        // SDKs wrap backend errors differently by version. Only a fixed message reaches the UI.
        val causes = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
        val diagnostic = causes.joinToString { it.javaClass.simpleName + " " + it.message }.lowercase()
        throw AIException(when {
            listOf("quota", "429", "resource_exhausted").any(diagnostic::contains) -> AIError.QUOTA
            listOf("403", "401", "permission_denied", "permission denied", "app check", "firebaseapp", "api key", "model not found").any(diagnostic::contains) -> AIError.CONFIGURATION
            causes.any { it is kotlinx.serialization.SerializationException } -> AIError.INVALID
            causes.any { it is IOException } || "network" in diagnostic -> AIError.NETWORK
            else -> AIError.UNAVAILABLE
        })
    }
}

internal fun requireAnswer(value: String?): String =
    value?.trim()?.takeIf(String::isNotEmpty)?.take(500) ?: throw AIException(AIError.EMPTY)

object GeminiGateway {
    suspend fun connectivity(): String = aiRequest {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(AIConfiguration.CLOUD_MODEL)
        val reply = model.generateContent("Explain in one sentence why comparing the final payable cost of a product is more useful than comparing only its displayed selling price.")
        requireAnswer(reply.text)
    }
}
