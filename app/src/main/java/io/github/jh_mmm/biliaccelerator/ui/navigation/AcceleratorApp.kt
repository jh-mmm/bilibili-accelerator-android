package io.github.jh_mmm.biliaccelerator.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.RewriteLogEntry
import io.github.jh_mmm.biliaccelerator.core.StatsSnapshot
import io.github.jh_mmm.biliaccelerator.ui.MainActivity.ActivationState
import io.github.jh_mmm.biliaccelerator.ui.about.AboutScreen
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorBottomBar
import io.github.jh_mmm.biliaccelerator.ui.dashboard.DashboardScreen
import io.github.jh_mmm.biliaccelerator.ui.settings.SettingsScreen
import io.github.jh_mmm.biliaccelerator.ui.theme.UiPreferences
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.resolveUseFloatingBottomBar

@Composable
fun AcceleratorApp(
    state: ActivationState,
    snapshot: StatsSnapshot,
    config: AcceleratorConfig,
    onConfigChange: (AcceleratorConfig) -> Unit,
    uiPreferences: UiPreferences,
    onUiPreferencesChange: (UiPreferences) -> Unit,
    onClearStats: () -> Unit,
    onExportDiagnostic: () -> Unit,
    onRefresh: () -> Unit,
    onLogClick: (RewriteLogEntry) -> Unit,
    uposEntries: List<String>,
    uposValues: List<String>,
    versionName: String,
    versionCode: Long
) {
    var currentDestination by rememberSaveable { mutableStateOf(TopLevelDestination.DASHBOARD) }
    var isInSettingsSubPage by rememberSaveable { mutableStateOf(false) }
    var isFloatingBarVisibleByScroll by remember { mutableStateOf(true) }
    var measuredBottomBarHeightPx by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current
    val reducedMotion = isReducedMotionEnabled()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val useFloating = resolveUseFloatingBottomBar(uiPreferences.style, uiPreferences.bottomBarStyle)

    // Always restore bottom bar visibility when switching top-level tabs or bottom bar mode.
    LaunchedEffect(currentDestination, useFloating, isInSettingsSubPage) {
        isFloatingBarVisibleByScroll = true
    }

    val bottomBarScrollConnection = remember(useFloating) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (useFloating) {
                    if (available.y < -12f) {
                        isFloatingBarVisibleByScroll = false
                    } else if (available.y > 12f) {
                        isFloatingBarVisibleByScroll = true
                    }
                }
                return Offset.Zero
            }
        }
    }

    val measuredBottomBarHeight = with(density) { measuredBottomBarHeightPx.toDp() }
    val fallbackBottomPadding = navBarBottom + if (useFloating) 98.dp else 88.dp
    val bottomContentPadding = if (isInSettingsSubPage && currentDestination == TopLevelDestination.SETTINGS) {
        navBarBottom + 16.dp
    } else if (measuredBottomBarHeight > 0.dp) {
        measuredBottomBarHeight + 12.dp
    } else {
        fallbackBottomPadding
    }

    val showBottomBar = !(currentDestination == TopLevelDestination.SETTINGS && isInSettingsSubPage) &&
        (!useFloating || isFloatingBarVisibleByScroll)

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = currentDestination,
            animationSpec = when {
                reducedMotion -> snap()
                uiPreferences.style == UiStyle.MATERIAL3_EXPRESSIVE -> MaterialTheme.motionScheme.defaultEffectsSpec()
                else -> tween()
            },
            label = "tab_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { destination ->
            when (destination) {
                TopLevelDestination.DASHBOARD -> {
                    DashboardScreen(
                        state = state,
                        snapshot = snapshot,
                        config = config,
                        onRefresh = onRefresh,
                        onExportDiagnostic = onExportDiagnostic,
                        onLogClick = onLogClick,
                        uposEntries = uposEntries,
                        uposValues = uposValues,
                        bottomContentPadding = bottomContentPadding,
                        bottomBarScrollConnection = bottomBarScrollConnection
                    )
                }
                TopLevelDestination.SETTINGS -> {
                    SettingsScreen(
                        config = config,
                        onConfigChange = onConfigChange,
                        uiPreferences = uiPreferences,
                        onUiPreferencesChange = onUiPreferencesChange,
                        onClearStats = onClearStats,
                        onExportDiagnostic = onExportDiagnostic,
                        uposEntries = uposEntries,
                        uposValues = uposValues,
                        bottomContentPadding = bottomContentPadding,
                        bottomBarScrollConnection = bottomBarScrollConnection,
                        onSubPageStateChange = { inSubPage -> isInSettingsSubPage = inSubPage }
                    )
                }
                TopLevelDestination.ABOUT -> {
                    AboutScreen(
                        versionName = versionName,
                        versionCode = versionCode,
                        bottomContentPadding = bottomContentPadding,
                        bottomBarScrollConnection = bottomBarScrollConnection
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showBottomBar,
            enter = if (reducedMotion) {
                fadeIn(snap())
            } else {
                slideInVertically(tween(220)) { it } + fadeIn(tween(180))
            },
            exit = if (reducedMotion) {
                fadeOut(snap())
            } else {
                slideOutVertically(tween(180)) { it } + fadeOut(tween(140))
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            AcceleratorBottomBar(
                destinations = TopLevelDestination.entries,
                currentDestination = currentDestination,
                onNavigateToDestination = { dest ->
                    currentDestination = dest
                    if (dest != TopLevelDestination.SETTINGS) {
                        isInSettingsSubPage = false
                    }
                },
                modifier = Modifier.onSizeChanged { size ->
                    if (size.height > 0) {
                        measuredBottomBarHeightPx = size.height
                    }
                }
            )
        }
    }
}
