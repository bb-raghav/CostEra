package com.costera.app.domain

import com.costera.app.data.RetailerSearchBatch
import com.costera.app.model.Product
import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity

data class GroupedRetailerListing(
    val offer: RetailerOffer,
    /** Standard unit price: per kg, litre, or piece, using PriceCalculator. */
    val unitPrice: Double?,
    val unitPriceUnit: String?
)

data class GroupedRetailerProduct(
    val identity: RetailerOfferIdentity,
    /** Exact-identity retailer offers, ordered by listed price. */
    val retailerOffers: List<GroupedRetailerListing>,
    /** Cheapest priced offer that is not explicitly unavailable. */
    val cheapestListedOffer: RetailerOffer?
)

data class RetailerProductComparisonFeed(
    val products: List<GroupedRetailerProduct>,
    /** Kept separate so uncertain matches are never presented as confirmed offers. */
    val unconfirmedListings: List<RetailerOffer>,
    val warnings: List<String>
)

/**
 * Converts a completed coordinator batch into a UI-neutral product-first feed.
 * Existing exact matching and price ranking remain the source of truth.
 */
object GroupedRetailerComparisonFeedBuilder {
    fun build(batch: RetailerSearchBatch): RetailerProductComparisonFeed =
        build(batch.offers, batch.unverifiedOffers, batch.warnings)

    /**
     * UI integration entry point for coordinator streams that have accumulated
     * offers from several provider progress updates.
     */
    fun build(
        confirmedOffers: List<RetailerOffer>,
        unconfirmedListings: List<RetailerOffer> = emptyList(),
        warnings: List<String> = emptyList()
    ): RetailerProductComparisonFeed {
        val products = RetailerOfferRanking.rankExactGroups(confirmedOffers).map { group ->
            val ordered = RetailerOfferRanking.rankOffers(group)
            GroupedRetailerProduct(
                identity = group.first().identity,
                retailerOffers = ordered.map(::toListing),
                cheapestListedOffer = ordered
                    .filter { it.isAvailable != false && it.sellingPrice != null }
                    .minByOrNull { it.sellingPrice!! }
            )
        }
        return RetailerProductComparisonFeed(
            products = products,
            unconfirmedListings = unconfirmedListings.distinctBy {
                listOf(it.retailerName, it.identity.sourceProductId, it.identity.name, it.identity.packSizeDescription, it.sellingPrice)
            },
            warnings = warnings
        )
    }

    private fun toListing(offer: RetailerOffer): GroupedRetailerListing {
        val quantity = offer.identity.quantity
        val unit = offer.identity.unit
        val price = offer.sellingPrice
        val normalizedUnit = unit?.lowercase()
        val unitLabel = when (normalizedUnit) {
            "g", "kg" -> "kg"
            "ml", "l" -> "L"
            "piece", "pieces", "pc", "pcs", "unit", "units" -> "piece"
            else -> null
        }
        val unitPrice = if (quantity != null && quantity > 0.0 && price != null &&
            price.isFinite() && price >= 0.0 && unitLabel != null
        ) {
            runCatching {
                PriceCalculator.calculateStandardUnitPrice(
                    Product(
                        id = offer.identity.sourceProductId.orEmpty(),
                        name = offer.identity.name,
                        brand = offer.identity.brand.orEmpty(),
                        quantity = quantity,
                        unit = unit.orEmpty(),
                        price = price,
                        platform = offer.retailerName
                    )
                )
            }.getOrNull()
        } else null
        return GroupedRetailerListing(offer, unitPrice, unitLabel.takeIf { unitPrice != null })
    }
}
