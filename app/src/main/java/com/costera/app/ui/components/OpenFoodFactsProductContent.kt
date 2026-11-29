package com.costera.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.costera.app.data.FoodProductLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

@Composable
fun OpenFoodFactsProductContent(product: FoodProductLookup, incomplete: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(product.productName ?: product.genericName ?: "Product record found", style = MaterialTheme.typography.titleMedium)
        product.genericName?.takeIf { it != product.productName }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        product.brand?.let { Text("Brand: $it", style = MaterialTheme.typography.bodySmall) }
        product.quantity?.let { Text("Quantity: $it", style = MaterialTheme.typography.bodySmall) }
        product.categories?.let { Text("Categories: $it", style = MaterialTheme.typography.bodySmall) }
        Text("Product type: ${product.category.name.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall)
        product.barcode.let { Text("Barcode: $it", style = MaterialTheme.typography.bodySmall) }
        product.imageFrontUrl?.let { imageUrl ->
            val image by produceState<ImageBitmap?>(initialValue = null, imageUrl) {
                value = withContext(Dispatchers.IO) {
                    runCatching { URL(imageUrl).openStream().use(BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull()
                }
            }
            image?.let { Image(it, "Product image", Modifier.fillMaxWidth().heightIn(max = 160.dp), contentScale = ContentScale.Fit) }
        }
        product.ingredients?.let { Text("Ingredients: $it", style = MaterialTheme.typography.bodySmall) }
        if (incomplete) Text("Some product details are not available.", style = MaterialTheme.typography.labelSmall)
        Text("Source: ${product.dataSource} · community contributed, not manufacturer verified.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        product.sourceProductUrl?.let { Text("Source record: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
