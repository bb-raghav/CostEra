package com.costera.app.ai

import com.costera.app.domain.*
import com.costera.app.model.Product
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PurchaseAdvisorTest {
    private val fake = FakeInference()
    private val advisor = PurchaseAdvisor(fake)
    private val online = Product("milk", "Milk", "Brand", 500.0, "ml", 40.0, "Online")
    private val offline = online.copy(price = 44.0, platform = "Local")

    private fun compare(quantity: Int = 1) = CartComparisonEngine.compareCarts(
        listOf(CartItem("milk", quantity)), listOf(online, offline),
        mapOf("Online" to PlatformCharges(deliveryFee = 12.0, handlingFee = 2.0, platformFee = 4.0),
            "Local" to PlatformCharges())
    )

    @Test fun listedComparisonHasUnitValueAndDisclosesMissingCheckout() = runBlocking {
        val result = ComparisonEngine.compareProducts(listOf(online, offline))!!
        val evidence = AdvisorEvidence.listed(result)
        fake.selection = AdvisorSelection("none", "listed", listOf("unit", "spread"), emptyList())
        val answer = advisor.explain(evidence).value
        assertNull(answer.recommendedOptionId)
        assertTrue(answer.reasoning.contains("₹40.00"))
        assertTrue(answer.advantages.any { "₹80.00 per L" in it })
        assertTrue(answer.advantages.any { "₹4.00" in it })
        assertTrue(answer.missingInformation.isNotEmpty())
    }

    @Test fun verifiedOfflineCheckoutCanBeatCheapestListedOffer() = runBlocking {
        val evidence = AdvisorEvidence.basket(compare(), setOf("Online","Local"), offlinePlatforms = setOf("Local"))
        fake.selection = AdvisorSelection("winner","total",listOf("offline"),listOf("fees"))
        val answer = advisor.explain(evidence).value
        assertEquals("Local", answer.recommendedOptionId)
        assertTrue(answer.reasoning.contains("₹44.00"))
        assertTrue(answer.advantages.single().contains("₹14.00"))
        assertTrue(answer.missingInformation.isEmpty())
    }

    @Test fun absentAndPartlyKnownFeesDoNotProduceWinner() = runBlocking {
        for (verified in listOf(emptySet(), setOf("Local"))) {
            val evidence = AdvisorEvidence.basket(compare(), verified)
            fake.selection = AdvisorSelection("none","subtotal", emptyList(), emptyList())
            val answer = advisor.explain(evidence).value
            assertNull(answer.recommendedOptionId)
            assertTrue(answer.caveats.isNotEmpty())
            assertTrue(answer.missingInformation.any { "charges" in it })
        }
    }

    @Test fun incrementalDeliveryRequiresAnEarlierBasket() {
        val results = compare().filter { it.platform == "Online" }
        val base = AdvisorEvidence.basket(results, setOf("Online"))
        assertFalse("basket" in base.advantages)
        val evidence = AdvisorEvidence.basket(results, setOf("Online"), beforeAdding = compare(2))
        assertTrue(evidence.advantages.getValue("basket").contains("unchanged"))
        assertTrue(evidence.disadvantages.containsKey("delivery"))
    }

    @Test fun rejectedModelCannotInventAmountsOrChangeWinner() {
        val evidence = AdvisorEvidence.basket(compare(), setOf("Online","Local"))
        for (invalid in listOf(AdvisorSelection("Online","total",emptyList(),emptyList()),
            AdvisorSelection("winner","Save ₹999",emptyList(),emptyList()),
            AdvisorSelection("winner","total",listOf("fabricated"),emptyList()))) {
            fake.selection = invalid
            expectError(AIError.INVALID) { advisor.explain(evidence) }
        }
    }

    @Test fun purchaseAndBulkUseCalculatorVerdicts() {
        val worthiness = PurchaseWorthinessCalculator.evaluate(40.0, null, null)
        val purchase = AdvisorEvidence.purchase(worthiness)
        assertEquals(worthiness.reason, purchase.advantages["verdict"])
        assertTrue(purchase.missing.isNotEmpty())
        val larger = online.copy(quantity = 1000.0, price = 72.0)
        val packs = BulkPurchaseCalculator.compare(online, larger, 1.0)
        val bulk = AdvisorEvidence.bulk(packs).advantages.getValue("bulk")
        assertTrue(bulk.contains("₹80.00") && bulk.contains("₹72.00"))
    }
}
