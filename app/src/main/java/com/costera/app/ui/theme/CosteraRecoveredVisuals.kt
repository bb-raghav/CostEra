package com.costera.app.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Screen-scoped visual treatment recovered from Costera's approved UI files.
 * It intentionally changes presentation only; callers retain their existing state and actions.
 */
private val RecoveredNavy = Color(0xFF071723)
private val RecoveredCardNavy = Color(0xFF102434)
private val RecoveredTeal = Color(0xFF27E4C5)
private val RecoveredWhite = Color(0xFFFFFFFF)
private val RecoveredMuted = Color(0xFFA8BAC8)
private val RecoveredBorder = Color(0xFF284354)
private val RecoveredElevated = Color(0xFF173044)

@Composable
fun CosteraRecoveredVisuals(content: @Composable () -> Unit) {
    val current = MaterialTheme.colorScheme
    val recovered = current.copy(
        primary = RecoveredTeal,
        onPrimary = RecoveredNavy,
        primaryContainer = RecoveredCardNavy,
        onPrimaryContainer = RecoveredWhite,
        secondary = RecoveredTeal,
        onSecondary = RecoveredNavy,
        tertiary = RecoveredTeal,
        onTertiary = RecoveredNavy,
        background = RecoveredNavy,
        onBackground = RecoveredWhite,
        surface = RecoveredNavy,
        onSurface = RecoveredWhite,
        surfaceVariant = RecoveredCardNavy,
        onSurfaceVariant = RecoveredMuted,
        outline = RecoveredBorder,
        outlineVariant = RecoveredBorder,
        surfaceContainerLowest = RecoveredNavy,
        surfaceContainerLow = RecoveredCardNavy,
        surfaceContainer = RecoveredCardNavy,
        surfaceContainerHigh = RecoveredElevated,
        surfaceContainerHighest = RecoveredElevated,
        surfaceBright = RecoveredElevated,
        surfaceDim = RecoveredNavy
    )
    MaterialTheme(colorScheme = recovered) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = recovered.background,
            content = content
        )
    }
}
