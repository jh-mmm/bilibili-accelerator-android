package io.github.jh_mmm.biliaccelerator.ui.settings

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.BiliAcceleratorCore
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorIconButton
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorPage
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceActionItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceDropdownItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupCard
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupTitle
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceInlineDropdownItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSliderItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSpinnerItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSpinnerOption
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSwitchItem
import io.github.jh_mmm.biliaccelerator.ui.components.acceleratorOverScrollVertical
import io.github.jh_mmm.biliaccelerator.ui.theme.UiPreferences
import io.github.jh_mmm.biliaccelerator.ui.theme.UiThemeMode
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.CancellationException
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.extra.SuperRadioButton
import top.yukonga.miuix.kmp.extra.WindowDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.miuixShape
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField

private val MaxSettingsContentWidth = 840.dp

enum class SettingsSubPage {
    MAIN,
    MCDN,
    BTR
}

@Composable
fun SettingsScreen(
    config: AcceleratorConfig,
    onConfigChange: (AcceleratorConfig) -> Unit,
    uiPreferences: UiPreferences,
    onUiPreferencesChange: (UiPreferences) -> Unit,
    onClearStats: () -> Unit,
    onExportDiagnostic: () -> Unit,
    uposEntries: List<String>,
    uposValues: List<String>,
    mainListState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 80.dp,
    onSubPageStateChange: (Boolean) -> Unit = {}
) {
    var currentSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var lastDrillDownSource by remember { mutableStateOf<SettingsSubPage?>(null) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    val mcdnRowFocusRequester = remember { FocusRequester() }
    val btrRowFocusRequester = remember { FocusRequester() }
    val reducedMotion = isReducedMotionEnabled()

    var showProxyHostDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomCdnDialog by rememberSaveable { mutableStateOf(false) }
    var showConfirmClearDialog by rememberSaveable { mutableStateOf(false) }

    val requiresModuleEnabledSummary = stringResource(R.string.summary_requires_module_enabled)
    val stateEnabledText = stringResource(R.string.state_enabled)
    val stateStoppedText = stringResource(R.string.state_stopped)

    LaunchedEffect(currentSubPage) {
        onSubPageStateChange(currentSubPage != SettingsSubPage.MAIN)
        if (currentSubPage == SettingsSubPage.MAIN && lastDrillDownSource != null) {
            val targetRequester = when (lastDrillDownSource) {
                SettingsSubPage.MCDN -> mcdnRowFocusRequester
                SettingsSubPage.BTR -> btrRowFocusRequester
                else -> null
            }
            lastDrillDownSource = null
            runCatching { targetRequester?.requestFocus() }
        }
    }

    // Native Predictive Back gesture for drill-down sub-pages (Android 13+/14+)
    PredictiveBackHandler(enabled = currentSubPage != SettingsSubPage.MAIN) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                predictiveBackProgress = backEvent.progress
            }
            predictiveBackProgress = 0f
            currentSubPage = SettingsSubPage.MAIN
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    // Dialog: Select MCDN Proxy Host
    ProxyHostDialog(
        show = showProxyHostDialog,
        currentHost = config.proxyHost,
        onSelect = { newHost ->
            onConfigChange(config.copy(proxyHost = newHost))
            showProxyHostDialog = false
        },
        onDismiss = { showProxyHostDialog = false }
    )

    // Dialog: Custom CDN Pool
    CustomCdnPoolDialog(
        show = showCustomCdnDialog,
        customPool = config.customCdnPool,
        proxyHost = config.proxyHost,
        onSave = { newPool ->
            onConfigChange(config.copy(customCdnPool = newPool))
            showCustomCdnDialog = false
        },
        onDismiss = { showCustomCdnDialog = false }
    )

    // Dialog: Confirm Clear Stats
    WindowDialog(
        show = showConfirmClearDialog,
        title = stringResource(R.string.dialog_clear_title),
        summary = stringResource(R.string.dialog_clear_message),
        onDismissRequest = { showConfirmClearDialog = false }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiuixTextButton(
                text = stringResource(R.string.dialog_cancel),
                onClick = { showConfirmClearDialog = false },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            )
            MiuixTextButton(
                text = stringResource(R.string.dialog_confirm),
                onClick = {
                    onClearStats()
                    showConfirmClearDialog = false
                },
                colors = MiuixButtonDefaults.textButtonColors(
                    color = MiuixTheme.colorScheme.error,
                    textColor = MiuixTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            )
        }
    }

    AnimatedContent(
        targetState = currentSubPage,
        transitionSpec = {
            if (reducedMotion) {
                ContentTransform(
                    targetContentEnter = fadeIn(snap()),
                    initialContentExit = fadeOut(snap())
                )
            } else {
                val isDrillDown = targetState != SettingsSubPage.MAIN
                if (isDrillDown) {
                    slideInHorizontally(folmeSpring(0.9f, 0.35f)) { it } togetherWith
                        (slideOutHorizontally(folmeSpring(0.9f, 0.35f)) { -it / 4 } +
                            fadeOut(folmeSpring(1f, 0.25f), targetAlpha = 0.72f))
                } else {
                    (slideInHorizontally(folmeSpring(0.9f, 0.32f)) { -it / 4 } +
                        fadeIn(folmeSpring(1f, 0.25f), initialAlpha = 0.72f)) togetherWith
                        slideOutHorizontally(folmeSpring(0.9f, 0.32f)) { it }
                }
            }
        },
        label = "settings_subpage_drilldown"
    ) { subPage ->
        val predictiveModifier = if (subPage != SettingsSubPage.MAIN && !reducedMotion && predictiveBackProgress > 0f) {
            Modifier.graphicsLayer {
                translationX = size.width * 0.14f * predictiveBackProgress
                val scale = 1f - 0.04f * predictiveBackProgress
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.12f * predictiveBackProgress
            }
        } else {
            Modifier
        }

        Box(modifier = Modifier.fillMaxSize().then(predictiveModifier)) {
            when (subPage) {
                SettingsSubPage.MAIN -> {
                    AcceleratorPage(title = stringResource(R.string.title_settings)) { pagePadding, pageScroll ->
                        LazyColumn(
                            state = mainListState,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .acceleratorOverScrollVertical()
                                .nestedScroll(pageScroll.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = pagePadding.calculateTopPadding() + 4.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.Top
                        ) {
                            // Group 1: 核心路由与拦截策略
                            item(key = "header-core") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_core_routing),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-core") {
                                PreferenceGroupCard(
                                    modifier = Modifier
                                        .widthIn(max = MaxSettingsContentWidth)
                                        .padding(bottom = 12.dp)
                                ) {
                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_module_enabled),
                                        summary = stringResource(R.string.summary_module_enabled),
                                        checked = config.enabled,
                                        onCheckedChange = { onConfigChange(config.copy(enabled = it)) }
                                    )

                                    val uposShortEntries = remember(uposEntries) {
                                        uposEntries.map { it.substringBefore(" - ").trim() }
                                    }
                                    val selectedUposIndex = uposValues.indexOf(config.targetHost).coerceAtLeast(0)
                                    val isAutoVodMode = BiliAcceleratorCore.normalizeSelectionMode(config.selectionMode) == "auto"

                                    PreferenceInlineDropdownItem(
                                        title = stringResource(R.string.label_target_host),
                                        items = uposShortEntries,
                                        selectedIndex = selectedUposIndex,
                                        onSelectedIndexChange = { index ->
                                            if (index in uposValues.indices) {
                                                onConfigChange(config.copy(targetHost = uposValues[index]))
                                            }
                                        },
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            config.enableBtr -> stringResource(R.string.summary_upos_btr_format, config.targetHost)
                                            isAutoVodMode -> stringResource(R.string.summary_upos_auto_format, config.targetHost)
                                            else -> config.targetHost
                                        },
                                        enabled = config.enabled
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_auto_vod),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            config.enableBtr -> stringResource(R.string.summary_auto_vod_disabled_btr)
                                            else -> stringResource(R.string.summary_auto_vod)
                                        },
                                        checked = isAutoVodMode,
                                        onCheckedChange = { checked ->
                                            onConfigChange(
                                                config.copy(
                                                    selectionMode = if (checked) "auto" else "manual"
                                                )
                                            )
                                        },
                                        enabled = config.enabled && !config.enableBtr
                                    )

                                    if (!config.enableBtr) {
                                        PreferenceSwitchItem(
                                            title = stringResource(R.string.label_stall_recovery),
                                            summary = when {
                                                !config.enabled -> requiresModuleEnabledSummary
                                                !isAutoVodMode -> stringResource(R.string.summary_stall_recovery_disabled_manual)
                                                else -> stringResource(R.string.summary_stall_recovery)
                                            },
                                            checked = config.stallRecovery,
                                            onCheckedChange = { onConfigChange(config.copy(stallRecovery = it)) },
                                            enabled = config.enabled && isAutoVodMode
                                        )

                                        PreferenceActionItem(
                                            title = stringResource(R.string.label_custom_cdn_pool),
                                            summary = when {
                                                !config.enabled -> requiresModuleEnabledSummary
                                                config.customCdnPool.isEmpty() -> stringResource(R.string.summary_custom_cdn_empty)
                                                else -> stringResource(R.string.summary_custom_cdn_count_format, config.customCdnPool.size)
                                            },
                                            onClick = { showCustomCdnDialog = true },
                                            enabled = config.enabled
                                        )
                                    }

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_force_upos),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr && isAutoVodMode -> stringResource(R.string.summary_force_upos_disabled_auto)
                                            else -> stringResource(R.string.summary_force_upos)
                                        },
                                        checked = config.forceUpos,
                                        onCheckedChange = { onConfigChange(config.copy(forceUpos = it)) },
                                        enabled = config.enabled && (config.enableBtr || !isAutoVodMode)
                                    )
                                }
                            }

                            // Group 2: PCDN 与流媒体优化
                            item(key = "header-network") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_pcdn_network),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-network") {
                                PreferenceGroupCard(
                                    modifier = Modifier
                                        .widthIn(max = MaxSettingsContentWidth)
                                        .padding(bottom = 12.dp)
                                ) {
                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_enable_pcdn_block),
                                        summary = if (config.enabled) {
                                            stringResource(R.string.summary_enable_pcdn_block)
                                        } else {
                                            requiresModuleEnabledSummary
                                        },
                                        checked = config.blockPcdn,
                                        onCheckedChange = { onConfigChange(config.copy(blockPcdn = it)) },
                                        enabled = config.enabled
                                    )

                                    // 1. MCDN 合并选项 -> 二级页面
                                    val currentProxyLabel = when (config.proxyHost) {
                                        "proxy-tf-all-ws.bilivideo.com" -> stringResource(R.string.proxy_short_ws)
                                        "proxy-tf-all-tx.bilivideo.com" -> stringResource(R.string.proxy_short_tx)
                                        "proxy-tf-all-hw.bilivideo.com" -> stringResource(R.string.proxy_short_hw)
                                        else -> config.proxyHost.substringBefore('.').removePrefix("proxy-")
                                    }
                                    val normalizedStrategy = BiliAcceleratorCore.normalizeMcdnStrategy(config.mcdnStrategy)
                                    val currentMcdnStrategyLabel = when (normalizedStrategy) {
                                        "proxy-all" -> stringResource(R.string.mcdn_strategy_all_short)
                                        "proxy-v1" -> stringResource(R.string.mcdn_strategy_v1_short)
                                        else -> normalizedStrategy
                                    }
                                    val mcdnSummary = when {
                                        !config.enabled -> requiresModuleEnabledSummary
                                        !config.proxyMcdn -> stringResource(R.string.summary_mcdn_stopped)
                                        else -> "$currentProxyLabel · $currentMcdnStrategyLabel"
                                    }

                                    PreferenceDropdownItem(
                                        title = stringResource(R.string.label_mcdn_settings),
                                        summary = mcdnSummary,
                                        selectedValue = if (config.proxyMcdn) stateEnabledText else stateStoppedText,
                                        onClick = {
                                            lastDrillDownSource = SettingsSubPage.MCDN
                                            currentSubPage = SettingsSubPage.MCDN
                                        },
                                        enabled = config.enabled,
                                        modifier = Modifier.focusRequester(mcdnRowFocusRequester)
                                    )

                                    // 2. BTR 合并选项 -> 二级页面
                                    val btrThreadDesc = if (config.btrAutoConcurrency) {
                                        stringResource(R.string.btr_auto_thread_short)
                                    } else {
                                        stringResource(R.string.btr_thread_value_format, config.btrConcurrency)
                                    }
                                    val btrChunkDesc = if (config.btrAutoChunkSize) {
                                        stringResource(R.string.btr_auto_chunk_short_format, config.btrChunkSizeKb)
                                    } else {
                                        stringResource(R.string.btr_chunk_value_format, config.btrChunkSizeKb)
                                    }
                                    val scenarioTags = (if (config.enableEpisodeAcceleration) stringResource(R.string.btr_scenario_episode_tag) else "") +
                                        (if (config.enableLiveAcceleration) stringResource(R.string.btr_scenario_live_tag) else "")
                                    val btrPoolShort = stringResource(R.string.btr_pool_short_format, config.btrCdnPoolSize)
                                    val btrSummary = when {
                                        !config.enabled -> requiresModuleEnabledSummary
                                        !config.enableBtr -> stringResource(R.string.summary_btr_stopped)
                                        else -> "$btrThreadDesc · $btrChunkDesc · $btrPoolShort$scenarioTags"
                                    }

                                    PreferenceDropdownItem(
                                        title = stringResource(R.string.label_btr_settings),
                                        summary = btrSummary,
                                        selectedValue = if (config.enableBtr) stateEnabledText else stateStoppedText,
                                        onClick = {
                                            lastDrillDownSource = SettingsSubPage.BTR
                                            currentSubPage = SettingsSubPage.BTR
                                        },
                                        enabled = config.enabled,
                                        modifier = Modifier.focusRequester(btrRowFocusRequester)
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_rewrite_akamai),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            config.enableBtr -> stringResource(R.string.summary_rewrite_akamai_enabled)
                                            else -> stringResource(R.string.summary_rewrite_akamai_disabled)
                                        },
                                        checked = config.rewriteAkamai,
                                        onCheckedChange = { onConfigChange(config.copy(rewriteAkamai = it)) },
                                        enabled = config.enabled && config.enableBtr
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_port_heuristic),
                                        summary = if (config.enabled) {
                                            stringResource(R.string.summary_port_heuristic)
                                        } else {
                                            requiresModuleEnabledSummary
                                        },
                                        checked = config.portHeuristic,
                                        onCheckedChange = { onConfigChange(config.copy(portHeuristic = it)) },
                                        enabled = config.enabled
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_enable_moss),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.blockPcdn -> stringResource(R.string.summary_enable_moss_disabled_pcdn)
                                            else -> stringResource(R.string.summary_enable_moss)
                                        },
                                        checked = config.enableMossHook,
                                        onCheckedChange = { onConfigChange(config.copy(enableMossHook = it)) },
                                        enabled = config.enabled && config.blockPcdn
                                    )
                                }
                            }

                            // Group 3: 数据统计与诊断
                            item(key = "header-diag") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_data_diag),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-diag") {
                                PreferenceGroupCard(
                                    modifier = Modifier
                                        .widthIn(max = MaxSettingsContentWidth)
                                        .padding(bottom = 12.dp)
                                ) {
                                    PreferenceActionItem(
                                        title = stringResource(R.string.btn_export_diag),
                                        summary = stringResource(R.string.summary_export_diag),
                                        onClick = onExportDiagnostic
                                    )

                                    PreferenceActionItem(
                                        title = stringResource(R.string.btn_clear_stats),
                                        summary = stringResource(R.string.summary_clear_stats),
                                        tintColor = MiuixTheme.colorScheme.error,
                                        onClick = { showConfirmClearDialog = true }
                                    )
                                }
                            }

                            // Group 4: 界面与外观
                            item(key = "header-ui") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_ui_appearance),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-ui") {
                                PreferenceGroupCard(
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                ) {
                                    val themeModes = UiThemeMode.entries
                                    val themeModeLabels = themeModes.map { stringResource(it.labelRes) }
                                    PreferenceInlineDropdownItem(
                                        title = stringResource(R.string.label_theme_mode),
                                        items = themeModeLabels,
                                        selectedIndex = themeModes.indexOf(uiPreferences.themeMode).coerceAtLeast(0),
                                        onSelectedIndexChange = { index ->
                                            onUiPreferencesChange(uiPreferences.copy(themeMode = themeModes[index]))
                                        },
                                        summary = stringResource(R.string.summary_theme_mode)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.MCDN -> {
                    AcceleratorPage(
                        title = stringResource(R.string.label_mcdn_settings),
                        navigationIcon = {
                            AcceleratorIconButton(
                                onClick = { currentSubPage = SettingsSubPage.MAIN },
                                modifier = Modifier.padding(start = 18.dp)
                            ) {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Regular.Back,
                                    contentDescription = stringResource(R.string.action_back_to_settings),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }
                    ) { pagePadding, pageScroll ->
                        val requiresMcdnProxySummary = stringResource(R.string.summary_requires_mcdn_proxy)
                        LazyColumn(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .acceleratorOverScrollVertical()
                                .nestedScroll(pageScroll.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = pagePadding.calculateTopPadding() + 4.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.Top
                        ) {
                            item(key = "header-mcdn-relay") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_mcdn_relay),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-mcdn-relay") {
                                PreferenceGroupCard(
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                ) {
                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_enable_mcdn_proxy),
                                        summary = if (config.enabled) {
                                            stringResource(R.string.summary_enable_mcdn_proxy)
                                        } else {
                                            requiresModuleEnabledSummary
                                        },
                                        checked = config.proxyMcdn,
                                        onCheckedChange = { onConfigChange(config.copy(proxyMcdn = it)) },
                                        enabled = config.enabled
                                    )

                                    val currentProxyLabel = when (config.proxyHost) {
                                        "proxy-tf-all-ws.bilivideo.com" -> stringResource(R.string.proxy_short_ws)
                                        "proxy-tf-all-tx.bilivideo.com" -> stringResource(R.string.proxy_short_tx)
                                        "proxy-tf-all-hw.bilivideo.com" -> stringResource(R.string.proxy_short_hw)
                                        else -> config.proxyHost.substringBefore('.').removePrefix("proxy-")
                                    }

                                    PreferenceDropdownItem(
                                        title = stringResource(R.string.label_proxy_host),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.proxyMcdn -> requiresMcdnProxySummary
                                            else -> stringResource(R.string.summary_proxy_host_format, config.proxyHost)
                                        },
                                        selectedValue = currentProxyLabel,
                                        onClick = { showProxyHostDialog = true },
                                        enabled = config.enabled && config.proxyMcdn
                                    )

                                    val normalizedStrategy = BiliAcceleratorCore.normalizeMcdnStrategy(config.mcdnStrategy)
                                    val strategyKeys = remember { listOf("proxy-all", "proxy-v1") }
                                    val strategyOptions = listOf(
                                        PreferenceSpinnerOption(
                                            title = stringResource(R.string.mcdn_strategy_all_title),
                                            summary = stringResource(R.string.mcdn_strategy_all_desc)
                                        ),
                                        PreferenceSpinnerOption(
                                            title = stringResource(R.string.mcdn_strategy_v1_title),
                                            summary = stringResource(R.string.mcdn_strategy_v1_desc)
                                        )
                                    )
                                    val selectedStrategyIndex = strategyKeys
                                        .indexOfFirst { it.equals(normalizedStrategy, ignoreCase = true) }
                                        .coerceAtLeast(0)
                                    val currentMcdnStrategyFull = when (normalizedStrategy) {
                                        "proxy-all" -> stringResource(R.string.mcdn_strategy_all_full)
                                        "proxy-v1" -> stringResource(R.string.mcdn_strategy_v1_full)
                                        else -> normalizedStrategy
                                    }

                                    PreferenceSpinnerItem(
                                        title = stringResource(R.string.label_mcdn_strategy),
                                        options = strategyOptions,
                                        selectedIndex = selectedStrategyIndex,
                                        onSelectedIndexChange = { index ->
                                            if (index in strategyKeys.indices) {
                                                onConfigChange(config.copy(mcdnStrategy = strategyKeys[index]))
                                            }
                                        },
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.proxyMcdn -> requiresMcdnProxySummary
                                            else -> stringResource(R.string.summary_mcdn_strategy_format, currentMcdnStrategyFull)
                                        },
                                        enabled = config.enabled && config.proxyMcdn
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.BTR -> {
                    AcceleratorPage(
                        title = stringResource(R.string.label_btr_settings),
                        navigationIcon = {
                            AcceleratorIconButton(
                                onClick = { currentSubPage = SettingsSubPage.MAIN },
                                modifier = Modifier.padding(start = 18.dp)
                            ) {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Regular.Back,
                                    contentDescription = stringResource(R.string.action_back_to_settings),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }
                    ) { pagePadding, pageScroll ->
                        val requiresBtrSummary = stringResource(R.string.summary_requires_btr_enabled)
                        val btrSubEnabled = config.enabled && config.enableBtr
                        LazyColumn(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .acceleratorOverScrollVertical()
                                .nestedScroll(pageScroll.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = pagePadding.calculateTopPadding() + 4.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.Top
                        ) {
                            item(key = "header-btr-main") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_btr_main),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-btr-main") {
                                PreferenceGroupCard(
                                    modifier = Modifier
                                        .widthIn(max = MaxSettingsContentWidth)
                                        .padding(bottom = 12.dp)
                                ) {
                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_btr_enable),
                                        summary = if (config.enabled) {
                                            stringResource(R.string.summary_btr_enable)
                                        } else {
                                            requiresModuleEnabledSummary
                                        },
                                        checked = config.enableBtr,
                                        onCheckedChange = { onConfigChange(config.copy(enableBtr = it)) },
                                        enabled = config.enabled
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_btr_auto_concurrency),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr -> requiresBtrSummary
                                            else -> stringResource(R.string.summary_btr_auto_concurrency)
                                        },
                                        checked = config.btrAutoConcurrency,
                                        onCheckedChange = { onConfigChange(config.copy(btrAutoConcurrency = it)) },
                                        enabled = btrSubEnabled
                                    )

                                    var sliderConcurrency by remember(config.btrConcurrency) {
                                        mutableIntStateOf(config.btrConcurrency.coerceIn(2, 16))
                                    }
                                    val concurrencyDesc = stringResource(R.string.btr_thread_value_format, sliderConcurrency)
                                    val concurrencySummary = when {
                                        !config.enabled -> requiresModuleEnabledSummary
                                        !config.enableBtr -> requiresBtrSummary
                                        config.btrAutoConcurrency -> stringResource(
                                            R.string.btr_concurrency_auto_summary_format,
                                            concurrencyDesc
                                        )
                                        else -> stringResource(
                                            R.string.btr_concurrency_fixed_summary_format,
                                            concurrencyDesc
                                        )
                                    }

                                    PreferenceSliderItem(
                                        title = stringResource(R.string.label_btr_concurrency),
                                        summary = concurrencySummary,
                                        value = sliderConcurrency.toFloat(),
                                        onValueChange = { newVal ->
                                            sliderConcurrency = newVal.roundToInt().coerceIn(2, 16)
                                        },
                                        onValueChangeFinished = {
                                            if (sliderConcurrency != config.btrConcurrency) {
                                                onConfigChange(config.copy(btrConcurrency = sliderConcurrency))
                                            }
                                        },
                                        valueRange = 2f..16f,
                                        steps = 13,
                                        showKeyPoints = true,
                                        keyPoints = listOf(2f, 4f, 6f, 8f, 12f, 16f),
                                        valueLabel = concurrencyDesc,
                                        enabled = btrSubEnabled
                                    )

                                    var sliderPoolSize by remember(config.btrCdnPoolSize) {
                                        mutableIntStateOf(config.btrCdnPoolSize.coerceIn(1, 32))
                                    }
                                    val poolSummary = when {
                                        !config.enabled -> requiresModuleEnabledSummary
                                        !config.enableBtr -> requiresBtrSummary
                                        sliderPoolSize == 1 -> stringResource(R.string.btr_pool_desc_1)
                                        sliderPoolSize in 2..3 -> stringResource(R.string.btr_pool_desc_low_format, sliderPoolSize)
                                        sliderPoolSize in 4..6 -> stringResource(R.string.btr_pool_desc_mid_format, sliderPoolSize)
                                        sliderPoolSize == 8 -> stringResource(R.string.btr_pool_desc_8)
                                        sliderPoolSize in 9..12 -> stringResource(R.string.btr_pool_desc_high_format, sliderPoolSize)
                                        else -> stringResource(R.string.btr_pool_desc_max_format, sliderPoolSize)
                                    }

                                    PreferenceSliderItem(
                                        title = stringResource(R.string.label_btr_cdn_pool),
                                        summary = poolSummary,
                                        value = sliderPoolSize.toFloat(),
                                        onValueChange = { newVal ->
                                            sliderPoolSize = newVal.roundToInt().coerceIn(1, 32)
                                        },
                                        onValueChangeFinished = {
                                            if (sliderPoolSize != config.btrCdnPoolSize) {
                                                onConfigChange(config.copy(btrCdnPoolSize = sliderPoolSize))
                                            }
                                        },
                                        valueRange = 1f..32f,
                                        steps = 30,
                                        showKeyPoints = true,
                                        keyPoints = listOf(1f, 4f, 8f, 12f, 16f, 24f, 32f),
                                        valueLabel = stringResource(R.string.btr_pool_value_format, sliderPoolSize),
                                        enabled = btrSubEnabled
                                    )

                                    PreferenceActionItem(
                                        title = stringResource(R.string.label_custom_cdn_pool),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            config.customCdnPool.isEmpty() -> stringResource(R.string.summary_custom_cdn_empty)
                                            else -> stringResource(R.string.summary_custom_cdn_count_format, config.customCdnPool.size)
                                        },
                                        onClick = { showCustomCdnDialog = true },
                                        enabled = config.enabled
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_btr_auto_chunk),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr -> requiresBtrSummary
                                            else -> stringResource(R.string.summary_btr_auto_chunk)
                                        },
                                        checked = config.btrAutoChunkSize,
                                        onCheckedChange = { onConfigChange(config.copy(btrAutoChunkSize = it)) },
                                        enabled = btrSubEnabled
                                    )

                                    val chunkOptions = listOf(256, 512, 1024, 2048)
                                    var sliderChunkIdx by remember(config.btrChunkSizeKb) {
                                        mutableIntStateOf(chunkOptions.indexOf(config.btrChunkSizeKb).let { if (it >= 0) it else 1 })
                                    }
                                    val displayChunkSizeKb = chunkOptions[sliderChunkIdx.coerceIn(0, chunkOptions.lastIndex)]
                                    val chunkValueLabel = stringResource(R.string.btr_chunk_value_format, displayChunkSizeKb)
                                    val chunkSizeDesc = when (displayChunkSizeKb) {
                                        512 -> stringResource(R.string.btr_chunk_recommended_512)
                                        else -> chunkValueLabel
                                    }
                                    val chunkSizeSummary = when {
                                        !config.enabled -> requiresModuleEnabledSummary
                                        !config.enableBtr -> requiresBtrSummary
                                        config.btrAutoChunkSize -> stringResource(
                                            R.string.btr_chunk_auto_summary_format,
                                            chunkSizeDesc
                                        )
                                        else -> stringResource(
                                            R.string.btr_chunk_fixed_summary_format,
                                            chunkSizeDesc
                                        )
                                    }

                                    PreferenceSliderItem(
                                        title = stringResource(R.string.label_btr_chunk_size),
                                        summary = chunkSizeSummary,
                                        value = sliderChunkIdx.toFloat(),
                                        onValueChange = { newIdx ->
                                            sliderChunkIdx = newIdx.roundToInt().coerceIn(0, chunkOptions.lastIndex)
                                        },
                                        onValueChangeFinished = {
                                            val committedChunkSize = chunkOptions[sliderChunkIdx.coerceIn(0, chunkOptions.lastIndex)]
                                            if (committedChunkSize != config.btrChunkSizeKb) {
                                                onConfigChange(config.copy(btrChunkSizeKb = committedChunkSize))
                                            }
                                        },
                                        valueRange = 0f..3f,
                                        steps = 2,
                                        showKeyPoints = true,
                                        keyPoints = listOf(0f, 1f, 2f, 3f),
                                        valueLabel = chunkValueLabel,
                                        enabled = btrSubEnabled
                                    )
                                }
                            }

                            item(key = "header-btr-scenarios") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_btr_scenarios),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }

                            item(key = "card-btr-scenarios") {
                                PreferenceGroupCard(
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                ) {
                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_btr_episode),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr -> requiresBtrSummary
                                            else -> stringResource(R.string.summary_btr_episode)
                                        },
                                        checked = config.enableEpisodeAcceleration,
                                        onCheckedChange = { onConfigChange(config.copy(enableEpisodeAcceleration = it)) },
                                        enabled = btrSubEnabled
                                    )

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_btr_live),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr -> requiresBtrSummary
                                            else -> stringResource(R.string.summary_btr_live)
                                        },
                                        checked = config.enableLiveAcceleration,
                                        onCheckedChange = { onConfigChange(config.copy(enableLiveAcceleration = it)) },
                                        enabled = btrSubEnabled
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

