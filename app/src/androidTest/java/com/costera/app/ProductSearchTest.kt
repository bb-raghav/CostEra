
package com.costera.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.costera.app.data.FirebaseAuthHelper
import com.costera.app.data.FirestoreProduct
import com.costera.app.data.ProductSearchRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class ProductSearchTest {

    private val searchRepository = ProductSearchRepository()

    private fun signIn() {
        val latch = CountDownLatch(1)
        val error = AtomicReference<Exception?>()

        FirebaseAuthHelper.signInAnonymously(
            onSuccess = {
                latch.countDown()
            },
            onError = {
                error.set(it)
                latch.countDown()
            }
        )

        assertTrue(
            "Firebase sign-in timed out",
            latch.await(30, TimeUnit.SECONDS)
        )

        error.get()?.let { throw it }
    }

    private fun search(query: String): List<FirestoreProduct> {
        val latch = CountDownLatch(1)
        val result =
            AtomicReference<List<FirestoreProduct>>(emptyList())
        val error = AtomicReference<Exception?>()

        searchRepository.searchProducts(
            query = query,
            onSuccess = {
                result.set(it)
                latch.countDown()
            },
            onError = {
                error.set(it)
                latch.countDown()
            }
        )

        assertTrue(
            "Search timed out for: $query",
            latch.await(30, TimeUnit.SECONDS)
        )

        error.get()?.let { throw it }

        return result.get()
    }

    @Test
    fun searchFindsSampleProducts() {

        signIn()

        assertEquals(
            "amul_taaza_1l",
            search("milk").first().id
        )

        assertEquals(
            "tata_salt_1kg",
            search("salt").first().id
        )

        assertEquals(
            "aashirvaad_atta_5kg",
            search("atta").first().id
        )

        assertEquals(
            "demo_rice_5kg",
            search("rice").first().id
        )

        // Search should ignore capitalization and extra spaces
        assertEquals(
            "amul_taaza_1l",
            search("  MILK  ").first().id
        )

        // A blank search should return no products
        assertTrue(search("   ").isEmpty())
    }
}
