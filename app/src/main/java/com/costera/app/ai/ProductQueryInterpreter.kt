
package com.costera.app.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import org.json.JSONObject

data class ProductSearchQuery(
    val product: String,
    val brand: String?,
    val quantity: Double?,
    val unit: String?,
    val intent: String
)

class ProductQueryInterpreter {

    private val model = Firebase.ai(
        backend = GenerativeBackend.googleAI()
    ).generativeModel(
        modelName = "gemini-2.5-flash"
    )

    suspend fun interpret(query: String): ProductSearchQuery {
        require(query.isNotBlank()) {
            "Search query cannot be empty"
        }

        val prompt = """
            You are the product search interpreter for CostEra,
            an Indian grocery price comparison application.

            Extract information from the user's search.

            Return ONLY a valid JSON object containing:
            - product: product or category name
            - brand: brand name, or null if unspecified
            - quantity: numeric quantity, or null
            - unit: kg, g, L, ml, piece, or null
            - intent: find_cheapest, compare, or search

            Rules:
            - Do not invent missing information.
            - Do not invent product prices.
            - Normalize kilograms to kg and litres to L.
            - Keep product variants distinguishable.
            - Do not include markdown formatting.

            User search: ${query.trim()}
        """.trimIndent()

        val response = model.generateContent(prompt)

        val jsonText = response.text
            ?: throw IllegalStateException(
                "Gemini returned an empty response"
            )

        val cleanedJson = jsonText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val json = JSONObject(cleanedJson)

        fun optionalString(key: String): String? {
            if (json.isNull(key)) return null

            return json.optString(key)
                .trim()
                .takeIf { it.isNotEmpty() }
        }

        val product = json.getString("product").trim()

        require(product.isNotEmpty()) {
            "Gemini did not identify a product"
        }

        return ProductSearchQuery(
            product = product,
            brand = optionalString("brand"),
            quantity = if (json.isNull("quantity")) {
                null
            } else {
                json.optDouble("quantity")
                    .takeIf { !it.isNaN() }
            },
            unit = optionalString("unit"),
            intent = json.optString("intent", "search")
        )
    }
}
