package com.costera.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.costera.app.domain.ComparisonResult
import com.costera.app.domain.PriceCalculator
import com.costera.app.ui.components.CosteraSectionHeader

@Composable
fun ComparisonScreen(result: ComparisonResult?, loading: Boolean, message: String?) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Offer comparison", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Compare the available listings side by side.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            message != null -> MessagePanel("Comparison unavailable", message)
            result == null -> MessagePanel("Choose a product", "Select a catalog product to view its available offers.")
            else -> {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("LOWEST LISTED OFFER", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(result.cheapestProduct.platform, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        AnimatedContent(
                            targetState = currency(result.cheapestProduct.price),
                            label = "bestOfferPrice"
                        ) { amount ->
                            Text(amount, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("Checkout fees are not included because fee data isn’t available.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    "${result.cheapestProduct.name} · ${result.cheapestProduct.brand}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CosteraSectionHeader("Available listings")
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(result.sortedProducts, key = { "${it.platform}:${it.id}" }) { offer ->
                        val unitPrice = runCatching { PriceCalculator.calculateStandardUnitPrice(offer) }.getOrNull()
                        val isLowest = offer == result.cheapestProduct
                        Card(
                            modifier = Modifier.fillMaxWidth().animateContentSize(tween(180)),
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(
                                if (isLowest) 1.5.dp else 1.dp,
                                if (isLowest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isLowest) MaterialTheme.colorScheme.surfaceContainerHigh
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(15.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(offer.platform, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("${offer.quantity} ${offer.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (unitPrice != null) {
                                        Text(
                                            "${currency(unitPrice)} per ${standardUnit(offer.unit)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(currency(offer.price), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun standardUnit(unit: String) = when (unit.lowercase()) {
    "g", "kg" -> "kg"
    "ml", "l" -> "L"
    "piece" -> "piece"
    else -> unit
}
