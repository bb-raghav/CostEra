package com.costera.app.domain

import com.costera.app.model.RetailerOffer

/**
 * Only verified final payable amounts are price-ranked. Offers with unknown
 * fees remain visible after verified totals, preserving their source order.
 */
object RetailerOfferRanking {
    fun rankOffers(offers: List<RetailerOffer>): List<RetailerOffer> =
        offers.withIndex()
            .sortedWith(
                compareBy<IndexedValue<RetailerOffer>>(
                    { RetailerOfferCostCalculator.verifiedFinalPayable(it.value) ?: Double.POSITIVE_INFINITY },
                    { it.index }
                )
            )
            .map { it.value }

    fun rankExactGroups(offers: List<RetailerOffer>): List<List<RetailerOffer>> =
        RetailerOfferGrouping.groupExact(offers)
            .withIndex()
            .sortedWith(
                compareBy<IndexedValue<List<RetailerOffer>>>(
                    { group -> group.value.mapNotNull(RetailerOfferCostCalculator::verifiedFinalPayable).minOrNull() ?: Double.POSITIVE_INFINITY },
                    { it.index }
                )
            )
            .map { it.value }
}
