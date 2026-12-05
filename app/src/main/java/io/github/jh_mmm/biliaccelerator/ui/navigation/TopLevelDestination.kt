package io.github.jh_mmm.biliaccelerator.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.jh_mmm.biliaccelerator.R
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Settings

enum class TopLevelDestination(
    @param:StringRes val titleRes: Int,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector,
    val miuixUnselectedIcon: ImageVector,
    val miuixSelectedIcon: ImageVector
) {
    DASHBOARD(
        titleRes = R.string.title_dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        miuixUnselectedIcon = MiuixIcons.Regular.GridView,
        miuixSelectedIcon = MiuixIcons.Heavy.GridView
    ),
    SETTINGS(
        titleRes = R.string.title_settings,
        unselectedIcon = Icons.Outlined.Tune,
        selectedIcon = Icons.Filled.Tune,
        miuixUnselectedIcon = MiuixIcons.Regular.Settings,
        miuixSelectedIcon = MiuixIcons.Heavy.Settings
    ),
    ABOUT(
        titleRes = R.string.title_about,
        unselectedIcon = Icons.Outlined.Info,
        selectedIcon = Icons.Filled.Info,
        miuixUnselectedIcon = MiuixIcons.Regular.Info,
        miuixSelectedIcon = MiuixIcons.Heavy.Info
    )
}
