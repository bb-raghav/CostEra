package com.costera.app.ui.components

import android.location.Address
import android.location.Geocoder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.costera.app.model.DeliveryArea
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DeliveryAreaPicker(
    selectedArea: DeliveryArea?,
    onAreaSelected: (DeliveryArea) -> Unit,
    enabled: Boolean = true,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    val button: @Composable () -> Unit = {
        OutlinedButton(
            enabled = enabled,
            onClick = { showDialog = true },
            modifier = modifier,
            contentPadding = if (compact) PaddingValues(horizontal = 9.dp, vertical = 5.dp) else PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (compact) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(17.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Deliver to", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Text(
                            if (!enabled) "Loading…" else selectedArea?.label ?: "Choose area",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Column {
                    Text("Delivery area", style = MaterialTheme.typography.labelSmall)
                    Text(
                        if (!enabled) "Loading saved location…" else selectedArea?.label ?: "Choose delivery area",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
    if (compact) button()
    else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.End) { button() }
    if (showDialog) DeliveryAreaDialog(
        onDismiss = { showDialog = false },
        onSelect = { area -> onAreaSelected(area); showDialog = false }
    )
}

@Composable
private fun DeliveryAreaDialog(
    onDismiss: () -> Unit,
    onSelect: (DeliveryArea) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Address>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose delivery area") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; results = emptyList(); message = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search address, area or PIN code") }
                )
                TextButton(
                    enabled = query.isNotBlank() && !searching,
                    onClick = {
                        searching = true
                        scope.launch {
                            results = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (!Geocoder.isPresent()) emptyList()
                                    else Geocoder(context, Locale.getDefault()).getFromLocationName(query.trim(), 5).orEmpty()
                                }.getOrDefault(emptyList())
                            }
                            searching = false
                            message = if (results.isEmpty()) "No matching areas found. Try a nearby area or PIN code." else "Select the correct delivery area."
                        }
                    }
                ) { Text(if (searching) "Searching…" else "Search") }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                results.forEach { address ->
                    val label = (0..address.maxAddressLineIndex).mapNotNull { address.getAddressLine(it) }.joinToString(", ")
                    TextButton(onClick = {
                        val area = DeliveryArea(label.ifBlank { query.trim() }, address.latitude, address.longitude)
                        if (area.hasValidCoordinates) onSelect(area)
                        else message = "That result does not include valid delivery coordinates."
                    }) { Text(label.ifBlank { query.trim() }, maxLines = 2) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

