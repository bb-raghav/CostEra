package com.costera.app.model

/**
 * Product identity is carried independently of retailer pricing so listings can
 * be matched without treating a price as part of product identity.
 */
data class RetailerOfferIdentity(
    val sourceProductId: String?,
    val name: String,
    val brand: String? = null,
    val variant: String? = null,
    val category: String? = null,
    val packSizeDescription: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val barcode: String? = null
)

/**
 * A provider-sourced retailer listing. Null means the provider did not supply
 * that field; it never means a zero price or zero fee.
 */
data class RetailerOffer(
    val retailerName: String,
    val sourceName: String,
    val identity: RetailerOfferIdentity,
    val sellingPrice: Double?,
    val mrp: Double? = null,
    val discountAmount: Double? = null,
    val deliveryFee: Double? = null,
    val platformFee: Double? = null,
    val handlingFee: Double? = null,
    val isAvailable: Boolean? = null,
    val estimatedDeliveryMinutes: Int? = null,
    val productUrl: String? = null,
    val imageUrl: String? = null,
    val priceUpdatedAtEpochMillis: Long? = null,
    val currencyCode: String = "INR"
) {
    internal fun isWellFormed(): Boolean {
        val feesAndDiscounts = listOf(discountAmount, deliveryFee, platformFee, handlingFee)
        return retailerName.isNotBlank() &&
            sourceName.isNotBlank() &&
            identity.name.isNotBlank() &&
            (sellingPrice == null || (sellingPrice.isFinite() && sellingPrice > 0.0)) &&
            (mrp == null || (mrp.isFinite() && mrp > 0.0)) &&
            feesAndDiscounts.all { it == null || (it.isFinite() && it >= 0.0) } &&
            (identity.quantity == null || (identity.quantity.isFinite() && identity.quantity > 0.0)) &&
            (estimatedDeliveryMinutes == null || estimatedDeliveryMinutes >= 0) &&
            currencyCode.isNotBlank()
    }

    val hasCompleteFeeInformation: Boolean
        get() = deliveryFee != null && platformFee != null && handlingFee != null
}
