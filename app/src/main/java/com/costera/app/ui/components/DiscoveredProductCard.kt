package com.costera.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.costera.app.data.DiscoveredProduct
import java.text.DateFormat
import java.util.Date

@Composable
fun DiscoveredProductCard(
    product: DiscoveredProduct,
    actionLabel: String = "Tap to compare retailer offers",
    onClick: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val fetchedAtLabel = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(product.retrievedAtEpochMillis))
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteProductImage(
                imageUrl = product.imageUrl,
                contentDescription = product.displayName,
                modifier = Modifier.size(70.dp).clip(RoundedCornerShape(11.dp)),
                contentScale = ContentScale.Fit
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(product.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                listOfNotNull(product.brand, product.variant, product.quantityText, product.categories)
                    .filter(String::isNotBlank)
                    .take(3)
                    .joinToString(" · ")
                    .takeIf(String::isNotBlank)
                    ?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(
                    "Source: ${product.source.displayName} · fetched $fetchedAtLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Community-contributed product data", style = MaterialTheme.typography.labelSmall)
                product.imagePhotographer?.let { photographer ->
                    Text("Photo credit: $photographer", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(product.sourceUrl) } }
                ) { Text("Open source record") }
                Text(actionLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
