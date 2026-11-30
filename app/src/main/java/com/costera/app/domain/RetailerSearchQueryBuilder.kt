package com.costera.app.domain

/**
 * Builds a retailer text query from trusted product identity fields.
 * Barcode remains in the identity model; QuickCommerce's groupsearch accepts text only.
 */
object RetailerSearchQueryBuilder {
    fun build(name: String, brand: String?, variant: String?, packSize: String?): String {
        val cleanName = name.trim()
        val cleanBrand = brand?.trim().orEmpty()
        val nameAlreadyStartsWithBrand = cleanBrand.isNotBlank() &&
            cleanName.startsWith(cleanBrand, ignoreCase = true) &&
            (cleanName.length == cleanBrand.length || cleanName[cleanBrand.length].isWhitespace())

        val base = buildString {
            if (cleanBrand.isNotBlank() && !nameAlreadyStartsWithBrand) append("$cleanBrand ")
            append(cleanName)
        }.trim()

        return listOf(variant, packSize)
            .filterNotNull()
            .map(String::trim)
            .filter(String::isNotBlank)
            .filterNot { base.containsPhrase(it) }
            .fold(base) { query, value ->
                if (query.containsPhrase(value)) query else "$query $value"
            }
            .replace(Regex("\\s+"), " ")
            .replace(Regex("""(?<=\d)\.0(?=\s|$)"""), "")
            .trim()
    }

    private fun String.containsPhrase(value: String): Boolean {
        val source = lowercase().replace(Regex("[^a-z0-9.]+"), " ").trim().replace(Regex("\\s+"), " ")
        val phrase = value.lowercase().replace(Regex("[^a-z0-9.]+"), " ").trim().replace(Regex("\\s+"), " ")
        return phrase.isNotBlank() && " $source ".contains(" $phrase ")
    }
}
