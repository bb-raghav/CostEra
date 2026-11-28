
package com.costera.app.data

data class FirestoreProduct(
    val id: String = "",
    val name: String = "",
    val brand: String = "",
    val category: String = "",
    val quantity: Double = 0.0,
    val unit: String = "",
    val searchName: String = "",
    val isSampleData: Boolean = false
)

data class FirestoreOffer(
    val id: String = "",
    val productId: String = "",
    val platform: String = "",
    val price: Double = 0.0,
    val available: Boolean = false,
    val isSampleData: Boolean = false
)
