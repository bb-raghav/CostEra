package com.costera.app.ui.theme

enum class CosteraThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromStoredValue(value: String?): CosteraThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
