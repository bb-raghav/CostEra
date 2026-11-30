package com.costera.app

import com.costera.app.model.RetailerOffer
import com.costera.app.model.RetailerOfferIdentity
import com.costera.app.domain.RetailerOfferGrouping
import org.junit.Assert.assertEquals
import org.junit.Test

class RetailerOfferGroupingTest {
    @Test
    fun onlyExactProductIdentityIsGroupedAcrossRetailers() {
        val group = RetailerOfferGrouping.groupExact(
            listOf(offer("Zepto"), offer("Blinkit"))
        )
        assertEquals(1, group.size)
        assertEquals(2, group.single().size)
    }

    @Test
    fun differentBrandVariantPackOrKnownCategoryRemainSeparate() {
        val offers = listOf(
            offer("Zepto"),
            offer("Other brand", brand = "Different"),
            offer("Other flavour", variant = "Chocolate"),
            offer("Other pack", quantity = 2.0),
            offer("Other category", category = "beauty")
        )

        assertEquals(5, RetailerOfferGrouping.groupExact(offers).size)
    }

    @Test
    fun matchingImageUrlCannotOverrideConflictingBrandIdentity() {
        val sharedImage = "https://images.example/product.jpg"
        val groups = RetailerOfferGrouping.groupExact(
            listOf(
                offer("Zepto", brand = "Amul", imageUrl = sharedImage),
                offer("Blinkit", brand = "Mother Dairy", imageUrl = sharedImage)
            )
        )

        assertEquals(2, groups.size)
    }

    @Test
    fun missingBrandIsNotEnoughEvidenceToMergeSimilarNames() {
        assertEquals(
            2,
            RetailerOfferGrouping.groupExact(
                listOf(offer("Zepto", brand = null), offer("Blinkit", brand = null))
            ).size
        )
    }

    private fun offer(
        retailer: String,
        brand: String? = "Amul",
        variant: String? = "Gold",
        quantity: Double? = 1.0,
        category: String? = "food",
        imageUrl: String? = null
    ) = RetailerOffer(
        retailerName = retailer,
        sourceName = "provider",
        identity = RetailerOfferIdentity(
            sourceProductId = retailer,
            name = "Milk",
            brand = brand,
            variant = variant,
            category = category,
            quantity = quantity,
            unit = "L"
        ),
        sellingPrice = 50.0,
        imageUrl = imageUrl
    )
}
