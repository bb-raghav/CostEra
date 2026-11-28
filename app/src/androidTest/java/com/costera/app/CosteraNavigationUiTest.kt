package com.costera.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import com.costera.app.navigation.CosteraRoutes
import com.costera.app.ui.components.CosteraBottomBar
import com.costera.app.ui.screens.HomeScreen
import com.costera.app.ui.screens.SettingsScreen
import com.costera.app.ui.theme.CosteraThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CosteraNavigationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeDashboardSearchActionOpensSearch() {
        var requestedQuery: String? = null
        composeRule.setContent {
            MaterialTheme {
                HomeScreen(
                    recentQueries = listOf("tea"),
                    recentlyViewed = emptyList(),
                    cartItemCount = 0,
                    onSearch = { requestedQuery = it },
                    onScan = {},
                    onCart = {},
                    onAnalysis = {},
                    onProductSelected = {},
                    onSettings = {}
                )
            }
        }
        composeRule.onNodeWithText("Make every purchase count.").assertExists()
        composeRule.onNodeWithText("Recent searches").assertExists()
        composeRule.onNodeWithText("Search products or brands").performTextInput("tea")
        composeRule.onNodeWithText("Search catalog").performClick()
        composeRule.runOnIdle { assertEquals("tea", requestedQuery) }
    }

    @Test
    fun settingsThemeSelectionEmitsMode() {
        var selectedMode = CosteraThemeMode.SYSTEM
        composeRule.setContent {
            MaterialTheme {
                SettingsScreen(themeMode = selectedMode, onThemeModeChange = { selectedMode = it })
            }
        }
        composeRule.onNodeWithText("System default").assertExists()
        composeRule.onNodeWithText("Light").performClick()
        composeRule.runOnIdle { assertEquals(CosteraThemeMode.LIGHT, selectedMode) }
    }

    @Test
    fun bottomBarHighlightsCurrentTabAndRoutesScan() {
        var destination = ""
        composeRule.setContent {
            MaterialTheme {
                CosteraBottomBar(currentRoute = CosteraRoutes.SEARCH, onNavigate = { destination = it })
            }
        }
        composeRule.onNodeWithText("Search").assertIsSelected()
        composeRule.onNodeWithText("Scan").performClick()
        composeRule.runOnIdle { assertEquals(CosteraRoutes.SCAN, destination) }
    }
}
