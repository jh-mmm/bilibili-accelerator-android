package io.github.jh_mmm.biliaccelerator.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.RewriteLogEntry
import io.github.jh_mmm.biliaccelerator.core.StatsSnapshot
import io.github.jh_mmm.biliaccelerator.ui.MainActivity.ActivationState
import io.github.jh_mmm.biliaccelerator.ui.about.AboutScreen
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorBottomBar
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorNavigationRail
import io.github.jh_mmm.biliaccelerator.ui.components.frostedBackdropSource
import io.github.jh_mmm.biliaccelerator.ui.components.rememberFrostedBackdropState
import io.github.jh_mmm.biliaccelerator.ui.dashboard.DashboardScreen
import io.github.jh_mmm.biliaccelerator.ui.settings.SettingsScreen
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalHorizontalContentMargin
import io.github.jh_mmm.biliaccelerator.ui.theme.UiPreferences
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.resolveAdaptiveHorizontalMargin
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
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

    // Hoisted per-tab list states preserve scroll offsets across top-level tab switches
    val dashboardListState = rememberLazyListState()
    val settingsMainListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()

    val miuixSnackbarHostState = remember { MiuixSnackbarHostState() }
    val backdropState = rememberFrostedBackdropState()
    val coroutineScope = rememberCoroutineScope()
    val statsClearedMessage = stringResource(R.string.toast_stats_cleared)
    val diagCopiedMessage = stringResource(R.string.toast_diag_copied)
    val refreshedMessage = stringResource(R.string.snackbar_refreshed)

    fun showSnackbar(message: String) {
        coroutineScope.launch {
            miuixSnackbarHostState.newestSnackbarData()?.dismiss()
            miuixSnackbarHostState.showSnackbar(
                message = message,
                duration = MiuixSnackbarDuration.Short
            )
        }
    }

    val reducedMotion = isReducedMotionEnabled()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
    ) {
        val useNavigationRail = maxWidth >= 600.dp
        val adaptiveHorizontalMargin = resolveAdaptiveHorizontalMargin(maxWidth)
        val isShowingBottomBarSlot = !useNavigationRail &&
            !(currentDestination == TopLevelDestination.SETTINGS && isInSettingsSubPage)

        CompositionLocalProvider(LocalHorizontalContentMargin provides adaptiveHorizontalMargin) {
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
                                .padding(horizontal = adaptiveHorizontalMargin)
                                .padding(bottom = if (isShowingBottomBarSlot) 0.dp else navBarBottom + 12.dp)
                        )
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            AnimatedVisibility(
                                visible = isShowingBottomBarSlot,
                                enter = if (reducedMotion) {
                                    fadeIn(snap())
                                } else {
                                    slideInVertically(folmeSpring(0.9f, 0.35f)) { it } +
                                        fadeIn(folmeSpring(1f, 0.25f))
                                },
                                exit = if (reducedMotion) {
                                    fadeOut(snap())
                                } else {
                                    slideOutVertically(folmeSpring(0.9f, 0.3f)) { it } +
                                        fadeOut(folmeSpring(1f, 0.2f))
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
                                    backdropState = backdropState
                                )
                            }
                        }
                    }
                ) { scaffoldPadding ->
                    val bottomContentPadding = if (isShowingBottomBarSlot) {
                        scaffoldPadding.calculateBottomPadding() + 12.dp
                    } else {
                        navBarBottom + 16.dp
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .frostedBackdropSource(backdropState)
                    ) {
                        Crossfade(
                            targetState = currentDestination,
                            animationSpec = if (reducedMotion) snap() else folmeSpring(1f, 0.25f),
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
                                        onRefresh = onRefresh,
                                        onManualRefreshFeedback = {
                                            showSnackbar(refreshedMessage)
                                        },
                                        onExportDiagnostic = onExportDiagnostic,
                                        onLogClick = onLogClick,
                                        uposEntries = uposEntries,
                                        uposValues = uposValues,
                                        bottomContentPadding = bottomContentPadding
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
                                        bottomContentPadding = bottomContentPadding,
                                        onSubPageStateChange = { inSubPage -> isInSettingsSubPage = inSubPage }
                                    )
                                }
                                TopLevelDestination.ABOUT -> {
                                    AboutScreen(
                                        versionName = versionName,
                                        versionCode = versionCode,
                                        listState = aboutListState,
                                        bottomContentPadding = bottomContentPadding
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
