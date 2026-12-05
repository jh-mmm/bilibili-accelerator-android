package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.ui.navigation.TopLevelDestination
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalBottomBarStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.resolveUseFloatingBottomBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDefaults
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationRailDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem

@Composable
fun AcceleratorBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiStyle = LocalUiStyle.current
    val bottomBarStyle = LocalBottomBarStyle.current
    val useFloating = resolveUseFloatingBottomBar(uiStyle, bottomBarStyle)

    if (uiStyle == UiStyle.MIUIX) {
        if (useFloating) {
            MiuixFloatingBottomBar(
                destinations = destinations,
                currentDestination = currentDestination,
                onNavigateToDestination = onNavigateToDestination,
                modifier = modifier
            )
        } else {
            MiuixDockedBottomBar(
                destinations = destinations,
                currentDestination = currentDestination,
                onNavigateToDestination = onNavigateToDestination,
                modifier = modifier
            )
        }
    } else if (useFloating) {
        Material3FloatingBottomBar(
            destinations = destinations,
            currentDestination = currentDestination,
            onNavigateToDestination = onNavigateToDestination,
            modifier = modifier
        )
    } else {
        Material3BottomBar(
            destinations = destinations,
            currentDestination = currentDestination,
            onNavigateToDestination = onNavigateToDestination,
            modifier = modifier
        )
    }
}

@Composable
fun AcceleratorNavigationRail(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiStyle = LocalUiStyle.current

    if (uiStyle == UiStyle.MIUIX) {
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
                    icon = if (selected) dest.miuixSelectedIcon else dest.miuixUnselectedIcon,
                    label = stringResource(dest.titleRes)
                )
            }
        }
        return
    }

    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Spacer(
            modifier = Modifier
                .statusBarsPadding()
                .height(16.dp)
        )
        destinations.forEach { dest ->
            val selected = dest == currentDestination
            val title = stringResource(dest.titleRes)
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun MiuixFloatingBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingNavigationBar(
        modifier = modifier,
        mode = FloatingNavigationBarDisplayMode.IconAndText,
        shadowElevation = FloatingNavigationBarDefaults.ShadowElevation,
        showDivider = false
    ) {
        destinations.forEach { dest ->
            val selected = dest == currentDestination
            FloatingNavigationBarItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = if (selected) dest.miuixSelectedIcon else dest.miuixUnselectedIcon,
                label = stringResource(dest.titleRes)
            )
        }
    }
}

@Composable
private fun MiuixDockedBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    MiuixNavigationBar(
        modifier = modifier,
        showDivider = true,
        mode = NavigationBarDisplayMode.IconAndText
    ) {
        destinations.forEach { dest ->
            val selected = dest == currentDestination
            MiuixNavigationBarItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = if (selected) dest.miuixSelectedIcon else dest.miuixUnselectedIcon,
                label = stringResource(dest.titleRes)
            )
        }
    }
}

@Composable
private fun Material3FloatingBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = isReducedMotionEnabled()
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val useStackedLayout = maxWidth < 340.dp || fontScale >= 1.3f
        val compact = maxWidth < 360.dp
        val itemHorizontalPadding = when {
            useStackedLayout -> 10.dp
            compact -> 12.dp
            else -> 18.dp
        }
        val itemSpacing = if (compact || useStackedLayout) 4.dp else 6.dp
        val pillShape = if (useStackedLayout) RoundedCornerShape(24.dp) else CircleShape

        Surface(
            shape = if (useStackedLayout) RoundedCornerShape(28.dp) else CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 3.dp,
            border = BorderStroke(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
            ),
            modifier = Modifier
                .widthIn(max = maxWidth)
                .heightIn(min = 64.dp)
        ) {
            Row(
                modifier = Modifier
                    .then(if (useStackedLayout) Modifier.fillMaxWidth() else Modifier)
                    .selectableGroup()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = dest == currentDestination
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = if (reducedMotion) snap() else tween(180),
                        label = "m3_floating_pill_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = if (reducedMotion) snap() else tween(180),
                        label = "m3_floating_content_color"
                    )
                    val title = stringResource(dest.titleRes)

                    Box(
                        modifier = Modifier
                            .then(if (useStackedLayout) Modifier.weight(1f) else Modifier)
                            .heightIn(min = 48.dp)
                            .clip(pillShape)
                            .background(pillColor)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onNavigateToDestination(dest) }
                            )
                            .padding(
                                horizontal = itemHorizontalPadding,
                                vertical = if (useStackedLayout) 6.dp else 10.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (useStackedLayout) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = title,
                                    color = contentColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = title,
                                    color = contentColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Material3BottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        destinations.forEach { dest ->
            val selected = dest == currentDestination
            val title = stringResource(dest.titleRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
