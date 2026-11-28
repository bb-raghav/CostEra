package com.costera.app.data

data class FirestoreProduct(
    val id: String,
    val name: String,
    val brand: String,
    val category: String,
    val quantity: Double,
    val unit: String,
    val searchName: String,
    val isSampleData: Boolean = false
)
