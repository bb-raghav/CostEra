
package com.costera.app

import com.costera.app.domain.PurchaseVerdict
import com.costera.app.domain.PurchaseWorthinessCalculator
import org.junit.Assert.*
import org.junit.Test

class PurchaseWorthinessCalculatorTest {

    private val delta = 0.001

    @Test
    fun goodDealIsDetected() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 290.0,
            referencePrice = 350.0,
            budget = 300.0
        )

        assertEquals(PurchaseVerdict.GOOD_DEAL, result.verdict)
        assertEquals(60.0, result.savings!!, delta)
        assertEquals(17.142857, result.savingsPercent!!, delta)
    }

    @Test
    fun fairPriceIsDetected() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 100.0,
            referencePrice = 105.0
        )

        assertEquals(PurchaseVerdict.FAIR_PRICE, result.verdict)
    }

    @Test
    fun expensiveProductIsDetected() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 120.0,
            referencePrice = 100.0
        )

        assertEquals(PurchaseVerdict.EXPENSIVE, result.verdict)
    }

    @Test
    fun overBudgetTakesPriority() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 290.0,
            referencePrice = 350.0,
            budget = 250.0
        )

        assertEquals(PurchaseVerdict.OVER_BUDGET, result.verdict)
    }

    @Test
    fun missingReferenceReturnsInsufficientData() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 200.0
        )

        assertEquals(
            PurchaseVerdict.INSUFFICIENT_DATA,
            result.verdict
        )
        assertNull(result.savings)
        assertNull(result.savingsPercent)
    }

    @Test
    fun customThresholdIsApplied() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 95.0,
            referencePrice = 100.0,
            goodDealThresholdPercent = 5.0
        )

        assertEquals(PurchaseVerdict.GOOD_DEAL, result.verdict)
    }

    @Test
    fun exactBudgetIsAllowed() {
        val result = PurchaseWorthinessCalculator.evaluate(
            currentPrice = 300.0,
            referencePrice = 350.0,
            budget = 300.0
        )

        assertEquals(PurchaseVerdict.GOOD_DEAL, result.verdict)
    }

    @Test
    fun negativePriceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PurchaseWorthinessCalculator.evaluate(
                currentPrice = -50.0
            )
        }
    }

    @Test
    fun zeroReferencePriceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PurchaseWorthinessCalculator.evaluate(
                currentPrice = 100.0,
                referencePrice = 0.0
            )
        }
    }

    @Test
    fun negativeBudgetIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PurchaseWorthinessCalculator.evaluate(
                currentPrice = 100.0,
                budget = -10.0
            )
        }
    }

    @Test
    fun invalidThresholdIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            PurchaseWorthinessCalculator.evaluate(
                currentPrice = 100.0,
                referencePrice = 120.0,
                goodDealThresholdPercent = 150.0
            )
        }
    }
}
