package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.graphicsLayer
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
import io.github.jh_mmm.biliaccelerator.ui.theme.acceleratorSemanticColors
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.resolveUseFloatingBottomBar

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

    if (useFloating) {
        if (uiStyle == UiStyle.MATERIAL3_EXPRESSIVE) {
            ExpressiveFloatingBottomBar(
                destinations = destinations,
                currentDestination = currentDestination,
                onNavigateToDestination = onNavigateToDestination,
                modifier = modifier
            )
        } else {
            MiuixFloatingBottomBar(
                destinations = destinations,
                currentDestination = currentDestination,
                onNavigateToDestination = onNavigateToDestination,
                modifier = modifier
            )
        }
    } else {
        Material3BottomBar(
            destinations = destinations,
            currentDestination = currentDestination,
            onNavigateToDestination = onNavigateToDestination,
            isExpressive = uiStyle == UiStyle.MATERIAL3_EXPRESSIVE,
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
    val isExpressive = uiStyle == UiStyle.MATERIAL3_EXPRESSIVE
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = isReducedMotionEnabled()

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
            val iconScale by animateFloatAsState(
                targetValue = if (!reducedMotion && isExpressive && selected) 1.08f else 1f,
                animationSpec = if (reducedMotion) snap() else motionScheme.fastSpatialSpec(),
                label = "rail_icon_scale"
            )
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = null,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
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
                    indicatorColor = if (isExpressive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    selectedIconColor = if (isExpressive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun ExpressiveFloatingBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val motionScheme = MaterialTheme.motionScheme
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
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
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
                        animationSpec = if (reducedMotion) snap() else motionScheme.fastEffectsSpec(),
                        label = "expressive_pill_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = if (reducedMotion) snap() else motionScheme.fastEffectsSpec(),
                        label = "expressive_content_color"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (!reducedMotion && selected) 1.08f else 1f,
                        animationSpec = if (reducedMotion) snap() else motionScheme.fastSpatialSpec(),
                        label = "expressive_icon_scale"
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
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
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
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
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
private fun MiuixFloatingBottomBar(
    destinations: List<TopLevelDestination>,
    currentDestination: TopLevelDestination,
    onNavigateToDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = isReducedMotionEnabled()
    val semanticColors = acceleratorSemanticColors()
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val useStackedLayout = maxWidth < 340.dp || fontScale >= 1.3f
        val compact = maxWidth < 360.dp
        val itemHorizontalPadding = when {
            useStackedLayout -> 10.dp
            compact -> 12.dp
            else -> 16.dp
        }
        val itemSpacing = if (compact || useStackedLayout) 4.dp else 8.dp

        Surface(
            shape = RoundedCornerShape(if (useStackedLayout) 28.dp else 32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(
                width = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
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
                    val pillBgColor by animateColorAsState(
                        targetValue = if (selected) {
                            semanticColors.floatingPillSelected
                        } else {
                            Color.Transparent
                        },
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            spring(stiffness = Spring.StiffnessMediumLow)
                        },
                        label = "pill_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = if (reducedMotion) snap() else spring(),
                        label = "content_color"
                    )
                    val title = stringResource(dest.titleRes)

                    Box(
                        modifier = Modifier
                            .then(if (useStackedLayout) Modifier.weight(1f) else Modifier)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(pillBgColor)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onNavigateToDestination(dest) }
                            )
                            .padding(
                                horizontal = itemHorizontalPadding,
                                vertical = if (useStackedLayout) 6.dp else 8.dp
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
    isExpressive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = isReducedMotionEnabled()

    NavigationBar(
        modifier = modifier,
        containerColor = if (isExpressive) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (isExpressive) 4.dp else 3.dp
    ) {
        destinations.forEach { dest ->
            val selected = dest == currentDestination
            val title = stringResource(dest.titleRes)
            val iconScale by animateFloatAsState(
                targetValue = if (!reducedMotion && isExpressive && selected) 1.08f else 1f,
                animationSpec = if (reducedMotion) snap() else motionScheme.fastSpatialSpec(),
                label = "docked_icon_scale"
            )
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigateToDestination(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = null,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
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
                    indicatorColor = if (isExpressive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    selectedIconColor = if (isExpressive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