@Composable
private fun CustomCdnPoolDialog(
    show: Boolean,
    customPool: List<String>,
    proxyHost: String,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var textValue by rememberSaveable {
        mutableStateOf(customPool.joinToString("\n"))
    }
    var validationError by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(show, customPool) {
        if (show) {
            textValue = customPool.joinToString("\n")
            validationError = null
        }
    }

    val errorFormat = stringResource(R.string.custom_cdn_error_format)
    val errorMoreFormat = stringResource(R.string.custom_cdn_error_more_format)
    val tooManyErrorFormat = stringResource(R.string.custom_cdn_too_many_error_format)

    fun validateAndSave() {
        val parsed = textValue.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { raw -> raw to BiliAcceleratorCore.normalizeHost(raw) }
        val invalid = parsed.filter { (_, host) -> !BiliAcceleratorCore.isValidCustomCdnHost(host, proxyHost) }
        if (invalid.isNotEmpty()) {
            val preview = invalid.take(2).joinToString(", ") { it.first }
            val suffix = if (invalid.size > 2) String.format(errorMoreFormat, invalid.size) else ""
            validationError = String.format(errorFormat, preview, suffix)
            return
        }
        val hosts = parsed.map { it.second }.distinct()
        if (hosts.size > 32) {
            validationError = String.format(tooManyErrorFormat, hosts.size)
            return
        }
        onSave(hosts)
    }

    WindowDialog(
        show = show,
        title = stringResource(R.string.label_custom_cdn_pool),
        summary = stringResource(R.string.custom_cdn_helper),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiuixTextField(
                value = textValue,
                onValueChange = {
                    textValue = it
                    validationError = null
                },
                label = stringResource(R.string.custom_cdn_placeholder),
                useLabelAsPlaceholder = true,
                borderColor = if (validationError != null) {
                    MiuixTheme.colorScheme.error
                } else {
                    MiuixTheme.colorScheme.primary
                },
                textStyle = MiuixTheme.textStyles.body2.copy(
                    fontFamily = FontFamily.Monospace
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Default
                ),
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
            validationError?.let { err ->
                MiuixText(
                    text = err,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error
                )
            }
            if (customPool.isNotEmpty()) {
                MiuixTextButton(
                    text = stringResource(R.string.action_restore_default),
                    onClick = { onSave(emptyList()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiuixTextButton(
                    text = stringResource(R.string.dialog_cancel),
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                )
                MiuixTextButton(
                    text = stringResource(R.string.dialog_save),
                    onClick = { validateAndSave() },
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun ProxyHostDialog(
    show: Boolean,
    currentHost: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(
        "proxy-tf-all-ws.bilivideo.com" to stringResource(R.string.proxy_preset_ws),
        "proxy-tf-all-tx.bilivideo.com" to stringResource(R.string.proxy_preset_tx),
        "proxy-tf-all-hw.bilivideo.com" to stringResource(R.string.proxy_preset_hw)
    )
    val presetIndex = presets.indexOfFirst { it.first == currentHost }
    val isPreset = presetIndex >= 0
    var selectedPresetIndex by rememberSaveable {
        mutableIntStateOf(if (isPreset) presetIndex else presets.size)
    }
    var customHost by rememberSaveable {
        mutableStateOf(if (isPreset) "" else currentHost)
    }
    var validationError by rememberSaveable {
        mutableStateOf<String?>(null)
    }
    val customInputFocusRequester = remember { FocusRequester() }
    val customHostErrorMessage = stringResource(R.string.proxy_custom_error)

    LaunchedEffect(show, currentHost) {
        if (show) {
            val idx = presets.indexOfFirst { it.first == currentHost }
            selectedPresetIndex = if (idx >= 0) idx else presets.size
            customHost = if (idx >= 0) "" else currentHost
            validationError = null
        }
    }

    LaunchedEffect(show, selectedPresetIndex) {
        if (show && selectedPresetIndex == presets.size) {
            runCatching { customInputFocusRequester.requestFocus() }
        }
    }

    fun submitSelection() {
        val chosenHost = if (selectedPresetIndex in presets.indices) {
            presets[selectedPresetIndex].first
        } else {
            val cleaned = BiliAcceleratorCore.normalizeHost(customHost)
            if (!BiliAcceleratorCore.isValidProxyHost(cleaned)) {
                validationError = customHostErrorMessage
                return
            }
            cleaned
        }
        onSelect(chosenHost)
    }

    val radioShape = miuixShape(12.dp)
    WindowDialog(
        show = show,
        title = stringResource(R.string.label_proxy_host),
        onDismissRequest = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(modifier = Modifier.selectableGroup()) {
                    presets.forEachIndexed { index, (host, label) ->
                        SuperRadioButton(
                            title = label,
                            summary = host,
                            selected = selectedPresetIndex == index,
                            onClick = {
                                selectedPresetIndex = index
                                validationError = null
                            },
                            insideMargin = PaddingValues(horizontal = 0.dp, vertical = 12.dp),
                            modifier = Modifier.clip(radioShape)
                        )
                    }
                    SuperRadioButton(
                        title = stringResource(R.string.proxy_custom_option),
                        selected = selectedPresetIndex == presets.size,
                        onClick = { selectedPresetIndex = presets.size },
                        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 12.dp),
                        modifier = Modifier.clip(radioShape)
                    )
                }

                if (selectedPresetIndex == presets.size) {
                    Spacer(Modifier.height(8.dp))
                    MiuixTextField(
                        value = customHost,
                        onValueChange = {
                            customHost = it
                            validationError = null
                        },
                        label = stringResource(R.string.proxy_custom_placeholder),
                        useLabelAsPlaceholder = true,
                        borderColor = if (validationError != null) {
                            MiuixTheme.colorScheme.error
                        } else {
                            MiuixTheme.colorScheme.primary
                        },
                        textStyle = MiuixTheme.textStyles.body2.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitSelection() }
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(customInputFocusRequester)
                    )
                    validationError?.let { err ->
                        Spacer(Modifier.height(6.dp))
                        MiuixText(
                            text = err,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiuixTextButton(
                    text = stringResource(R.string.dialog_cancel),
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                )
                MiuixTextButton(
                    text = stringResource(R.string.dialog_ok),
                    onClick = { submitSelection() },
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                )
            }
        }
    }
}
