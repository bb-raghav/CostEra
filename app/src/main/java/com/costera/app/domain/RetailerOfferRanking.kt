package com.costera.app.domain

import com.costera.app.model.RetailerOffer

/**
 * Exact product groups are ordered by listed price. Payable totals remain a
 * separate calculation and are only valid when all fee fields are known.
 */
object RetailerOfferRanking {
    fun rankOffers(offers: List<RetailerOffer>): List<RetailerOffer> =
        offers.withIndex()
            .sortedWith(
                compareBy<IndexedValue<RetailerOffer>>(
                    { it.value.sellingPrice ?: Double.POSITIVE_INFINITY },
                    { it.index }
                )
            )
            .map { it.value }

    fun rankExactGroups(offers: List<RetailerOffer>): List<List<RetailerOffer>> =
        RetailerOfferGrouping.groupExact(offers)
            .withIndex()
            .sortedWith(
                compareBy<IndexedValue<List<RetailerOffer>>>(
                    { group -> group.value.mapNotNull { it.sellingPrice }.minOrNull() ?: Double.POSITIVE_INFINITY },
                    { it.index }
                )
            )
            .map { it.value }
}
