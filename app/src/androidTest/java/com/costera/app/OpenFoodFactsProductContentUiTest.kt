package com.costera.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.costera.app.data.CosteraProductCategory
import com.costera.app.data.FoodProductLookup
import com.costera.app.ui.components.OpenFoodFactsProductContent
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OpenFoodFactsProductContentUiTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun scannedProductShowsIdentityFallbackAttributionAndExplicitActions() {
        var compareTapped = false
        var scanAgainTapped = false
        val product = FoodProductLookup(
            barcode = "8901262010016",
            productName = "Amul Butter",
            genericName = null,
            brand = "Amul",
            quantity = "100 g",
            categories = null,
            imageFrontUrl = null,
            ingredients = null,
            variant = "Pasteurized",
            category = CosteraProductCategory.FOOD,
            dataSource = "Open Food Facts",
            sourceProductUrl = "https://world.openfoodfacts.org/product/8901262010016"
        )
        composeRule.setContent {
            MaterialTheme {
                OpenFoodFactsProductContent(
                    product = product,
                    incomplete = false,
                    onCompare = { compareTapped = true },
                    onScanAnother = { scanAgainTapped = true }
                )
            }
        }
        composeRule.onNodeWithText("Amul Butter").assertExists()
        composeRule.onNodeWithText("No photo").assertExists()
        composeRule.onNodeWithText("Pasteurized").assertExists()
        composeRule.onNodeWithText("100 g").assertExists()
        composeRule.onNodeWithText("Open Food Facts · community contributed, not manufacturer verified").assertExists()
        composeRule.onNodeWithText("Barcode").assertExists()
        composeRule.onNodeWithText("8901262010016").assertExists()
        composeRule.onNodeWithText("Compare prices across platforms").performClick()
        composeRule.onNodeWithText("Scan another product").performClick()
        composeRule.runOnIdle {
            assertTrue(compareTapped)
            assertTrue(scanAgainTapped)
        }
    }
}
