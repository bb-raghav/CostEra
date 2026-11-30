package com.costera.app.ui.screens

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.costera.app.ai.GeminiGateway
import com.costera.app.ai.FirebaseInference
import com.costera.app.ui.components.AIAction
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.costera.app.ui.components.CosteraLogo
import com.costera.app.ui.theme.CosteraThemeMode
import com.costera.app.ui.theme.CosteraRecoveredVisuals

@Composable
fun SettingsScreen(themeMode: CosteraThemeMode, onThemeModeChange: (CosteraThemeMode) -> Unit) {
    val context = LocalContext.current
    val versionName = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
    CosteraRecoveredVisuals {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Choose how Costera looks on this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("APPEARANCE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            ThemeOptions.forEach { (mode, label, description) ->
                val selected = themeMode == mode
                val background by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                    animationSpec = tween(150),
                    label = "themeOptionSurface"
                )
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onThemeModeChange(mode) },
                    color = background,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = { onThemeModeChange(mode) })
                        Column(
                            Modifier.weight(1f).padding(start = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CosteraLogo(compact = true)
                Text("On-device product interpretation", style = MaterialTheme.typography.titleSmall)
                AIAction("Check model availability", Unit) { FirebaseInference.localStatus() }
                AIAction("Download model if available", Unit) { FirebaseInference.prepareLocalModel() }
                if ((context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                    AIAction("Test Gemini connection", Unit) { GeminiGateway.connectivity() }
                }
                Text("Shopping intelligence for clearer purchase decisions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Version $versionName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }
}

private val ThemeOptions = listOf(
    Triple(CosteraThemeMode.SYSTEM, "System default", "Follow your device appearance"),
    Triple(CosteraThemeMode.LIGHT, "Light", "Use the warm light color scheme"),
    Triple(CosteraThemeMode.DARK, "Dark", "Use the graphite and aqua color scheme")
)
