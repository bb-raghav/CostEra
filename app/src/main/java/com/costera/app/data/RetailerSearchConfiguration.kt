package com.costera.app.data

object RetailerSearchConfiguration {
    fun createDefault(): RetailerSearchCoordinator = RetailerSearchCoordinator(
        adapters = listOf(QuickCommerceRetailerSearchAdapter())
    )
}
