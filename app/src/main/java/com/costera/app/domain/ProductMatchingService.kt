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
        val leftVariant = left.variant.normalized()
        val rightVariant = right.variant.normalized()
        val leftBrand = left.brand.normalized()
        val rightBrand = right.brand.normalized()

        if (leftBarcode != null && rightBarcode != null && leftBarcode != rightBarcode) {
            return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The barcodes identify different items.")
        }
        if (leftVariant != null && rightVariant != null && leftVariant != rightVariant) {
            return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The product variants differ.")
        }
        if (unitsConflict(left, right)) {
            return result(ProductMatchCategory.INCOMPATIBLE, 0.0, "The measurement units are incompatible.")
        }

        val sameBrand = leftBrand != null && rightBrand != null && leftBrand == rightBrand
        val sameName = normalize(left.name) == normalize(right.name)
        val similarName = tokenSimilarity(left.name, right.name) >= 0.6
        val sameVariant = leftVariant != null && rightVariant != null && leftVariant == rightVariant
        val packComparison = comparePack(left, right)

        if (leftBarcode != null && leftBarcode == rightBarcode) {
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
        if (aSize != null && bSize != null) return aSize == bSize

        val aq = a.quantity
        val bq = b.quantity
        val au = a.unit.canonicalUnit()
        val bu = b.unit.canonicalUnit()
        if (aq != null && bq != null && au != null && bu != null) {
            if (au.first != bu.first) return false
            return kotlin.math.abs(aq * au.second - bq * bu.second) < 1e-6
        }
        if (aq != null && bq != null && au == null && bu == null &&
            a.unit.normalized() != null && a.unit.normalized() == b.unit.normalized()
        ) return kotlin.math.abs(aq - bq) < 1e-6
        return null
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
}