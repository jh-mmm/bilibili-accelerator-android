package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.github.jh_mmm.biliaccelerator.ui.navigation.TopLevelDestination
import io.github.jh_mmm.biliaccelerator.ui.theme.isAcceleratorDarkTheme
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationRailDisplayMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem

@Composable
fun AcceleratorBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    backdropState: FrostedBackdropState,
    modifier: Modifier = Modifier
) {
    val darkTheme = isAcceleratorDarkTheme()
    val surfaceColor = MiuixTheme.colorScheme.surface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .hyperFrostedGlass(
                state = backdropState,
                darkTheme = darkTheme,
                surfaceColor = surfaceColor
            )
    ) {
        MiuixNavigationBar(
            color = Color.Transparent,
            showDivider = true,
            mode = NavigationBarDisplayMode.IconAndText
        ) {
            destinations.forEach { dest ->
                val selected = dest == currentDestination
                MiuixNavigationBarItem(
                    selected = selected,
                    onClick = { onNavigateToDestination(dest) },
                    icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    label = stringResource(dest.titleRes)
                )
            }
        }
    }
}

@Composable
fun AcceleratorNavigationRail(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    MiuixNavigationRail(
        modifier = modifier,
        showDivider = true,
        mode = NavigationRailDisplayMode.IconAndText
    ) {
        destinations.forEach { dest ->
            val selected = dest == currentDestination
            MiuixNavigationRailItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                label = stringResource(dest.titleRes)
            )
        }
    }
}
