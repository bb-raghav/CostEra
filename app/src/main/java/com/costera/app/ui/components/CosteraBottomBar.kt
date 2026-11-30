package com.costera.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.costera.app.navigation.CosteraRoutes
import com.costera.app.ui.theme.CosteraAqua
import com.costera.app.ui.theme.CosteraGraphiteHigher
import com.costera.app.ui.theme.CosteraGraphiteSurface
import com.costera.app.ui.theme.CosteraTextSecondary

private data class BottomNavItem(val label: String, val icon: ImageVector, val route: String)

@Composable
fun CosteraBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    darkStyle: Boolean = false,
) {
    val items = listOf(
        BottomNavItem("Home", Icons.Default.Home, CosteraRoutes.HOME),
        BottomNavItem("Search", Icons.Default.Search, CosteraRoutes.SEARCH),
        BottomNavItem("Scan", Icons.Default.QrCodeScanner, CosteraRoutes.SCAN),
        BottomNavItem("Compare", Icons.AutoMirrored.Filled.CompareArrows, CosteraRoutes.COMPARISON),
        BottomNavItem("Cart", Icons.Default.ShoppingCart, CosteraRoutes.CART)
    )
    NavigationBar(
        containerColor = if (darkStyle) CosteraGraphiteSurface else MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        items.forEach { (label, icon, route) ->
            val selected = currentRoute == route
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.08f else 1f,
                animationSpec = tween(durationMillis = 150),
                label = "bottomNavIconScale"
            )
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        icon,
                        contentDescription = label,
                        modifier = Modifier.size(22.dp).graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                    )
                },
                label = { Text(label) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = if (darkStyle) CosteraAqua else MaterialTheme.colorScheme.primary,
                    selectedTextColor = if (darkStyle) CosteraAqua else MaterialTheme.colorScheme.primary,
                    unselectedIconColor = if (darkStyle) CosteraTextSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = if (darkStyle) CosteraTextSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = if (darkStyle) CosteraGraphiteHigher else MaterialTheme.colorScheme.surfaceContainerHigh
                )
            )
        }
    }
}
