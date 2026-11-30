package com.costera.app.domain

data class ParsedPackSize(val quantity: Double, val unit: String)

/** Parses only an unambiguous single-pack measurement; multipacks remain text-only. */
object ProductPackSizeParser {
    fun parse(quantity: Double?, unit: String?, description: String?): ParsedPackSize? {
        val canonical = unit?.let(::canonicalUnit)
        if (quantity != null && quantity.isFinite() && quantity > 0.0 && canonical != null) {
            return ParsedPackSize(quantity, canonical)
        }
        val text = description.orEmpty()
        if (MULTIPACK.containsMatchIn(text)) return null
        val matches = MEASUREMENT.findAll(text).toList()
        if (matches.size != 1) return null
        val match = matches.single()
        val amount = match.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        return ParsedPackSize(amount, canonicalUnit(match.groupValues[2]) ?: return null)
    }

    private fun canonicalUnit(value: String): String? = when (value.trim().lowercase()) {
        "mg", "milligram", "milligrams" -> "mg"
        "g", "gram", "grams" -> "g"
        "kg", "kilogram", "kilograms" -> "kg"
        "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> "ml"
        "l", "liter", "liters", "litre", "litres" -> "l"
        "pc", "pcs", "piece", "pieces", "unit", "units" -> "piece"
        else -> null
    }

    private val MEASUREMENT = Regex(
        """(\d+(?:\.\d+)?)\s*(mg|kg|g|ml|l|milliliters?|millilitres?|liters?|litres?|grams?|kilograms?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val MULTIPACK = Regex(
        """(?:\b(?:[2-9]\d*|1\d+)\s*[x×]\s*\d)|(?:\b(?:[2-9]\d*|1\d+)\s*(?:pack|pcs|pieces)\b)""",
        RegexOption.IGNORE_CASE
    )
}
