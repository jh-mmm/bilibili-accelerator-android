package io.github.jh_mmm.biliaccelerator.ui.theme

import androidx.annotation.StringRes
import io.github.jh_mmm.biliaccelerator.R

enum class UiThemeMode(@param:StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_mode_system),
    LIGHT(R.string.theme_mode_light),
    DARK(R.string.theme_mode_dark);

    fun resolveDark(isSystemInDarkTheme: Boolean): Boolean = when (this) {
        SYSTEM -> isSystemInDarkTheme
        LIGHT -> false
        DARK -> true
    }
}

enum class UiStyle(
    val label: String,
    @param:StringRes val labelRes: Int
) {
    MIUIX("MIUIX", R.string.ui_style_miuix),
    MATERIAL3("Material 3", R.string.ui_style_material3);

    companion object {
        /**
         * Resolves a persisted [UiStyle] name, migrating legacy `"MATERIAL3_EXPRESSIVE"`
         * values gracefully to [MATERIAL3].
         */
        fun fromStoredName(name: String?): UiStyle = when (name) {
            "MATERIAL3_EXPRESSIVE" -> MATERIAL3
            else -> runCatching { valueOf(name ?: "") }.getOrDefault(MIUIX)
        }
    }
}

enum class BottomBarStyle(@param:StringRes val labelRes: Int) {
    FOLLOW_STYLE(R.string.bottom_bar_follow_style),
    FLOATING(R.string.bottom_bar_floating),
    DOCKED(R.string.bottom_bar_docked)
}

data class UiPreferences(
    val themeMode: UiThemeMode = UiThemeMode.SYSTEM,
    val style: UiStyle = UiStyle.MIUIX,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.FOLLOW_STYLE,
    val dynamicColor: Boolean = true
)
