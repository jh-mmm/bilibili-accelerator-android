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

data class UiPreferences(
    val themeMode: UiThemeMode = UiThemeMode.SYSTEM
)
