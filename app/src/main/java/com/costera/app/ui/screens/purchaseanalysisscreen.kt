package com.costera.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.costera.app.ai.AdvisorEvidence
import com.costera.app.ui.components.AdvisorAction
import com.costera.app.domain.PurchaseWorthinessCalculator
import com.costera.app.domain.PurchaseWorthinessResult
import com.costera.app.model.Product
import com.costera.app.ui.components.CosteraPrimaryButton

@Composable
fun PurchaseAnalysisScreen(product: Product?, onChooseProduct: () -> Unit) {
    var reference by remember(product?.id) { mutableStateOf("") }
    var budget by remember(product?.id) { mutableStateOf("") }
    var result by remember(product?.id) { mutableStateOf<PurchaseWorthinessResult?>(null) }
    var validation by remember(product?.id) { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Purchase analysis", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Decide with your own price context.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (product == null) {
            MessagePanel("Choose an offer first", "Open a product’s offer details and choose Assess price.")
            OutlinedButton(onClick = onChooseProduct) { Text("Search products") }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Current listed price · ${currency(product.price)} at ${product.platform}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedTextField(
                value = reference,
                onValueChange = { reference = it; result = null },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Reference price (optional)") },
                prefix = { Text("₹") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = budget,
                onValueChange = { budget = it; result = null },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Your budget (optional)") },
                prefix = { Text("₹") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            CosteraPrimaryButton(
                onClick = {
                    val refValue = reference.toDoubleOrNull()
                    val budgetValue = budget.toDoubleOrNull()
                    if ((reference.isNotBlank() && refValue == null) || (budget.isNotBlank() && budgetValue == null)) {
                        validation = "Enter valid amounts or leave a field blank."
                        result = null
                    } else {
                        validation = null
                        result = runCatching {
                            PurchaseWorthinessCalculator.evaluate(product.price, refValue, budgetValue)
                        }.getOrElse {
                            validation = it.message ?: "Unable to assess this price."
                            null
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Assess this price")
            }
            AnimatedVisibility(visible = result != null) {
                result?.let { assessment ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().animateContentSize(tween(200)),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                assessment.verdict.name.replace('_', ' '),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(assessment.reason)
                            AdvisorAction(AdvisorEvidence.purchase(assessment))
                            assessment.savings?.let {
                                Text("Difference from reference: ${currency(kotlin.math.abs(it))}")
                            }
                        }
                    }
                }
            }
        }
    }
}
