package com.costera.app.domain

/**
 * Product identity metadata used for deterministic matching.
 *
 * This is deliberately separate from shared price/catalog models: callers can
 * enrich it with variant or barcode data when a trusted source provides those fields.
 */
data class ProductIdentity(
    val name: String,
    val brand: String? = null,
    val variant: String? = null,
    val packSize: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val barcode: String? = null
)

enum class ProductMatchCategory {
    EXACT_MATCH,
    DIFFERENT_PACK_SIZE,
    SIMILAR_PRODUCT,
    INCOMPATIBLE
}

data class ProductMatchResult(
    val category: ProductMatchCategory,
    val confidence: Double,
    val explanation: String,
    val inconclusiveTitle: Boolean = false
)

object ProductMatchingService {
    fun match(left: ProductIdentity, right: ProductIdentity): ProductMatchResult {
        val leftBarcode = left.barcode.normalized()
        val rightBarcode = right.barcode.normalized()
        val leftVariant = left.variant.normalizedAttribute()
        val rightVariant = right.variant.normalizedAttribute()
        val leftBrand = left.brand.normalizedAttribute()
        val rightBrand = right.brand.normalizedAttribute()
        val leftName = normalizeProductName(left)
        val rightName = normalizeProductName(right)

        if (leftBarcode != null && rightBarcode != null && leftBarcode != rightBarcode) {
            return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The barcodes identify different items.")
        }
        if (leftVariant != null && rightVariant != null && leftVariant != rightVariant) {
            return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The product variants differ.")
        }
        if (unitsConflict(left, right)) {
            return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The measurement units are incompatible.")
        }

        val sameBrand = leftBrand != null && leftBrand == rightBrand
        val sameName = leftName == rightName
        val similarName = tokenSimilarity(leftName, rightName) >= 0.6
        val sameVariant = leftVariant != null && rightVariant != null && leftVariant == rightVariant
        val packComparison = comparePack(left, right)

        if (leftBarcode != null && leftBarcode == rightBarcode) {
            if (leftBrand != null && rightBrand != null && leftBrand != rightBrand) {
                return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The barcode and product brand conflict.")
            }
            if (packComparison == false) {
                return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The same barcode has conflicting pack-size metadata.")
            }
            return result(ProductMatchCategory.EXACT_MATCH, 1.0, "Barcodes match.")
        }

        if (sameName && sameBrand && (leftVariant == rightVariant || leftVariant == null || rightVariant == null)) {
            if (packComparison == false) {
                return result(ProductMatchCategory.DIFFERENT_PACK_SIZE, 0.96, "Brand and product name match, but pack sizes differ.")
            }
            if (leftVariant == rightVariant && packComparison == true) {
                return result(ProductMatchCategory.EXACT_MATCH, 0.98, "Brand, product name, variant, and pack size match.")
            }
        }

        if ((sameName || similarName) && leftBrand != null && rightBrand != null && leftBrand != rightBrand) {
            return result(ProductMatchCategory.SIMILAR_PRODUCT, 0.55, "Names are similar, but the brands differ.")
        }

        if ((sameName || similarName) && (leftBrand == null || rightBrand == null || leftVariant == null || rightVariant == null)) {
            return result(ProductMatchCategory.SIMILAR_PRODUCT, 0.45, "Some identity details are missing, so equivalence cannot be confirmed.")
        }

        if (sameBrand && sameVariant && similarName && packComparison == false) {
            return result(ProductMatchCategory.DIFFERENT_PACK_SIZE, 0.78, "The same brand and variant appear in a different pack size.")
        }

        if (similarName) {
            return result(ProductMatchCategory.SIMILAR_PRODUCT, 0.4, "The names are similar, but available identity details do not establish equivalence.")
        }
        return ProductMatchResult(ProductMatchCategory.INCOMPATIBLE, 0.0,
            "The product descriptions do not identify the same item.", inconclusiveTitle = true)
    }

    private fun comparePack(a: ProductIdentity, b: ProductIdentity): Boolean? {
        val aSize = a.packSize.normalized()
        val bSize = b.packSize.normalized()
        if (aSize != null && bSize != null) {
            if (aSize == bSize) return compareStructuredQuantity(a, b) != false
            if (hasMultiplePackCount(aSize) || hasMultiplePackCount(bSize)) return false
            val parsedA = parseSinglePackMeasurement(aSize)
            val parsedB = parseSinglePackMeasurement(bSize)
            if (parsedA != null && parsedB != null) {
                val descriptionsMatch = parsedA.first == parsedB.first &&
                    kotlin.math.abs(parsedA.second - parsedB.second) < 1e-6
                return descriptionsMatch && compareStructuredQuantity(a, b) != false
            }
            return compareStructuredQuantity(a, b) ?: false
        }
        return compareStructuredQuantity(a, b)
    }

