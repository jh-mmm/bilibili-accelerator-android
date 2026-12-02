package io.github.jh_mmm.biliaccelerator.ui.settings

import android.os.Build
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import io.github.jh_mmm.biliaccelerator.ui.components.HyperOsBackChevron
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceActionItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceDivider
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceDropdownItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupCard
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupTitle
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceInlineDropdownItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSliderItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSpinnerItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSpinnerOption
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceSwitchItem
import io.github.jh_mmm.biliaccelerator.ui.components.acceleratorOverScrollVertical
import io.github.jh_mmm.biliaccelerator.ui.dashboard.resolveUposDisplayName
import io.github.jh_mmm.biliaccelerator.ui.theme.BottomBarStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiPreferences
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiThemeMode
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.resolveUseFloatingBottomBar
import kotlinx.coroutines.CancellationException
import top.yukonga.miuix.kmp.extra.SuperRadioButton
import top.yukonga.miuix.kmp.extra.WindowDialog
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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
    bottomBarScrollConnection: NestedScrollConnection? = null,
    onSubPageStateChange: (Boolean) -> Unit = {}
) {
    var currentSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var lastDrillDownSource by remember { mutableStateOf<SettingsSubPage?>(null) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    val mcdnRowFocusRequester = remember { FocusRequester() }
    val btrRowFocusRequester = remember { FocusRequester() }
    val reducedMotion = isReducedMotionEnabled()

    var showUposDialog by rememberSaveable { mutableStateOf(false) }
    var showProxyHostDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomCdnDialog by rememberSaveable { mutableStateOf(false) }
    var showMcdnStrategyDialog by rememberSaveable { mutableStateOf(false) }
    var showStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showBottomBarStyleDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeModeDialog by rememberSaveable { mutableStateOf(false) }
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

    // Dialog 1: Select UPOS (Material 3 dialog; MIUIX uses inline WindowDropdown)
    SingleChoiceDialog(
        show = showUposDialog,
        title = stringResource(R.string.dialog_title_upos),
        items = uposEntries,
        selectedIndex = uposValues.indexOf(config.targetHost).coerceAtLeast(0),
        onSelect = { index ->
            val newHost = uposValues[index]
            onConfigChange(config.copy(targetHost = newHost))
            showUposDialog = false
        },
        onDismiss = { showUposDialog = false }
    )

    // Dialog 1.5: Select MCDN Proxy Host
    ProxyHostDialog(
        show = showProxyHostDialog,
        currentHost = config.proxyHost,
        onSelect = { newHost ->
            onConfigChange(config.copy(proxyHost = newHost))
            showProxyHostDialog = false
        },
        onDismiss = { showProxyHostDialog = false }
    )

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

    // Dialog 1.6: Select MCDN Strategy (Material 3 dialog; MIUIX uses inline WindowSpinner)
    McdnStrategyDialog(
        show = showMcdnStrategyDialog,
        currentStrategy = config.mcdnStrategy,
        onSelect = { newStrategy ->
            onConfigChange(config.copy(mcdnStrategy = newStrategy))
            showMcdnStrategyDialog = false
        },
        onDismiss = { showMcdnStrategyDialog = false }
    )

    // Dialog 2: Select UI Style
    run {
        val styles = UiStyle.entries
        SingleChoiceDialog(
            show = showStyleDialog,
            title = stringResource(R.string.label_ui_style),
            items = styles.map { stringResource(it.labelRes) },
            selectedIndex = styles.indexOf(uiPreferences.style),
            onSelect = { index ->
                onUiPreferencesChange(uiPreferences.copy(style = styles[index]))
                showStyleDialog = false
            },
            onDismiss = { showStyleDialog = false }
        )
    }

    // Dialog 2.5: Select Bottom Bar Style
    run {
        val bottomBarStyles = BottomBarStyle.entries
        SingleChoiceDialog(
            show = showBottomBarStyleDialog,
            title = stringResource(R.string.label_bottom_bar_style),
            items = bottomBarStyles.map { stringResource(it.labelRes) },
            selectedIndex = bottomBarStyles.indexOf(uiPreferences.bottomBarStyle),
            onSelect = { index ->
                onUiPreferencesChange(uiPreferences.copy(bottomBarStyle = bottomBarStyles[index]))
                showBottomBarStyleDialog = false
            },
            onDismiss = { showBottomBarStyleDialog = false }
        )
    }

    // Dialog 3: Select Theme Mode
    run {
        val modes = UiThemeMode.entries
        SingleChoiceDialog(
            show = showThemeModeDialog,
            title = stringResource(R.string.label_theme_mode),
            items = modes.map { stringResource(it.labelRes) },
            selectedIndex = modes.indexOf(uiPreferences.themeMode),
            onSelect = { index ->
                onUiPreferencesChange(uiPreferences.copy(themeMode = modes[index]))
                showThemeModeDialog = false
            },
            onDismiss = { showThemeModeDialog = false }
        )
    }

    // Dialog 4: Confirm Clear
    if (LocalUiStyle.current == UiStyle.MIUIX) {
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
                    modifier = Modifier.weight(1f)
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
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else if (showConfirmClearDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmClearDialog = false },
            title = { Text(stringResource(R.string.dialog_clear_title)) },
            text = { Text(stringResource(R.string.dialog_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearStats()
                        showConfirmClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.dialog_confirm), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
            shape = MaterialTheme.shapes.extraLarge
        )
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
                    (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(260)) { -it / 6 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(240)) { -it / 6 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(180)))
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

        val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
        val horizontalPadding = if (isMiuix) 12.dp else 14.dp

        Box(modifier = Modifier.fillMaxSize().then(predictiveModifier)) {
            when (subPage) {
                SettingsSubPage.MAIN -> {
                    AcceleratorPage(title = stringResource(R.string.title_settings)) { pagePadding, pageScroll ->
                        LazyColumn(
                            state = mainListState,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(pagePadding)
                                .acceleratorOverScrollVertical()
                                .nestedScroll(pageScroll.nestedScrollConnection)
                                .then(
                                    if (bottomBarScrollConnection != null) {
                                        Modifier.nestedScroll(bottomBarScrollConnection)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentPadding = PaddingValues(
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = 8.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                ) {
                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_module_enabled),
                                        summary = stringResource(R.string.summary_module_enabled),
                                        checked = config.enabled,
                                        onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                                        icon = Icons.Outlined.Route
                                    )

                                    PreferenceDivider()

                                    val currentUposLabel = resolveUposDisplayName(
                                        targetHost = config.targetHost,
                                        uposEntries = uposEntries,
                                        uposValues = uposValues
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
                                        selectedValueDisplay = currentUposLabel,
                                        onMaterialDialogClick = { showUposDialog = true },
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            config.enableBtr -> stringResource(R.string.summary_upos_btr_format, config.targetHost)
                                            isAutoVodMode -> stringResource(R.string.summary_upos_auto_format, config.targetHost)
                                            else -> config.targetHost
                                        },
                                        icon = Icons.Outlined.Dns,
                                        enabled = config.enabled
                                    )

                                    PreferenceDivider()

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
                                                    selectionMode = if (checked) "auto" else "manual",
                                                    stallRecovery = checked
                                                )
                                            )
                                        },
                                        icon = Icons.Outlined.Speed,
                                        enabled = config.enabled && !config.enableBtr
                                    )

                                    PreferenceDivider()

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_force_upos),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr && isAutoVodMode -> stringResource(R.string.summary_force_upos_disabled_auto)
                                            else -> stringResource(R.string.summary_force_upos)
                                        },
                                        checked = config.forceUpos,
                                        onCheckedChange = { onConfigChange(config.copy(forceUpos = it)) },
                                        icon = Icons.Outlined.SyncAlt,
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
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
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
                                        icon = Icons.Outlined.Security,
                                        enabled = config.enabled
                                    )

                                    PreferenceDivider()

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
                                        icon = Icons.AutoMirrored.Outlined.AltRoute,
                                        onClick = {
                                            lastDrillDownSource = SettingsSubPage.MCDN
                                            currentSubPage = SettingsSubPage.MCDN
                                        },
                                        enabled = config.enabled,
                                        modifier = Modifier.focusRequester(mcdnRowFocusRequester)
                                    )

                                    PreferenceDivider()

                                    // 2. BTR 合并选项 -> 二级页面
                                    val btrThreadDesc = if (config.btrAutoConcurrency) {
                                        stringResource(R.string.btr_auto_thread_short_format, config.btrConcurrency)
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
                                        icon = Icons.Outlined.Bolt,
                                        onClick = {
                                            lastDrillDownSource = SettingsSubPage.BTR
                                            currentSubPage = SettingsSubPage.BTR
                                        },
                                        enabled = config.enabled,
                                        modifier = Modifier.focusRequester(btrRowFocusRequester)
                                    )

                                    PreferenceDivider()

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_rewrite_akamai),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            config.enableBtr -> stringResource(R.string.summary_rewrite_akamai_enabled)
                                            else -> stringResource(R.string.summary_rewrite_akamai_disabled)
                                        },
                                        checked = config.rewriteAkamai,
                                        onCheckedChange = { onConfigChange(config.copy(rewriteAkamai = it)) },
                                        icon = Icons.Outlined.Public,
                                        enabled = config.enabled && config.enableBtr
                                    )

                                    PreferenceDivider()

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_port_heuristic),
                                        summary = if (config.enabled) {
                                            stringResource(R.string.summary_port_heuristic)
                                        } else {
                                            requiresModuleEnabledSummary
                                        },
                                        checked = config.portHeuristic,
                                        onCheckedChange = { onConfigChange(config.copy(portHeuristic = it)) },
                                        icon = Icons.Outlined.Policy,
                                        enabled = config.enabled
                                    )

                                    PreferenceDivider()

                                    PreferenceSwitchItem(
                                        title = stringResource(R.string.label_enable_moss),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.blockPcdn -> stringResource(R.string.summary_enable_moss_disabled_pcdn)
                                            else -> stringResource(R.string.summary_enable_moss)
                                        },
                                        checked = config.enableMossHook,
                                        onCheckedChange = { onConfigChange(config.copy(enableMossHook = it)) },
                                        icon = Icons.Outlined.Science,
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
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                ) {
                                    PreferenceActionItem(
                                        title = stringResource(R.string.btn_export_diag),
                                        summary = stringResource(R.string.summary_export_diag),
                                        icon = Icons.Outlined.ContentCopy,
                                        onClick = onExportDiagnostic
                                    )

                                    PreferenceDivider()

                                    PreferenceActionItem(
                                        title = stringResource(R.string.btn_clear_stats),
                                        summary = stringResource(R.string.summary_clear_stats),
                                        icon = Icons.Outlined.Delete,
                                        tintColor = if (isMiuix) MiuixTheme.colorScheme.error else MaterialTheme.colorScheme.error,
                                        onClick = { showConfirmClearDialog = true }
                                    )
                                }
                            }

                            // Group 4: 界面风格与外观
                            item(key = "header-ui") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_ui_appearance),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-ui") {
                                val bottomBarSelectedLabel = when (uiPreferences.bottomBarStyle) {
                                    BottomBarStyle.FOLLOW_STYLE -> {
                                        val resolved = if (resolveUseFloatingBottomBar(uiPreferences.style, uiPreferences.bottomBarStyle)) {
                                            stringResource(R.string.bottom_bar_short_floating)
                                        } else {
                                            stringResource(R.string.bottom_bar_short_docked)
                                        }
                                        stringResource(R.string.bottom_bar_follow_format, resolved)
                                    }
                                    BottomBarStyle.FLOATING, BottomBarStyle.DOCKED -> stringResource(uiPreferences.bottomBarStyle.labelRes)
                                }
                                PreferenceGroupCard(
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                ) {
                                    val uiStyles = UiStyle.entries
                                    val uiStyleLabels = uiStyles.map { stringResource(it.labelRes) }
                                    PreferenceInlineDropdownItem(
                                        title = stringResource(R.string.label_ui_style),
                                        items = uiStyleLabels,
                                        selectedIndex = uiStyles.indexOf(uiPreferences.style).coerceAtLeast(0),
                                        onSelectedIndexChange = { index ->
                                            onUiPreferencesChange(uiPreferences.copy(style = uiStyles[index]))
                                        },
                                        selectedValueDisplay = stringResource(uiPreferences.style.labelRes),
                                        onMaterialDialogClick = { showStyleDialog = true },
                                        summary = stringResource(R.string.summary_ui_style),
                                        icon = Icons.Outlined.Palette
                                    )

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        val supportsDynamicForStyle = uiPreferences.style != UiStyle.MIUIX

                                        PreferenceDivider()

                                        PreferenceSwitchItem(
                                            title = stringResource(R.string.label_dynamic_color),
                                            summary = if (supportsDynamicForStyle) {
                                                stringResource(R.string.summary_dynamic_color)
                                            } else {
                                                stringResource(R.string.summary_dynamic_color_requires_m3)
                                            },
                                            checked = uiPreferences.dynamicColor,
                                            onCheckedChange = { enabled ->
                                                onUiPreferencesChange(uiPreferences.copy(dynamicColor = enabled))
                                            },
                                            icon = Icons.Outlined.ColorLens,
                                            enabled = supportsDynamicForStyle
                                        )
                                    }

                                    PreferenceDivider()

                                    val bottomBarStyles = BottomBarStyle.entries
                                    val bottomBarStyleLabels = bottomBarStyles.map { stringResource(it.labelRes) }
                                    PreferenceInlineDropdownItem(
                                        title = stringResource(R.string.label_bottom_bar_style),
                                        items = bottomBarStyleLabels,
                                        selectedIndex = bottomBarStyles.indexOf(uiPreferences.bottomBarStyle).coerceAtLeast(0),
                                        onSelectedIndexChange = { index ->
                                            onUiPreferencesChange(uiPreferences.copy(bottomBarStyle = bottomBarStyles[index]))
                                        },
                                        selectedValueDisplay = bottomBarSelectedLabel,
                                        onMaterialDialogClick = { showBottomBarStyleDialog = true },
                                        summary = stringResource(R.string.summary_bottom_bar_style),
                                        icon = Icons.Outlined.ViewAgenda
                                    )

                                    PreferenceDivider()

                                    val themeModes = UiThemeMode.entries
                                    val themeModeLabels = themeModes.map { stringResource(it.labelRes) }
                                    PreferenceInlineDropdownItem(
                                        title = stringResource(R.string.label_theme_mode),
                                        items = themeModeLabels,
                                        selectedIndex = themeModes.indexOf(uiPreferences.themeMode).coerceAtLeast(0),
                                        onSelectedIndexChange = { index ->
                                            onUiPreferencesChange(uiPreferences.copy(themeMode = themeModes[index]))
                                        },
                                        selectedValueDisplay = stringResource(uiPreferences.themeMode.labelRes),
                                        onMaterialDialogClick = { showThemeModeDialog = true },
                                        summary = stringResource(R.string.summary_theme_mode),
                                        icon = Icons.Outlined.DarkMode
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.MCDN -> {
                    AcceleratorPage(
                        title = stringResource(R.string.label_mcdn_settings),
                        useCompactTopBar = true,
                        navigationIcon = {
                            AcceleratorIconButton(
                                onClick = { currentSubPage = SettingsSubPage.MAIN },
                                modifier = if (isMiuix) Modifier.padding(start = 16.dp) else Modifier
                            ) {
                                if (isMiuix) {
                                    MiuixIcon(
                                        imageVector = HyperOsBackChevron,
                                        contentDescription = stringResource(R.string.action_back_to_settings),
                                        tint = MiuixTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back_to_settings),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    ) { pagePadding, pageScroll ->
                        val requiresMcdnProxySummary = stringResource(R.string.summary_requires_mcdn_proxy)
                        LazyColumn(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(pagePadding)
                                .acceleratorOverScrollVertical()
                                .nestedScroll(pageScroll.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = 8.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        icon = Icons.AutoMirrored.Outlined.AltRoute,
                                        enabled = config.enabled
                                    )

                                    PreferenceDivider()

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
                                        icon = Icons.Outlined.Dns,
                                        onClick = { showProxyHostDialog = true },
                                        enabled = config.enabled && config.proxyMcdn
                                    )

                                    PreferenceDivider()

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
                                    val currentMcdnStrategyShort = when (normalizedStrategy) {
                                        "proxy-all" -> stringResource(R.string.mcdn_strategy_all_short)
                                        "proxy-v1" -> stringResource(R.string.mcdn_strategy_v1_short)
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
                                        selectedValueDisplay = currentMcdnStrategyShort,
                                        onMaterialDialogClick = { showMcdnStrategyDialog = true },
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.proxyMcdn -> requiresMcdnProxySummary
                                            else -> stringResource(R.string.summary_mcdn_strategy_format, currentMcdnStrategyFull)
                                        },
                                        icon = Icons.Outlined.Tune,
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
                        useCompactTopBar = true,
                        navigationIcon = {
                            AcceleratorIconButton(
                                onClick = { currentSubPage = SettingsSubPage.MAIN },
                                modifier = if (isMiuix) Modifier.padding(start = 16.dp) else Modifier
                            ) {
                                if (isMiuix) {
                                    MiuixIcon(
                                        imageVector = HyperOsBackChevron,
                                        contentDescription = stringResource(R.string.action_back_to_settings),
                                        tint = MiuixTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back_to_settings),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    ) { pagePadding, pageScroll ->
                        val requiresBtrSummary = stringResource(R.string.summary_requires_btr_enabled)
                        val btrSubEnabled = config.enabled && config.enableBtr
                        LazyColumn(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(pagePadding)
                                .acceleratorOverScrollVertical()
                                .nestedScroll(pageScroll.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = 8.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "header-btr-main") {
                                PreferenceGroupTitle(
                                    title = stringResource(R.string.group_btr_main),
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
                                )
                            }
                            item(key = "card-btr-main") {
                                PreferenceGroupCard(
                                    modifier = Modifier.widthIn(max = MaxSettingsContentWidth)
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

                                    PreferenceDivider()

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

                                    PreferenceDivider()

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

                                    PreferenceDivider()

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

                                    PreferenceDivider()

                                    PreferenceActionItem(
                                        title = stringResource(R.string.label_custom_cdn_pool),
                                        summary = when {
                                            !config.enabled -> requiresModuleEnabledSummary
                                            !config.enableBtr -> requiresBtrSummary
                                            config.customCdnPool.isEmpty() -> stringResource(R.string.summary_custom_cdn_empty)
                                            else -> stringResource(R.string.summary_custom_cdn_count_format, config.customCdnPool.size)
                                        },
                                        onClick = { showCustomCdnDialog = true },
                                        enabled = btrSubEnabled
                                    )

                                    PreferenceDivider()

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

                                    PreferenceDivider()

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

                                    PreferenceDivider()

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
private fun SingleChoiceDialog(
    show: Boolean,
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val radioShape = miuixShape(12.dp)
        WindowDialog(
            show = show,
            title = title,
            onDismissRequest = onDismiss
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .selectableGroup()
                ) {
                    items.forEachIndexed { index, text ->
                        SuperRadioButton(
                            title = text,
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier.clip(radioShape)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                MiuixTextButton(
                    text = stringResource(R.string.dialog_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    if (!show) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .selectableGroup()
            ) {
                items.forEachIndexed { index, text ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = (index == selectedIndex),
                                role = Role.RadioButton,
                                onClick = { onSelect(index) }
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (index == selectedIndex),
                            onClick = null
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge
    )
}

@Composable
private fun CustomCdnPoolDialog(
    show: Boolean,
    customPool: List<String>,
    proxyHost: String,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    if (!show && !isMiuix) return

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
        onSave(hosts)
    }

    if (isMiuix) {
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
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiuixTextButton(
                        text = stringResource(R.string.dialog_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    MiuixTextButton(
                        text = stringResource(R.string.dialog_save),
                        onClick = { validateAndSave() },
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_custom_cdn_pool)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.custom_cdn_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = textValue,
                    onValueChange = {
                        textValue = it
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.custom_cdn_label)) },
                    isError = validationError != null,
                    supportingText = validationError?.let { err -> { Text(err) } },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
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
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.custom_cdn_placeholder),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                )
                if (customPool.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onSave(emptyList()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_restore_default))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { validateAndSave() }) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge
    )
}

@Composable
private fun ProxyHostDialog(
    show: Boolean,
    currentHost: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    if (!show && !isMiuix) return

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

    if (isMiuix) {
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
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier.clip(radioShape)
                            )
                        }
                        SuperRadioButton(
                            title = stringResource(R.string.proxy_custom_option),
                            selected = selectedPresetIndex == presets.size,
                            onClick = { selectedPresetIndex = presets.size },
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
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
                        modifier = Modifier.weight(1f)
                    )
                    MiuixTextButton(
                        text = stringResource(R.string.dialog_ok),
                        onClick = { submitSelection() },
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_proxy_host)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Column(modifier = Modifier.selectableGroup()) {
                    presets.forEachIndexed { index, (host, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = (selectedPresetIndex == index),
                                    role = Role.RadioButton,
                                    onClick = {
                                        selectedPresetIndex = index
                                        validationError = null
                                    }
                                )
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (selectedPresetIndex == index),
                                onClick = null
                            )
                            Column(modifier = Modifier.padding(start = 8.dp)) {
                                Text(text = label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = host,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = (selectedPresetIndex == presets.size),
                                role = Role.RadioButton,
                                onClick = { selectedPresetIndex = presets.size }
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (selectedPresetIndex == presets.size),
                            onClick = null
                        )
                        Text(
                            text = stringResource(R.string.proxy_custom_option),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                if (selectedPresetIndex == presets.size) {
                    OutlinedTextField(
                        value = customHost,
                        onValueChange = {
                            customHost = it
                            validationError = null
                        },
                        label = { Text(stringResource(R.string.proxy_custom_label)) },
                        isError = validationError != null,
                        supportingText = validationError?.let { err -> { Text(err) } },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(customInputFocusRequester)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.proxy_custom_placeholder),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submitSelection() }) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge
    )
}

@Composable
private fun McdnStrategyDialog(
    show: Boolean,
    currentStrategy: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    if (!show && !isMiuix) return

    val normalizedStrategy = BiliAcceleratorCore.normalizeMcdnStrategy(currentStrategy)
    val strategies = listOf(
        "proxy-all" to (stringResource(R.string.mcdn_strategy_all_title) to stringResource(R.string.mcdn_strategy_all_desc)),
        "proxy-v1" to (stringResource(R.string.mcdn_strategy_v1_title) to stringResource(R.string.mcdn_strategy_v1_desc))
    )

    if (isMiuix) {
        val radioShape = miuixShape(12.dp)
        WindowDialog(
            show = show,
            title = stringResource(R.string.label_mcdn_strategy),
            onDismissRequest = onDismiss
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                ) {
                    strategies.forEach { (key, info) ->
                        val (label, desc) = info
                        val isSelected = key.equals(normalizedStrategy, ignoreCase = true)
                        SuperRadioButton(
                            title = label,
                            summary = desc,
                            selected = isSelected,
                            onClick = { onSelect(key) },
                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier.clip(radioShape)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                MiuixTextButton(
                    text = stringResource(R.string.dialog_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_mcdn_strategy)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .selectableGroup()
            ) {
                strategies.forEach { (key, info) ->
                    val (label, desc) = info
                    val isSelected = key.equals(normalizedStrategy, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(key) }
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge
    )
}
