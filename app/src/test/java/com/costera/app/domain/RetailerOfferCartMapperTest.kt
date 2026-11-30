package com.costera.app.domain

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetailerOfferCartMapperTest {
    private fun group(
        identity: RetailerOfferIdentity,
        offers: List<RetailerOffer>
    ) = GroupedRetailerProduct(
        identity = identity,
        retailerOffers = offers.map { GroupedRetailerListing(it, null, null) },
        cheapestListedOffer = offers.minByOrNull { it.sellingPrice ?: Double.MAX_VALUE }
    )

    private fun offer(
        retailer: String,
        price: Double? = 35.0,
        pack: String? = "500 ml",
        available: Boolean? = true,
        identity: RetailerOfferIdentity = RetailerOfferIdentity(
            sourceProductId = null, name = "Milk", brand = "Amul",
            packSizeDescription = pack
        )
    ) = RetailerOffer(
        retailerName = retailer, sourceName = "Fixture",
        identity = identity, sellingPrice = price, isAvailable = available
    )

    @Test fun mapsPricedAvailableRetailerOffersToOneBasketProductAcrossPlatforms() {
        val identity = RetailerOfferIdentity(
            null, "Toned Milk", brand = "Amul", packSizeDescription = "500 ml", barcode = "8901"
        )
        val products = RetailerOfferCartMapper.toProducts(
            group(identity, listOf(offer("Blinkit", identity = identity), offer("Zepto", 37.0, identity = identity)))
        )
        assertEquals(2, products.size)
        assertEquals(1, products.map { it.id }.distinct().size)
        assertEquals(setOf("Blinkit", "Zepto"), products.map { it.platform }.toSet())
        assertTrue(products.all { it.quantity == 500.0 && it.unit == "ml" })
    }

    @Test fun rejectsUnavailableUnpricedAndUnidentifiableListings() {
        val id = RetailerOfferIdentity(null, "Product", brand = "Brand", packSizeDescription = "500 ml")
        val products = RetailerOfferCartMapper.toProducts(
            group(id, listOf(
                offer("Out", available = false, identity = id),
                offer("Stock unknown", available = null, identity = id),
                offer("No price", price = null, identity = id),
                offer("No pack", pack = null, identity = id.copy(packSizeDescription = null))
            ))
        )
        assertTrue(products.isEmpty())
    }

    @Test fun differentPacksBrandsAndVariantsHaveDifferentBasketIdentities() {
        val base = RetailerOfferIdentity(null, "Milk", brand = "Amul", variant = "Toned", packSizeDescription = "500 ml")
        assertNotEquals(
            RetailerOfferCartMapper.cartProductId(base),
            RetailerOfferCartMapper.cartProductId(base.copy(packSizeDescription = "1 L"))
        )
        assertNotEquals(
            RetailerOfferCartMapper.cartProductId(base),
            RetailerOfferCartMapper.cartProductId(base.copy(brand = "Nandini"))
        )
        assertNotEquals(
            RetailerOfferCartMapper.cartProductId(base),
            RetailerOfferCartMapper.cartProductId(base.copy(variant = "Full Cream"))
        )
    }

    @Test fun mappedProductsUseExistingBasketEngineForACompleteRetailerComparison() {
        val identity = RetailerOfferIdentity(
            null, "Toned Milk", brand = "Amul", packSizeDescription = "500 ml"
        )
        val mapped = RetailerOfferCartMapper.toProducts(
            group(identity, listOf(
                offer("Blinkit", price = 36.0, identity = identity),
                offer("Zepto", price = 34.0, identity = identity)
            ))
        )
        val results = CartComparisonEngine.compareCarts(
            cart = listOf(CartItem(RetailerOfferCartMapper.cartProductId(identity), 2)),
            offers = mapped,
            platformCharges = emptyMap()
        )
        assertEquals("Zepto", CartComparisonEngine.findCheapestCompleteCart(results)?.platform)
        assertEquals(68.0, results.first { it.platform == "Zepto" }.subtotal, 0.0)
        assertTrue(results.all { it.isComplete })
    }

    @Test fun parsesPackSizeButDoesNotGuessMultipackQuantity() {
        val single = RetailerOfferIdentity(null, "Milk", packSizeDescription = "1 pack (500 ml)")
        val singleProduct = RetailerOfferCartMapper.toProducts(group(single, listOf(offer("Store", pack = single.packSizeDescription, identity = single))))
        assertEquals(500.0, singleProduct.single().quantity, 0.0)

        val multipack = single.copy(packSizeDescription = "2 x 250 ml")
        assertTrue(RetailerOfferCartMapper.toProducts(group(multipack, listOf(offer("Store", pack = multipack.packSizeDescription, identity = multipack)))).isEmpty())
    }
}
