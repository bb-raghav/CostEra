package com.costera.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.costera.app.ai.*
import com.costera.app.domain.ProductIdentity

@Composable
fun AIAction(label: String, input: Any, enabled: Boolean = true, request: suspend () -> String) {
    key(input) {
        var open by remember { mutableStateOf(false) }
        TextButton(onClick = { open = true }, enabled = enabled) { Text(label) }
        if (open) {
            var attempt by remember { mutableIntStateOf(0) }
            var answer by remember { mutableStateOf<String?>(null) }
            var error by remember { mutableStateOf<AIError?>(null) }
            LaunchedEffect(attempt) {
                answer = null
                error = null
                try { answer = request() } catch (failure: AIException) { error = failure.reason }
            }
            AlertDialog(onDismissRequest = { open = false }, title = { Text(label) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            error != null -> Text(error!!.hint)
                            answer != null -> Text(answer!!)
                            else -> { CircularProgressIndicator(); Text("Preparing an answer…") }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
                dismissButton = { if (answer != null || error != null) TextButton(onClick = { attempt++ }) {
                    Text(if (error != null) "Retry" else "Ask again")
                } })
        }
    }
}

@Composable
fun AdvisorAction(evidence: AdvisorEvidence) {
    AIAction("Explain this comparison", evidence) {
        val (advice, source) = PurchaseAdvisor().explain(evidence)
        buildList {
            add(advice.recommendationTitle)
            advice.recommendedOptionId?.let { add("Recommended store · $it") }
            add(advice.reasoning)
            addAll(advice.advantages)
            addAll(advice.disadvantages)
            addAll(advice.caveats)
            if (advice.missingInformation.isNotEmpty()) add("Missing · " + advice.missingInformation.joinToString())
            add(advice.confidence + " · " + source)
        }.joinToString("\n\n")
    }
}

@Composable
fun ProductIntelligenceActions(item: ProductIdentity, category: String?) {
    key(item, category) {
        var expand by remember { mutableStateOf(false) }
        TextButton(onClick = { expand = !expand }) { Text("Product intelligence") }
        if (expand) {
            val service = remember { ProductIntelligence() }
            Text("Gemini may process these product labels in the cloud.", style = MaterialTheme.typography.bodySmall)
            AIAction("Interpret product label", item to category, enabled = item.name.isNotBlank()) {
                val (p, source) = service.interpret(item, category)
                listOf(p.normalizedProductName, listOf(p.brand,p.variant,p.category,p.quantity,p.unit).filter(String::isNotBlank).joinToString(" · "),
                    p.explanation, p.ambiguityFlags.joinToString(), "Model confidence ${(p.confidence * 100).toInt()}% · $source")
                    .filter(String::isNotBlank).joinToString("\n")
            }
            var title by remember { mutableStateOf("") }
            OutlinedTextField(value = title, onValueChange = { title = it.take(1800) }, label = { Text("Other listing title") }, maxLines = 2)
            AIAction("Check product match", item to title, enabled = title.isNotBlank()) {
                val (m, source) = service.match(item, ProductIdentity(name = title), category, null)
                listOf(m.classification.replace('_',' '), m.explanation,
                    m.matchingAttributes.takeIf { it.isNotEmpty() }?.joinToString(prefix = "Matching · "),
                    m.conflictingAttributes.takeIf { it.isNotEmpty() }?.joinToString(prefix = "Conflicting · "),
                    "Confidence ${(m.confidence * 100).toInt()}% · $source").filterNotNull().joinToString("\n")
            }
        }
    }
}
