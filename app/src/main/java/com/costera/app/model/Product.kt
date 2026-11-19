package com.costera.app.model

data class Product(
    val id: String,
    val name: String,
    val brand: String,
    val quantity: Double,
    val unit: String,
    val price: Double,
    val platform: String
)