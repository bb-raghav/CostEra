
package com.costera.app.domain

enum class PurchaseVerdict {
    GOOD_DEAL,
    FAIR_PRICE,
    EXPENSIVE,
    OVER_BUDGET,
    INSUFFICIENT_DATA
}

data class PurchaseWorthinessResult(
    val currentPrice: Double,
    val referencePrice: Double?,
    val budget: Double?,
    val savings: Double?,
    val savingsPercent: Double?,
    val verdict: PurchaseVerdict,
    val reason: String
)

object PurchaseWorthinessCalculator {

    fun evaluate(
        currentPrice: Double,
        referencePrice: Double? = null,
        budget: Double? = null,
        goodDealThresholdPercent: Double = 10.0,
        expensiveThresholdPercent: Double = 10.0
    ): PurchaseWorthinessResult {

        require(currentPrice.isFinite() && currentPrice >= 0.0) {
            "Current price must be valid"
        }

        require(
            referencePrice == null ||
                    (referencePrice.isFinite() && referencePrice > 0.0)
        ) {
            "Reference price must be positive"
        }

        require(
            budget == null ||
                    (budget.isFinite() && budget >= 0.0)
        ) {
            "Budget must be non-negative"
        }

        require(
            goodDealThresholdPercent.isFinite() &&
                    goodDealThresholdPercent in 0.0..100.0
        )

        require(
            expensiveThresholdPercent.isFinite() &&
                    expensiveThresholdPercent >= 0.0
        )

        val savings = referencePrice?.minus(currentPrice)

        val savingsPercent = referencePrice?.let {
            ((it - currentPrice) / it) * 100.0
        }

        val verdict = when {
            budget != null && currentPrice > budget ->
                PurchaseVerdict.OVER_BUDGET

            referencePrice == null ->
                PurchaseVerdict.INSUFFICIENT_DATA

            savingsPercent!! >= goodDealThresholdPercent ->
                PurchaseVerdict.GOOD_DEAL

            savingsPercent <= -expensiveThresholdPercent ->
                PurchaseVerdict.EXPENSIVE

            else ->
                PurchaseVerdict.FAIR_PRICE
        }

        val reason = when (verdict) {
            PurchaseVerdict.GOOD_DEAL ->
                "Price is at least $goodDealThresholdPercent% below the reference."

            PurchaseVerdict.FAIR_PRICE ->
                "Price is close to the reference price."

            PurchaseVerdict.EXPENSIVE ->
                "Price is significantly above the reference."

            PurchaseVerdict.OVER_BUDGET ->
                "The purchase exceeds the user's budget."

            PurchaseVerdict.INSUFFICIENT_DATA ->
                "A reference price is required to assess value."
        }

        return PurchaseWorthinessResult(
            currentPrice = currentPrice,
            referencePrice = referencePrice,
            budget = budget,
            savings = savings,
            savingsPercent = savingsPercent,
            verdict = verdict,
            reason = reason
        )
    }
}


