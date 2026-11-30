package com.costera.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.costera.app.data.FoodProductLookup

@Composable
fun OpenFoodFactsProductContent(product: FoodProductLookup, incomplete: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        product.imageFrontUrl?.let { imageUrl ->
            RemoteProductImage(
                imageUrl = imageUrl,
                contentDescription = product.productName ?: "Product image",
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
        }
        Text(product.productName ?: product.genericName ?: "Product record found", style = MaterialTheme.typography.titleMedium)
        product.genericName?.takeIf { it != product.productName }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        product.brand?.let { Text("Brand: $it", style = MaterialTheme.typography.bodySmall) }
        product.quantity?.let { Text("Quantity: $it", style = MaterialTheme.typography.bodySmall) }
        product.categories?.let { Text("Categories: $it", style = MaterialTheme.typography.bodySmall) }
        Text("Product type: ${product.category.name.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall)
        Text("Barcode: ${product.barcode}", style = MaterialTheme.typography.bodySmall)
        product.ingredients?.let { Text("Ingredients: $it", style = MaterialTheme.typography.bodySmall) }
        if (incomplete) Text("Some product details are not available.", style = MaterialTheme.typography.labelSmall)
        Text("Source: ${product.dataSource} · community contributed, not manufacturer verified.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        product.sourceProductUrl?.let { Text("Source record: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
