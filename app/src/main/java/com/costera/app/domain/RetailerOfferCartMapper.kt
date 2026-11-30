package com.costera.app.domain

import com.costera.app.model.Product
import com.costera.app.model.RetailerOfferIdentity

/**
 * Adapts only priced, available, pack-identifiable retailer offers to the
 * legacy basket engine. It carries no checkout-fee assumptions.
 */
object RetailerOfferCartMapper {
    fun cartProductId(identity: RetailerOfferIdentity): String {
        val parts = listOf(
            identity.barcode.orEmpty(),
            identity.name.trim().lowercase(),
            identity.brand.orEmpty().trim().lowercase(),
            identity.variant.orEmpty().trim().lowercase(),
            identity.category.orEmpty().trim().lowercase(),
            identity.packSizeDescription.orEmpty().trim().lowercase(),
            identity.quantity?.toString().orEmpty(),
            identity.unit.orEmpty().trim().lowercase()
        )
        return "retailer:" + parts.joinToString("") { "${it.length}:$it" }
    }

    fun toProducts(group: GroupedRetailerProduct): List<Product> {
        val id = cartProductId(group.identity)
        return group.retailerOffers.mapNotNull { listing ->
            val offer = listing.offer
            val price = offer.sellingPrice?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
            if (offer.isAvailable != true) return@mapNotNull null
            val pack = ProductPackSizeParser.parse(
                offer.identity.quantity, offer.identity.unit, offer.identity.packSizeDescription
            ) ?: return@mapNotNull null
            Product(
                id = id,
                name = offer.identity.name,
                brand = offer.identity.brand.orEmpty(),
                quantity = pack.quantity,
                unit = pack.unit,
                price = price,
                platform = offer.retailerName
            )
        }.groupBy(Product::platform).values.mapNotNull { platformOffers ->
            platformOffers.minByOrNull(Product::price)
        }
    }
}
