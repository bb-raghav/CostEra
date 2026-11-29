package com.costera.app.ai

import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import kotlinx.serialization.Serializable

@Serializable
@Generable(description = "Tentative attributes extracted from supplied product text")
data class ProductInterpretation(
    @Guide(description = "Copy the product name using only words from the record") val normalizedProductName: String,
    @Guide(description = "Copy brand verbatim, or empty string if unknown") val brand: String,
    @Guide(description = "Copy variant verbatim, or empty string if unknown") val variant: String,
    @Guide(description = "Use food, beauty, personal care, pet food, household, general, or unknown") val category: String,
    @Guide(description = "Verbatim quantity from the input, empty if missing") val quantity: String,
    @Guide(description = "Verbatim measurement unit, empty if missing") val unit: String,
    @Guide(description = "Confidence from zero to one") val confidence: Double,
    @Guide(description = "Short list of missing or ambiguous field names") val ambiguityFlags: List<String>,
    @Guide(description = "One brief sentence about identity only") val explanation: String
) { companion object }

@Serializable
@Generable(description = "Classification of a short consumer product description")
data class ProductClassification(
    @Guide(description = "FOOD, BEAUTY, PERSONAL_CARE, PET_FOOD, HOUSEHOLD, GENERAL, or UNKNOWN") val category: String,
    @Guide(description = "Confidence score between zero and one") val confidence: Double,
    @Guide(description = "True when information is insufficient to confidently classify") val needsReview: Boolean
) { companion object }

@Serializable
@Generable(description = "Assessment of the two supplied product identities")
data class MatchAssessment(
    @Guide(description = "SAME_PRODUCT, SAME_PRODUCT_DIFFERENT_PACK_SIZE, SIMILAR_PRODUCT, DIFFERENT_PRODUCT, or INSUFFICIENT_INFORMATION") val classification: String,
    val confidence: Double,
    @Guide(description = "Names of matching fields only") val matchingAttributes: List<String>,
    @Guide(description = "Names of conflicting fields only") val conflictingAttributes: List<String>,
    val explanation: String
) { companion object }

@Serializable
@Generable(description = "Select only identifiers from the supplied evidence. Never generate prices or prose.")
data class AdvisorSelection(
    val recommendedOptionId: String,
    @Guide(description = "ID of a supplied supporting fact") val reasoning: String,
    @Guide(description = "IDs of supplied advantages") val advantages: List<String>,
    @Guide(description = "IDs of supplied trade-offs") val disadvantages: List<String>
) { companion object }
