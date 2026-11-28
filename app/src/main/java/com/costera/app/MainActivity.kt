package com.costera.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.costera.app.navigation.CosteraNavigation
import com.costera.app.ui.components.BrandSplash
import com.costera.app.ui.theme.CostEraTheme
import com.costera.app.ui.theme.CosteraThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences("costera_preferences", MODE_PRIVATE)
        val initialMode = when {
            preferences.contains("theme_mode") -> CosteraThemeMode.fromStoredValue(preferences.getString("theme_mode", null))
            preferences.contains("dark_mode") -> if (preferences.getBoolean("dark_mode", false)) CosteraThemeMode.DARK else CosteraThemeMode.LIGHT
            else -> CosteraThemeMode.DARK
        }
        val firstCreation = savedInstanceState == null
        setContent {
            val systemDarkMode = isSystemInDarkTheme()
            val themeMode = remember { mutableStateOf(initialMode) }
            val darkMode = when (themeMode.value) {
                CosteraThemeMode.SYSTEM -> systemDarkMode
                CosteraThemeMode.LIGHT -> false
                CosteraThemeMode.DARK -> true
            }
            CostEraTheme(darkTheme = darkMode) {
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkMode
                        isAppearanceLightNavigationBars = !darkMode
                    }
                }
                val showBrandSplash = rememberSaveable { mutableStateOf(firstCreation) }
                LaunchedEffect(Unit) {
                    showBrandSplash.value = false
                }
                Box(Modifier.fillMaxSize()) {
                    CosteraNavigation(
                        themeMode = themeMode.value,
                        onThemeModeChange = { mode ->
                            themeMode.value = mode
                            preferences.edit().putString("theme_mode", mode.name).apply()
                        }
                    )
                    BrandSplash(visible = showBrandSplash.value, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}
