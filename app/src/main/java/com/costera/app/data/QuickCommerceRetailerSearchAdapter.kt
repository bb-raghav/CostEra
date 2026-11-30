package com.costera.app.data

import com.costera.app.BuildConfig
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.google.firebase.auth.FirebaseAuth
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class QuickCommerceRetailerSearchAdapter(
    private val baseUrl: String = BuildConfig.QUICKCOMMERCE_WORKER_URL,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : RetailerSearchAdapter {
    override val descriptor = RetailerProviderDescriptor(
        "quickcommerce_api", "QuickCommerce retailers", baseUrl.isNotBlank(),
        if (baseUrl.isBlank()) "Set COSTERA_WORKER_URL in Gradle properties." else null
    )

    override suspend fun search(request: RetailerSearchRequest): RetailerSearchBatch {
        var stage = "delivery_location_validation"
        try {
        val loc = request.deliveryLocation ?: throw RetailerSearchUnavailableException(RetailerSearchFailureReason.LOCATION_REQUIRED, "Choose a delivery location.")
        val lat = loc.latitude ?: throw RetailerSearchUnavailableException(RetailerSearchFailureReason.LOCATION_REQUIRED, "Delivery latitude is required.")
        val lon = loc.longitude ?: throw RetailerSearchUnavailableException(RetailerSearchFailureReason.LOCATION_REQUIRED, "Delivery longitude is required.")
        stage = "firebase_anonymous_auth"
        val existingUser = auth.currentUser
        Log.i(TAG, "stage=" + stage + " action=" + if (existingUser == null) "sign_in_start" else "existing_user")
        val user = existingUser ?: suspendCancellableCoroutine { c ->
            auth.signInAnonymously().addOnSuccessListener { result ->
                val signedIn = result.user
                if (signedIn == null) c.resumeWithException(IllegalStateException("Guest sign-in did not return a user."))
                else c.resume(signedIn)
            }.addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
        }
        Log.i(TAG, "stage=" + stage + " result=success")
        stage = "firebase_id_token"
        val token = suspendCancellableCoroutine<String> { c ->
            user.getIdToken(false).addOnSuccessListener { result ->
                val value = result.token
                if (value.isNullOrBlank()) c.resumeWithException(IllegalStateException("Firebase authentication token unavailable."))
                else c.resume(value)
            }.addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
        }
        Log.i(TAG, "stage=" + stage + " result=success")
        val body = JSONObject().put("query", request.query.trim()).put("latitude", lat).put("longitude", lon)
            .put("platforms", JSONArray(listOf("BlinkIt", "Zepto", "Swiggy", "Amazon", "Flipkart")))
        stage = "worker_search_http"
        val result = post("/api/search", body, token)
        stage = "worker_search_response_parse"
        val offers = mutableListOf<RetailerOffer>()
        val rows = result.optJSONArray("offers") ?: JSONArray()
        for (i in 0 until rows.length()) {
            val item = rows.optJSONObject(i) ?: continue
            val name = item.optString("name").takeIf(String::isNotBlank) ?: continue
            val retailer = item.optString("retailer").takeIf(String::isNotBlank) ?: continue
            val sla = item.optString("sla").takeIf(String::isNotBlank)
            val fetchedAt = item.optString("fetchedAt").takeIf(String::isNotBlank)
                ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }
                ?: System.currentTimeMillis()
            offers += RetailerOffer(
                retailerName = retailer, sourceName = "QuickCommerce API",
                identity = RetailerOfferIdentity(item.optString("sourceId").takeIf(String::isNotBlank), name,
                    item.optString("brand").takeIf(String::isNotBlank), packSizeDescription = item.optString("quantity").takeIf(String::isNotBlank)),
                sellingPrice = parseQuickCommercePrice(item.opt("price")),
                mrp = parseQuickCommercePrice(item.opt("mrp")),
                isAvailable = if (item.has("available") && !item.isNull("available")) item.optBoolean("available") else null,
                estimatedDeliveryMinutes = parseQuickCommerceEtaMinutes(sla),
                productUrl = item.optString("deepLink").takeIf { it.startsWith("https://") },
                priceUpdatedAtEpochMillis = fetchedAt,
                imageUrl = item.optString("imageUrl").takeIf(String::isNotBlank)
            )
        }
        val missing = offers.filter { it.estimatedDeliveryMinutes == null }.map { it.retailerName }.distinct().filter { it in setOf("BlinkIt", "Zepto", "Swiggy") }
        val estimates = if (missing.isEmpty()) emptyMap() else runCatching {
            stage = "worker_eta_http"
            val eta = post("/api/eta", JSONObject().put("latitude", lat).put("longitude", lon).put("platforms", JSONArray(missing)), token)
            stage = "worker_eta_response_parse"
            val output = mutableMapOf<String, Int>()
            val etaRows = eta.optJSONArray("results") ?: JSONArray()
            for (i in 0 until etaRows.length()) {
                val row = etaRows.optJSONObject(i) ?: continue
                val text = row.optString("eta")
                parseQuickCommerceEtaMinutes(text)?.let { output[row.optString("platform")] = it }
            }
            output
        }.getOrDefault(emptyMap())
        val failed = result.optJSONArray("failedPlatforms")
        val warnings = (0 until (failed?.length() ?: 0)).map { "${failed!!.optString(it)} returned no results." }
        Log.i(TAG, "stage=retailer_mapping result=success offers=" + offers.size)
        return RetailerSearchBatch(
            offers = offers.map { if (it.estimatedDeliveryMinutes == null) it.copy(estimatedDeliveryMinutes = estimates[it.retailerName]) else it },
            warnings = warnings
        )
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            val root = generateSequence(error as Throwable?) { it.cause }.last()
            Log.e(TAG, "stage=" + stage + " exception=" + error.javaClass.name + " rootCause=" + root.javaClass.name)
            throw error
        }
    }

    private suspend fun post(path: String, json: JSONObject, token: String): JSONObject = withContext(Dispatchers.IO) {
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 10000; readTimeout = 25000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            val endpoint = URL(baseUrl.trimEnd('/') + path)
            Log.i(TAG, "stage=worker_http_request method=POST url=" + endpoint.protocol + "://" + endpoint.host + path)
            connection.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            Log.i(TAG, "stage=worker_http_response status=" + code + " body=" + redactResponseBody(response))
            if (code !in 200..299) throw RetailerSearchUnavailableException(
                if (code == 401) RetailerSearchFailureReason.AUTHENTICATION_REQUIRED else RetailerSearchFailureReason.PROVIDER_ERROR,
                when (code) { 402 -> "QuickCommerce credits are exhausted."; 429 -> "Search limit reached."; 401 -> "Sign in again to continue."; else -> "Retailer search service failed." }
            )
            JSONObject(response)
        } finally { connection.disconnect() }
    }

    private fun redactResponseBody(body: String): String {
        val sensitive = Regex("""(?i)("(?:authorization|token|api[_-]?key|query|latitude|longitude|coordinates|address)"\s*:\s*)("[^"]*"|[^,}]+)""")
        return sensitive.replace(body) { match -> match.groupValues[1] + "\"[REDACTED]\"" }.take(2_000)
    }

    private companion object {
        const val TAG = "CosteraQuickCommerce"
    }
}

/**
 * Parses a provider money value without JSONObject.optDouble's missing-field
 * default of 0. Missing, malformed, non-finite and non-positive prices remain
 * unknown instead of becoming a displayed zero price.
 */
internal fun parseQuickCommercePrice(value: Any?): Double? {
    val parsed = when (value) {
        is Number -> value.toDouble()
        is String -> value.trim().toDoubleOrNull()
        else -> null
    } ?: return null
    return parsed.takeIf { it.isFinite() && it > 0.0 }
}

internal fun parseQuickCommerceEtaMinutes(value: String?): Int? {
    val match = Regex("""^\s*(\d+)\s*(?:min|mins|minute|minutes)\s*$""", RegexOption.IGNORE_CASE)
        .matchEntire(value.orEmpty()) ?: return null
    return match.groupValues[1].toIntOrNull()
}
