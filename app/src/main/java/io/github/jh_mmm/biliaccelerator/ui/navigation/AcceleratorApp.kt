package io.github.jh_mmm.biliaccelerator.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.RewriteLogEntry
import io.github.jh_mmm.biliaccelerator.core.StatsSnapshot
import io.github.jh_mmm.biliaccelerator.ui.MainActivity.ActivationState
import io.github.jh_mmm.biliaccelerator.ui.about.AboutScreen
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorBottomBar
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorNavigationRail
import io.github.jh_mmm.biliaccelerator.ui.dashboard.DashboardScreen
import io.github.jh_mmm.biliaccelerator.ui.settings.SettingsScreen
import io.github.jh_mmm.biliaccelerator.ui.theme.UiPreferences
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.isTouchExplorationEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.resolveUseFloatingBottomBar
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration as MiuixSnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost as MiuixSnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import top.yukonga.miuix.kmp.theme.MiuixTheme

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

    // Hoisted per-tab list states preserve scroll offsets across top-level tab switches
    val dashboardListState = rememberLazyListState()
    val settingsMainListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()

    val snackbarHostState = remember { SnackbarHostState() }
    val miuixSnackbarHostState = remember { MiuixSnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val statsClearedMessage = stringResource(R.string.toast_stats_cleared)
    val diagCopiedMessage = stringResource(R.string.toast_diag_copied)
    val refreshedMessage = stringResource(R.string.snackbar_refreshed)

    fun showSnackbar(message: String) {
        coroutineScope.launch {
            if (uiPreferences.style == UiStyle.MIUIX) {
                miuixSnackbarHostState.newestSnackbarData()?.dismiss()
                miuixSnackbarHostState.showSnackbar(
                    message = message,
                    duration = MiuixSnackbarDuration.Short
                )
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    val density = LocalDensity.current
    val reducedMotion = isReducedMotionEnabled()
    val touchExplorationEnabled = isTouchExplorationEnabled()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val useFloating = resolveUseFloatingBottomBar(uiPreferences.style, uiPreferences.bottomBarStyle)

    val activeListState = when (currentDestination) {
        TopLevelDestination.DASHBOARD -> dashboardListState
        TopLevelDestination.SETTINGS -> settingsMainListState
        TopLevelDestination.ABOUT -> aboutListState
    }
    val canActiveListScroll by remember(activeListState) {
        derivedStateOf { activeListState.canScrollForward || activeListState.canScrollBackward }
    }

    // Keep bottom bar visible when switching tabs, when TalkBack is active, or when content doesn't scroll.
    LaunchedEffect(currentDestination, useFloating, isInSettingsSubPage, touchExplorationEnabled, canActiveListScroll) {
        isFloatingBarVisibleByScroll = true
    }

    val isMiuix = uiPreferences.style == UiStyle.MIUIX
    val rootSurfaceColor = if (isMiuix) {
        MiuixTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surface
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(rootSurfaceColor)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        val bottomBarScrollConnection = remember(isMiuix, useFloating, useNavigationRail, touchExplorationEnabled) {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (!isMiuix && useFloating && !useNavigationRail && !touchExplorationEnabled) {
                        if (consumed.y < -8f) {
                            isFloatingBarVisibleByScroll = false
                        } else if (consumed.y > 8f) {
                            isFloatingBarVisibleByScroll = true
                        }
                    }
                    return Offset.Zero
                }
            }
        }

        val measuredBottomBarHeight = with(density) { measuredBottomBarHeightPx.toDp() }
        val fallbackBottomPadding = navBarBottom + if (useFloating) 98.dp else 88.dp
        val isShowingBottomBarSlot = !useNavigationRail &&
            !(currentDestination == TopLevelDestination.SETTINGS && isInSettingsSubPage)
        val materialBottomContentPadding = if (!isShowingBottomBarSlot) {
            navBarBottom + 16.dp
        } else if (measuredBottomBarHeight > 0.dp) {
            measuredBottomBarHeight + 12.dp
        } else {
            fallbackBottomPadding
        }

        val showBottomBar = isShowingBottomBarSlot &&
            (isMiuix || !useFloating || touchExplorationEnabled || !canActiveListScroll || isFloatingBarVisibleByScroll)

        val snackbarBottomPadding = if (showBottomBar) {
            materialBottomContentPadding
        } else {
            navBarBottom + 16.dp
        }

        val activeBottomScrollConnection = if (isMiuix || useNavigationRail) null else bottomBarScrollConnection

        val tabContent: @Composable (Dp) -> Unit = { resolvedBottomContentPadding ->
            Crossfade(
                targetState = currentDestination,
                animationSpec = if (reducedMotion) snap() else tween(),
                label = "tab_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { destination ->
                when (destination) {
                    TopLevelDestination.DASHBOARD -> {
                        DashboardScreen(
                            state = state,
                            snapshot = snapshot,
                            config = config,
                            listState = dashboardListState,
                            onRefresh = {
                                onRefresh()
                            },
                            onManualRefreshFeedback = {
                                showSnackbar(refreshedMessage)
                            },
                            onExportDiagnostic = onExportDiagnostic,
                            onLogClick = onLogClick,
                            uposEntries = uposEntries,
                            uposValues = uposValues,
                            bottomContentPadding = resolvedBottomContentPadding,
                            bottomBarScrollConnection = activeBottomScrollConnection
                        )
                    }
                    TopLevelDestination.SETTINGS -> {
                        SettingsScreen(
                            config = config,
                            onConfigChange = onConfigChange,
                            uiPreferences = uiPreferences,
                            onUiPreferencesChange = onUiPreferencesChange,
                            mainListState = settingsMainListState,
                            onClearStats = {
                                onClearStats()
                                showSnackbar(statsClearedMessage)
                            },
                            onExportDiagnostic = {
                                onExportDiagnostic()
                                showSnackbar(diagCopiedMessage)
                            },
                            uposEntries = uposEntries,
                            uposValues = uposValues,
                            bottomContentPadding = resolvedBottomContentPadding,
                            bottomBarScrollConnection = activeBottomScrollConnection,
                            onSubPageStateChange = { inSubPage -> isInSettingsSubPage = inSubPage }
                        )
                    }
                    TopLevelDestination.ABOUT -> {
                        AboutScreen(
                            versionName = versionName,
                            versionCode = versionCode,
                            listState = aboutListState,
                            bottomContentPadding = resolvedBottomContentPadding,
                            bottomBarScrollConnection = activeBottomScrollConnection
                        )
                    }
                }
            }
        }

        val animatedBottomBar: @Composable () -> Unit = {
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
                }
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
                    modifier = if (isMiuix) {
                        Modifier
                    } else {
                        Modifier.onSizeChanged { size ->
                            if (size.height > 0) {
                                measuredBottomBarHeightPx = size.height
                            }
                        }
                    }
                )
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                AcceleratorNavigationRail(
                    destinations = TopLevelDestination.entries,
                    currentDestination = currentDestination,
                    onNavigateToDestination = { dest ->
                        currentDestination = dest
                        if (dest != TopLevelDestination.SETTINGS) {
                            isInSettingsSubPage = false
                        }
                    },
                    modifier = Modifier.fillMaxHeight()
                )
            }

            if (isMiuix) {
                MiuixScaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = MiuixTheme.colorScheme.surface,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        MiuixSnackbarHost(
                            state = miuixSnackbarHostState,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = if (isShowingBottomBarSlot) 8.dp else navBarBottom + 16.dp)
                        )
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            animatedBottomBar()
                        }
                    }
                ) { scaffoldPadding ->
                    val miuixBottomContentPadding = if (isShowingBottomBarSlot) {
                        scaffoldPadding.calculateBottomPadding() + 12.dp
                    } else {
                        navBarBottom + 16.dp
                    }
                    tabContent(miuixBottomContentPadding)
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    tabContent(materialBottomContentPadding)

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp)
                            .padding(bottom = snackbarBottomPadding)
                    )

                    if (!useNavigationRail) {
                        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                            animatedBottomBar()
                        }
                    }
                }
            }
        }
    }
}
