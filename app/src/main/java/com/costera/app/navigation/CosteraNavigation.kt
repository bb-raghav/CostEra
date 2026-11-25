package com.costera.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.costera.app.ui.screens.*

@Composable
fun CosteraNavigation() {

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen()
        }

        composable("search") {
            SearchScreen()
        }

        composable("product_details") {
            ProductDetailsScreen()
        }

        composable("comparison") {
            ComparisonScreen()
        }

        composable("cart") {
            CartScreen()
        }
    }
}