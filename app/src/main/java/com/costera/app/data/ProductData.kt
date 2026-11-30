
package com.costera.app.data

data class FirestoreProduct(
    val id: String = "",
    val name: String = "",
    val brand: String = "",
    val category: String = "",
    val quantity: Double = 0.0,
    val unit: String = "",
    val searchName: String = "",
    val isSampleData: Boolean = false,
    val imageUrl: String? = null,
    val barcode: String? = null,
    val variant: String? = null,
    val sourceDatabase: String? = null,
    val sourceProductId: String? = null,
    val sourceUrl: String? = null,
    val imageAttribution: String? = null,
    val catalogueType: String? = null,
    val packSizeDescription: String? = null
)

data class FirestoreOffer(
    val id: String = "",
    val productId: String = "",
    val platform: String = "",
    val price: Double = 0.0,
    val available: Boolean = false,
    val isSampleData: Boolean = false
)
