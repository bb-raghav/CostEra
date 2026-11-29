package com.costera.app.ai

import com.costera.app.domain.ProductIdentity
import com.costera.app.domain.ProductMatchCategory
import com.costera.app.domain.ProductMatchingService
import org.json.JSONObject
import java.util.Locale

internal fun verify(condition: Boolean) {
    if (!condition) throw AIException(AIError.INVALID)
}

private fun String?.clean() = this.orEmpty().trim().lowercase(Locale.ROOT)
private fun differs(a: String?, b: String?) = a.clean().isNotEmpty() && b.clean().isNotEmpty() && a.clean() != b.clean()

// Only product fields enter prompts. Barcode conflicts are handled locally.
private fun ProductIdentity.record(category: String?) = JSONObject()
    .put("name", name.take(1800)).put("brand", brand?.take(120)).put("variant", variant?.take(120))
    .put("pack", packSize?.take(100)).put("quantity", quantity?.takeIf(Double::isFinite))
    .put("unit", unit?.take(32)).put("category", category?.take(100))

private val categories = setOf("food", "beauty", "personal care", "pet food", "household", "general", "unknown")
private val attributes = setOf("name", "brand", "variant", "category", "quantity", "unit", "pack")
private val classes = setOf("SAME_PRODUCT", "SAME_PRODUCT_DIFFERENT_PACK_SIZE", "SIMILAR_PRODUCT", "DIFFERENT_PRODUCT", "INSUFFICIENT_INFORMATION")

class ProductIntelligence(private val client: InferenceClient = FirebaseInference) {
    suspend fun classify(description: String): Inference<ProductClassification> = aiRequest {
        val input = description.trim().take(480)
        verify(input.isNotBlank())
        val response = client.classify(input)
        val category = response.value.category.trim().uppercase(Locale.ROOT)
        verify(category in setOf("FOOD", "BEAUTY", "PERSONAL_CARE", "PET_FOOD", "HOUSEHOLD", "GENERAL", "UNKNOWN"))
        verify(response.value.confidence.isFinite() && response.value.confidence in 0.0..1.0)
        response.copy(value = response.value.copy(category = category,
            needsReview = response.value.needsReview || category == "UNKNOWN" || response.value.confidence < 0.65))
    }

    suspend fun interpret(item: ProductIdentity, category: String? = null): Inference<ProductInterpretation> = aiRequest {
        val input = item.record(category)
        verify(item.name.isNotBlank())
        val reply = client.interpret(input.toString(), preferDevice = input.toString().length <= 480)
        val p = reply.value
        val words = listOfNotNull(item.name, item.brand, item.variant, item.packSize, item.quantity?.toString(), item.unit)
        fun grounded(value: String, known: String? = null): Boolean {
            if (value.isBlank()) return true
            if (!known.isNullOrBlank()) return known.equals(value, ignoreCase = true)
            val pattern = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(value.trim()) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
            return words.any(pattern::containsMatchIn)
        }
        verify(p.confidence in 0.0..1.0 && p.category.clean() in categories)
        val knownCategory = category.clean().replace('_', ' ')
        if (knownCategory in categories && knownCategory != "unknown") verify(p.category.clean() == knownCategory)
        verify(p.normalizedProductName.length in 1..200 && p.normalizedProductName.isNotBlank() &&
            item.name.contains(p.normalizedProductName, ignoreCase = true))
        verify(grounded(p.brand, item.brand) && grounded(p.variant, item.variant))
        if (p.quantity.isNotBlank()) {
            val parsed = p.quantity.toDoubleOrNull()
            verify(parsed != null && parsed.isFinite() && parsed > 0 &&
                (if (item.quantity != null) item.quantity == parsed else grounded(p.quantity)))
        }
        verify(grounded(p.unit, item.unit))
        verify(p.ambiguityFlags.size <= 8 && p.ambiguityFlags.all { it.clean() in attributes })
        val flags = (p.ambiguityFlags + listOfNotNull(
            "brand".takeIf { p.brand.isBlank() }, "quantity".takeIf { p.quantity.isBlank() },
            "unit".takeIf { p.unit.isBlank() }, "category".takeIf { p.category.clean() == "unknown" },
            "review".takeIf { p.confidence < 0.8 }
        )).distinct()
        reply.copy(value = p.copy(ambiguityFlags = flags, explanation =
            if (flags.isEmpty()) "Suggested reading of the supplied product label." else "Confirm the flagged fields against the packaging."))
    }

    suspend fun match(a: ProductIdentity, b: ProductIdentity, categoryA: String? = null, categoryB: String? = null): Inference<MatchAssessment> = aiRequest {
        val baseline = ProductMatchingService.match(a, b)
        fun local(label: String, reason: String, conflicts: List<String> = emptyList(), confidence: Double = 1.0) =
            Inference(MatchAssessment(label, confidence, emptyList(), conflicts, reason), "Kotlin")
        val conflicts = listOfNotNull("barcode".takeIf { differs(a.barcode,b.barcode) },
            "brand".takeIf { differs(a.brand,b.brand) }, "variant".takeIf { differs(a.variant,b.variant) },
            "category".takeIf { differs(categoryA,categoryB) && listOf(categoryA,categoryB).none { it.clean() == "unknown" } })
        if (conflicts.isNotEmpty()) return@aiRequest local("DIFFERENT_PRODUCT", "Conflicting " + conflicts.joinToString(), conflicts)
        if (baseline.category == ProductMatchCategory.INCOMPATIBLE && !baseline.inconclusiveTitle)
            return@aiRequest local("DIFFERENT_PRODUCT", baseline.explanation)
        if (baseline.category == ProductMatchCategory.EXACT_MATCH &&
            (!a.barcode.isNullOrBlank() || (a.name.isNotBlank() && b.name.isNotBlank())))
            return@aiRequest local("SAME_PRODUCT", baseline.explanation, confidence = baseline.confidence)
        if (baseline.category == ProductMatchCategory.DIFFERENT_PACK_SIZE)
            return@aiRequest local("SAME_PRODUCT_DIFFERENT_PACK_SIZE", baseline.explanation, confidence = baseline.confidence)

        val pair = JSONObject().put("left", a.record(categoryA)).put("right", b.record(categoryB))
        val reply = client.assess(pair.toString())
        val m = reply.value
        verify(m.classification in classes && m.confidence in 0.0..1.0)
        val cited = m.matchingAttributes + m.conflictingAttributes
        verify(cited.size <= attributes.size && cited.distinct().size == cited.size && cited.all { it in attributes })
        val left = a.record(categoryA)
        val right = b.record(categoryB)
        // A field can only support a comparison if both labels actually supply it.
        verify(cited.all { key -> left.optString(key).isNotBlank() && right.optString(key).isNotBlank() })
        // Only deterministic evidence can authorize equivalence or a pack-size substitution.
        val label = if (m.confidence < 0.8 || m.classification.startsWith("SAME_PRODUCT")) "INSUFFICIENT_INFORMATION" else m.classification
        reply.copy(value = m.copy(classification = label, explanation = when (label) {
            "INSUFFICIENT_INFORMATION" -> "Confirm brand, variant and pack on both listings."
            "SIMILAR_PRODUCT" -> "Possible alternative. Review the two labels before substituting."
            else -> "The supplied descriptions suggest different products."
        }))
    }
}
