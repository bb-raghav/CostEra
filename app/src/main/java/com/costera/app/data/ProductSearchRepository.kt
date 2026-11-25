
package com.costera.app.data

class ProductSearchRepository(
    private val repository: ProductRepository = ProductRepository()
) {

    fun searchProducts(
        query: String,
        onSuccess: (List<FirestoreProduct>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val searchQuery = query.trim().lowercase()

        if (searchQuery.isBlank()) {
            onSuccess(emptyList())
            return
        }

        repository.getProducts(
            onSuccess = { products ->
                val results = products.filter { product ->
                    product.name.contains(
                        searchQuery,
                        ignoreCase = true
                    ) ||
                            product.brand.contains(
                                searchQuery,
                                ignoreCase = true
                            ) ||
                            product.category.contains(
                                searchQuery,
                                ignoreCase = true
                            ) ||
                            product.searchName.contains(
                                searchQuery,
                                ignoreCase = true
                            )
                }.sortedBy { it.name }

                onSuccess(results)
            },
            onError = onError
        )
    }
}

