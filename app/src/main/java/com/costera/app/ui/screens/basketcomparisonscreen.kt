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
import com.costera.app.ai.AdvisorEvidence
import com.costera.app.ui.components.AdvisorAction
import com.costera.app.domain.CartResult
import com.costera.app.ui.components.CosteraInlineLabel
import com.costera.app.ui.components.CosteraSectionHeader

@Composable
fun BasketComparisonScreen(results: List<CartResult>, isLoading: Boolean, error: String?) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Basket comparison", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Compare complete baskets using the available item offers.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            isLoading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> MessagePanel("Basket comparison unavailable", error)
            results.isEmpty() -> MessagePanel("No basket totals yet", "Add catalog items with available offers to compare platform totals.")
            else -> {
                val winner = results.filter { it.isComplete }.minByOrNull { it.subtotal }
                if (winner != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("LOWEST LISTED BASKET SUBTOTAL", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(winner.platform, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            AnimatedContent(targetState = currency(winner.subtotal), label = "bestBasketTotal") { amount ->
                                Text(amount, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            }
                            val runnerUp = results.filter { it.isComplete && it.platform != winner.platform }
                                .minByOrNull(CartResult::subtotal)
                            if (runnerUp != null) {
                                val difference = (runnerUp.subtotal - winner.subtotal).coerceAtLeast(0.0)
                                Text(
                                    if (difference > 0.0) {
                                        "${currency(difference)} lower listed subtotal than ${runnerUp.platform}; fees are not included."
                                    } else {
                                        "Same listed subtotal as ${runnerUp.platform}; fees are not included."
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                CosteraSectionHeader("Platform totals")
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    item { AdvisorAction(AdvisorEvidence.basket(results)) }
                    items(results, key = { it.platform }) { result ->
                        Card(
                            modifier = Modifier.fillMaxWidth().animateContentSize(tween(180)),
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(result.platform, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (result.isComplete) "All basket items available" else "Missing ${result.missingProductIds.size} basket item(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    AnimatedContent(targetState = currency(result.subtotal), label = "platformBasketTotal") { amount ->
                                        Text(amount, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CosteraInlineLabel("Subtotal", currency(result.subtotal))
                                CosteraInlineLabel("Checkout fees and discounts", "Unavailable")
                            }
                        }
                    }
                }
                Text(
                    "These subtotals exclude checkout fees and discounts. Final payable amounts are unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


