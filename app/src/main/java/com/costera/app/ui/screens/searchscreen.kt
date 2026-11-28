package com.costera.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.costera.app.data.FirestoreProduct
import com.costera.app.data.ProductSearchRepository
import com.costera.app.ui.components.CosteraEmptyState
import com.costera.app.ui.components.CosteraPrimaryButton
import com.costera.app.ui.components.CosteraSectionHeader

@Composable
fun SearchScreen(
    initialQuery: String?,
    recentQueries: List<String>,
    onQueryRecorded: (String) -> Unit,
    onProductSelected: (FirestoreProduct) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FirestoreProduct>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val repository = remember { runCatching { ProductSearchRepository() }.getOrNull() }

    fun performSearch(rawQuery: String) {
        val clean = rawQuery.trim()
        query = clean
        if (clean.isBlank()) {
            results = emptyList()
            hasSearched = false
            errorMessage = null
            isLoading = false
            return
        }
        val repo = repository
        if (repo == null) {
            errorMessage = "The product catalog is not configured."
            hasSearched = true
            return
        }
        hasSearched = true
        isLoading = true
        errorMessage = null
        onQueryRecorded(clean)
        try {
            repo.searchProducts(
                clean,
                onSuccess = { found -> results = found; isLoading = false },
                onError = { error ->
                    results = emptyList()
                    isLoading = false
                    errorMessage = error.localizedMessage ?: "Product search is unavailable."
                }
            )
        } catch (error: Exception) {
            isLoading = false
            errorMessage = error.localizedMessage ?: "Product search is unavailable."
        }
    }

    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank() && initialQuery != query) performSearch(initialQuery)
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Search", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Search the connected product catalog.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; errorMessage = null },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Name, brand or category") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    androidx.compose.material3.IconButton(onClick = { performSearch("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { performSearch(query) }),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        )

        if (!hasSearched && recentQueries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CosteraSectionHeader("Recent searches")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recentQueries.take(6), key = { it }) { recent ->
                        AssistChip(onClick = { performSearch(recent) }, label = { Text(recent) })
                    }
                }
            }
        }

        CosteraPrimaryButton(
            onClick = { performSearch(query) },
            enabled = query.isNotBlank() && !isLoading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (isLoading) "Searching…" else "Search catalog")
        }

        AnimatedContent(
            targetState = SearchPresentation(isLoading, hasSearched, errorMessage, results),
            modifier = Modifier.fillMaxWidth().then(if (isLoading || results.isNotEmpty()) Modifier.weight(1f) else Modifier),
            transitionSpec = {
                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 24 }) togetherWith fadeOut(tween(120))
            },
            label = "searchResults"
        ) { presentation ->
            when {
                presentation.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                presentation.error != null -> CosteraEmptyState(
                    "Search unavailable",
                    presentation.error,
                    modifier = Modifier.padding(top = 8.dp),
                    icon = Icons.Default.Search
                )
                presentation.searched && presentation.results.isEmpty() -> CosteraEmptyState(
                    "No matches",
                    "Try another product name, brand, or category.",
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    icon = Icons.Default.Search
                )
                presentation.searched -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.animateContentSize(tween(180))
                ) {
                    items(presentation.results, key = { it.id }) { product ->
                        Card(
                            onClick = { onProductSelected(product) },
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        listOf(product.brand, "${product.quantity} ${product.unit}", product.category)
                                            .filter(String::isNotBlank).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (product.isSampleData) {
                                        Text(
                                            "Sample catalog data",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> CosteraEmptyState(
                    "Search the catalog",
                    "Search connected catalog listings. No sample products are shown.",
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    icon = Icons.Default.Search
                )
            }
        }
    }
}

private data class SearchPresentation(
    val loading: Boolean,
    val searched: Boolean,
    val error: String?,
    val results: List<FirestoreProduct>
)

@Composable
internal fun MessagePanel(title: String, detail: String) {
    CosteraEmptyState(title = title, detail = detail)
}
