package io.github.jh_mmm.biliaccelerator.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.jh_mmm.biliaccelerator.R
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Settings

enum class TopLevelDestination(
    @param:StringRes val titleRes: Int,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector
) {
    DASHBOARD(
        titleRes = R.string.title_dashboard,
        unselectedIcon = MiuixIcons.Regular.GridView,
        selectedIcon = MiuixIcons.Heavy.GridView
    ),
    SETTINGS(
        titleRes = R.string.title_settings,
        unselectedIcon = MiuixIcons.Regular.Settings,
        selectedIcon = MiuixIcons.Heavy.Settings
    ),
    ABOUT(
        titleRes = R.string.title_about,
        unselectedIcon = MiuixIcons.Regular.Info,
        selectedIcon = MiuixIcons.Heavy.Info
    )
}
