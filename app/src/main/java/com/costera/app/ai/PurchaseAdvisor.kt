package com.costera.app.ai

import com.costera.app.domain.*
import org.json.JSONObject
import java.util.Locale

private fun amount(value: Double) = String.format(Locale.ROOT, "₹%.2f", value)

data class AdvisorEvidence(
    val title: String,
    val optionId: String?,
    val advantages: Map<String, String>,
    val disadvantages: Map<String, String> = emptyMap(),
    val missing: List<String> = emptyList()
) {
    companion object {
        fun listed(
            result: ComparisonResult,
            recommendation: ProductComparisonRecommendation = ProductComparisonRecommendationBuilder.from(result)
        ): AdvisorEvidence {
            val offer = result.cheapestProduct
            val facts = mutableMapOf("listed" to "${offer.platform} has the lowest listed price at ${amount(offer.price)}.")
            val unitOffer = recommendation.bestUnitPriceOffer
            if (unitOffer != null) {
                val unit = when (unitOffer.unit.lowercase()) { "ml", "l" -> "L"; "kg", "g" -> "kg"; else -> "piece" }
                facts["unit"] = "${unitOffer.platform} offers the best listed unit value at ${amount(PriceCalculator.calculateStandardUnitPrice(unitOffer))} per $unit."
            }
            if (result.sortedProducts.size > 1) facts["spread"] = "The difference between highest and lowest listed prices is ${amount(result.savings)}."
            return AdvisorEvidence("Compare listed prices", null, facts, missing = listOf("Checkout fees and discounts", "Verified offline checkout price"))
        }

        /** Inputs must describe the same basket, location and time. Empty fee provenance is unknown. */
        fun basket(results: List<CartResult>, verifiedFees: Set<String> = emptySet(),
                   offlinePlatforms: Set<String> = emptySet(), beforeAdding: List<CartResult> = emptyList()): AdvisorEvidence {
            val complete = results.filter { it.isComplete }
            val known = complete.filter { it.platform in verifiedFees }
            val winner = CartComparisonEngine.findCheapestCompleteCart(known)
            if (winner == null || known.size != complete.size) {
                val basket = complete.minByOrNull { it.subtotal }
                return AdvisorEvidence("Basket comparison incomplete", null,
                    mapOf("subtotal" to (basket?.let { "${it.platform} has a listed subtotal of ${amount(it.subtotal)}." } ?: "No platform covers the full basket.")),
                    missing = listOf("Confirmed checkout charges for every complete basket"))
            }
            val facts = mutableMapOf("total" to "${winner.platform} has the lowest complete checkout total of ${amount(winner.finalTotal)}.",
                "discount" to "The checkout includes a discount of ${amount(winner.discount)}.")
            val costs = mutableMapOf("fees" to "Delivery is ${amount(winner.deliveryFee)}, handling is ${amount(winner.handlingFee)} and the platform fee is ${amount(winner.platformFee)}.")
            if (winner.deliveryFee > winner.discount) costs["delivery"] = "Delivery costs more than the discount."
            val offline = known.filter { it.platform in offlinePlatforms }.minByOrNull { it.finalTotal }
            val online = known.filter { it.platform !in offlinePlatforms }.minByOrNull { it.finalTotal }
            if (offline != null && online != null && offline.finalTotal < online.finalTotal)
                facts["offline"] = "The verified offline basket costs ${amount(online.finalTotal - offline.finalTotal)} less than the cheapest online basket."
            beforeAdding.firstOrNull { it.platform == winner.platform && it.isComplete }?.let {
                facts["basket"] = if (it.deliveryFee == winner.deliveryFee) "Adding this item leaves the delivery fee unchanged."
                else "Adding this item changes delivery from ${amount(it.deliveryFee)} to ${amount(winner.deliveryFee)}."
            }
            return AdvisorEvidence("Lowest complete checkout", winner.platform, facts, costs)
        }

        fun purchase(result: PurchaseWorthinessResult) = AdvisorEvidence("Purchase assessment", null,
            mapOf("verdict" to result.reason), missing = if (result.verdict == PurchaseVerdict.INSUFFICIENT_DATA) listOf("Reference price or budget") else emptyList())

        fun bulk(result: BulkPurchaseResult) = AdvisorEvidence("Pack comparison", null,
            mapOf("bulk" to "For the required quantity, individual packs cost ${amount(result.individualTotal)} and bulk packs cost ${amount(result.bulkTotal)}. The calculator reports ${result.cheaperOption.lowercase()} value."))
    }
}

data class PurchaseAdvice(val recommendationTitle: String, val recommendedOptionId: String?, val reasoning: String,
    val advantages: List<String>, val disadvantages: List<String>, val caveats: List<String>, val confidence: String,
    val missingInformation: List<String>)

class PurchaseAdvisor(private val client: InferenceClient = FirebaseInference) {
    suspend fun explain(evidence: AdvisorEvidence): Inference<PurchaseAdvice> = aiRequest {
        val record = JSONObject().put("option", if (evidence.optionId == null) "none" else "winner")
            .put("advantages", JSONObject(evidence.advantages)).put("disadvantages", JSONObject(evidence.disadvantages))
            .put("missingInformation", org.json.JSONArray(evidence.missing))
        val reply = client.explain(record.toString())
        val selection = reply.value
        verify(selection.recommendedOptionId == record.getString("option"))
        val reason = evidence.advantages[selection.reasoning] ?: throw AIException(AIError.INVALID)
        fun selected(ids: List<String>, allowed: Map<String,String>): List<String> {
            verify(ids.size <= allowed.size && ids.distinct().size == ids.size)
            return ids.map { allowed[it] ?: throw AIException(AIError.INVALID) }
        }
        Inference(PurchaseAdvice(evidence.title, evidence.optionId, reason,
            selected(selection.advantages, evidence.advantages).filter { it != reason },
            selected(selection.disadvantages, evidence.disadvantages),
            if (evidence.missing.isEmpty()) emptyList() else listOf("Comparison is incomplete."),
            if (evidence.missing.isEmpty()) "Based on supplied calculations" else "Limited by missing information",
            evidence.missing), reply.source)
    }
}
