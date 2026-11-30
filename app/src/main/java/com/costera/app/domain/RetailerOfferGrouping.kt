package com.costera.app.domain

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity

/**
 * Groups listings only when the existing deterministic matcher confirms exact
 * identity. Similar names and different packs/variants remain separate.
 */
object RetailerOfferGrouping {
    fun groupExact(offers: List<RetailerOffer>): List<List<RetailerOffer>> {
        val groups = mutableListOf<MutableList<RetailerOffer>>()
        offers.forEach { offer ->
            val matchingGroup = groups.firstOrNull { group ->
                group.any { existing -> matchesExactly(existing.identity, offer.identity) }
            }
            if (matchingGroup == null) groups += mutableListOf(offer)
            else matchingGroup += offer
        }
        return groups.map { it.toList() }
    }

    fun matchesExactly(
        left: RetailerOfferIdentity,
        right: RetailerOfferIdentity
    ): Boolean {
        val categoryCompatible = left.category.isNullOrBlank() || right.category.isNullOrBlank() ||
            left.category.equals(right.category, ignoreCase = true)
        if (!categoryCompatible) return false
        return ProductMatchingService.match(left.toProductIdentity(), right.toProductIdentity())
            .category == ProductMatchCategory.EXACT_MATCH
    }

    private fun RetailerOfferIdentity.toProductIdentity() = ProductIdentity(
        name = name,
        brand = brand,
        variant = variant,
        packSize = packSizeDescription,
        quantity = quantity,
        unit = unit,
        barcode = barcode
    )
}
