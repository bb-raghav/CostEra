package com.costera.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.costera.app.data.FirebaseAuthHelper
import com.costera.app.data.ProductRepository
import com.costera.app.domain.ComparisonEngine
import com.costera.app.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class FirebaseConnectionTest {

    @Test
    fun firebaseReturnsMilkOffersAndBestDeal() {

        // Step 1: Sign in anonymously
        val authLatch = CountDownLatch(1)
        val authError = AtomicReference<Exception?>()

        FirebaseAuthHelper.signInAnonymously(
            onSuccess = {
                authLatch.countDown()
            },
            onError = { error ->
                authError.set(error)
                authLatch.countDown()
            }
        )

        assertTrue(
            "Firebase sign-in timed out",
            authLatch.await(30, TimeUnit.SECONDS)
        )

        authError.get()?.let { throw it }

        // Step 2: Retrieve products
        val repository = ProductRepository()

        val productsLatch = CountDownLatch(1)
        val productsError = AtomicReference<Exception?>()
        val productIds =
            AtomicReference<List<String>>(emptyList())

        repository.getProducts(
            onSuccess = { products ->
                productIds.set(products.map { it.id })
                productsLatch.countDown()
            },
            onError = { error ->
                productsError.set(error)
                productsLatch.countDown()
            }
        )

        assertTrue(
            "Product retrieval timed out",
            productsLatch.await(30, TimeUnit.SECONDS)
        )

        productsError.get()?.let { throw it }

        assertTrue(
            "Amul Milk was not found",
            productIds.get().contains("amul_taaza_1l")
        )

        // Step 3: Retrieve milk offers
        val offersLatch = CountDownLatch(1)
        val offersError = AtomicReference<Exception?>()
        val milkOffers =
            AtomicReference<List<Product>>(emptyList())

        repository.getOffersForProduct(
            productId = "amul_taaza_1l",
            onSuccess = { offers ->
                milkOffers.set(offers)
                offersLatch.countDown()
            },
            onError = { error ->
                offersError.set(error)
                offersLatch.countDown()
            }
        )

        assertTrue(
            "Offer retrieval timed out",
            offersLatch.await(30, TimeUnit.SECONDS)
        )

        offersError.get()?.let { throw it }

        // Step 4: Compare prices
        assertEquals(3, milkOffers.get().size)

        val result = ComparisonEngine.compareProducts(
            milkOffers.get()
        )

        assertNotNull(result)

        assertEquals(
            "Zepto",
            result!!.cheapestProduct.platform
        )

        assertEquals(
            67.0,
            result.cheapestProduct.price,
            0.001
        )
    }
}
