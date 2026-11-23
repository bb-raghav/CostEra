
package com.costera.app.data

import com.costera.app.model.Product
import com.google.firebase.firestore.FirebaseFirestore

class ProductRepository {

    private val db = FirebaseFirestore.getInstance()

    fun getProducts(
        onSuccess: (List<FirestoreProduct>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("products")
            .get()
            .addOnSuccessListener { snapshot ->

                val products = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name")
                    val quantity = doc.getDouble("quantity")
                    val unit = doc.getString("unit")

                    if (name.isNullOrBlank() ||
                        quantity == null ||
                        unit.isNullOrBlank()
                    ) {
                        null
                    } else {
                        FirestoreProduct(
                            id = doc.id,
                            name = name,
                            brand = doc.getString("brand") ?: "",
                            category = doc.getString("category") ?: "",
                            quantity = quantity,
                            unit = unit,
                            searchName = doc.getString("searchName") ?: "",
                            isSampleData =
                                doc.getBoolean("isSampleData") ?: false
                        )
                    }
                }

                onSuccess(products)
            }
            .addOnFailureListener { error ->
                onError(error)
            }
    }

    fun getOffersForProduct(
        productId: String,
        onSuccess: (List<Product>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("products")
            .document(productId)
            .get()
            .addOnSuccessListener { productDoc ->

                if (!productDoc.exists()) {
                    onSuccess(emptyList())
                    return@addOnSuccessListener
                }

                val name = productDoc.getString("name")
                val brand = productDoc.getString("brand")
                val quantity = productDoc.getDouble("quantity")
                val unit = productDoc.getString("unit")

                if (name.isNullOrBlank() ||
                    brand.isNullOrBlank() ||
                    quantity == null ||
                    !quantity.isFinite() ||
                    quantity <= 0.0 ||
                    unit.isNullOrBlank()
                ) {
                    onSuccess(emptyList())
                    return@addOnSuccessListener
                }

                db.collection("offers")
                    .whereEqualTo("productId", productId)
                    .get()
                    .addOnSuccessListener { snapshot ->

                        val offers = snapshot.documents.mapNotNull { doc ->
                            val price = doc.getDouble("price")
                            val platform = doc.getString("platform")
                            val available =
                                doc.getBoolean("available") ?: false

                            if (!available ||
                                price == null ||
                                !price.isFinite() ||
                                price < 0.0 ||
                                platform.isNullOrBlank()
                            ) {
                                null
                            } else {
                                Product(
                                    id = productId,
                                    name = name,
                                    brand = brand,
                                    quantity = quantity,
                                    unit = unit,
                                    price = price,
                                    platform = platform
                                )
                            }
                        }

                        onSuccess(offers)
                    }
                    .addOnFailureListener { error ->
                        onError(error)
                    }
            }
            .addOnFailureListener { error ->
                onError(error)
            }
    }
}