    private fun compareStructuredQuantity(a: ProductIdentity, b: ProductIdentity): Boolean? {
        val aq = a.quantity ?: return null
        val bq = b.quantity ?: return null
        val au = a.unit.canonicalUnit()
        val bu = b.unit.canonicalUnit()
        if (au != null && bu != null) {
            if (au.first != bu.first) return false
            return kotlin.math.abs(aq * au.second - bq * bu.second) < 1e-6
        }
        if (au == null && bu == null &&
            a.unit.normalized() != null && a.unit.normalized() == b.unit.normalized()
        ) return kotlin.math.abs(aq - bq) < 1e-6
        return false
    }

    private fun hasMultiplePackCount(value: String): Boolean =
        MULTI_PACK_PATTERN.containsMatchIn(value)

    private fun parseSinglePackMeasurement(value: String): Pair<String, Double>? {
        if (hasMultiplePackCount(value)) return null
        val matches = Regex("""(\d+(?:\.\d+)?)\s*(mg|kg|g|ml|l|milliliters?|millilitres?|liters?|litres?|grams?|kilograms?)\b""", RegexOption.IGNORE_CASE)
            .findAll(value)
            .toList()
        if (matches.size != 1) return null
        val amount = matches.single().groupValues[1].toDoubleOrNull() ?: return null
        val unit = matches.single().groupValues[2].lowercase()
        val canonical = when (unit) {
            "mg" -> "mass" to amount * 0.001
            "g", "gram", "grams" -> "mass" to amount
            "kg", "kilogram", "kilograms" -> "mass" to amount * 1000.0
            "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> "volume" to amount
            "l", "liter", "liters", "litre", "litres" -> "volume" to amount * 1000.0
            else -> return null
        }
        return canonical
    }

    private fun unitsConflict(a: ProductIdentity, b: ProductIdentity): Boolean {
        val au = a.unit.canonicalUnit()
        val bu = b.unit.canonicalUnit()
        val rawA = a.unit.normalized()
        val rawB = b.unit.normalized()
        if (rawA == null || rawB == null) return false
        if (au == null && bu == null) return rawA != rawB
        if (au == null || bu == null) return true
        return au.first != bu.first
    }

    private fun String?.canonicalUnit(): Pair<String, Double>? = when (this.normalized()) {
        "mg", "milligram", "milligrams" -> "mass" to 0.001
        "g", "gram", "grams" -> "mass" to 1.0
        "kg", "kilogram", "kilograms" -> "mass" to 1000.0
        "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> "volume" to 1.0
        "l", "liter", "liters", "litre", "litres" -> "volume" to 1000.0
        "pcs", "pc", "piece", "pieces", "count", "unit", "units" -> "count" to 1.0
        else -> null
    }

    private fun String?.normalized(): String? =
        this?.trim()?.lowercase()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotBlank() }

    private fun String?.normalizedAttribute(): String? =
        this?.let(::normalize)?.takeIf(String::isNotBlank)

    private fun normalizeProductName(identity: ProductIdentity): String {
        var normalizedName = normalize(identity.name)
        val normalizedBrand = normalize(identity.brand.orEmpty())
        if (normalizedBrand.isNotBlank()) {
            while (normalizedName == normalizedBrand || normalizedName.startsWith("$normalizedBrand ")) {
                normalizedName = normalizedName.removePrefix(normalizedBrand).trim()
            }
        }
        val knownPackMeasurement = identity.packSize?.let(::parseSinglePackMeasurement)
            ?: identity.quantity?.let { quantity ->
                identity.unit.canonicalUnit()?.let { (dimension, multiplier) ->
                    dimension to quantity * multiplier
                }
            }
        if (knownPackMeasurement != null) {
            normalizedName = MEASUREMENT_PATTERN.replace(normalizedName) { match ->
                if (parseSinglePackMeasurement(match.value) == knownPackMeasurement) " " else match.value
            }
        }
        return normalizedName
            .replace(PACKAGING_DESCRIPTOR_PATTERN, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")

    private fun tokenSimilarity(a: String, b: String): Double {
        val left = normalize(a).split(" ").filter(String::isNotBlank).toSet()
        val right = normalize(b).split(" ").filter(String::isNotBlank).toSet()
        if (left.isEmpty() || right.isEmpty()) return 0.0
        return left.intersect(right).size.toDouble() / left.union(right).size
    }

    private fun result(category: ProductMatchCategory, confidence: Double, explanation: String) =
        ProductMatchResult(category, confidence.coerceIn(0.0, 1.0), explanation)

    private val PACKAGING_DESCRIPTOR_PATTERN =
        Regex("""\b(?:tetra\s+pack|carton|pouch)\b""", RegexOption.IGNORE_CASE)

    private val MEASUREMENT_PATTERN =
        Regex("""\b\d+(?:\.\d+)?\s*(?:mg|kg|g|ml|l|milliliters?|millilitres?|liters?|litres?|grams?|kilograms?)\b""", RegexOption.IGNORE_CASE)

    private val MULTI_PACK_PATTERN =
        Regex("""\b(?:[2-9]\d*|1\d+)\s*(?:x|pack|pcs|pieces)\b|\b(?:x|×)\s*(?:[2-9]\d*|1\d+)\b""", RegexOption.IGNORE_CASE)
}