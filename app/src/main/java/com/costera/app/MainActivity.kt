
package com.costera.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.costera.app.ui.theme.CostEraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            CostEraTheme {
                CosteraHomeScreen()
            }
        }
    }
}

@Composable
fun CosteraHomeScreen() {

    var searchQuery by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            // Brand heading
            Column {
                Text(
                    text = "COSTERA",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Smarter Decisions. Better Purchases.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            // Search section
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "What are you looking to buy?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Search products or paste a link...")
                    },
                    singleLine = true
                )

                Button(
                    onClick = {
                        message = if (searchQuery.isBlank()) {
                            "Enter a product to compare."
                        } else {
                            "Product search coming soon: $searchQuery"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Compare prices")
                }
            }

            // Main features
            Text(
                text = "Explore Costera",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            FeatureCard(
                title = "Scan a product",
                description = "Scan a barcode to identify and compare a product.",
                onClick = {
                    message = "Barcode scanning coming soon."
                }
            )

            FeatureCard(
                title = "Compare your cart",
                description = "Find which platform offers the best total basket price.",
                onClick = {
                    message = "Cart comparison coming soon."
                }
            )

            FeatureCard(
                title = "Is it worth buying?",
                description = "Evaluate pack sizes, discounts and actual value.",
                onClick = {
                    message = "Purchase analysis coming soon."
                }
            )

            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun FeatureCard(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
