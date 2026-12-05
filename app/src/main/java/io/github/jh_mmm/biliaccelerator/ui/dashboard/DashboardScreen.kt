package io.github.jh_mmm.biliaccelerator.ui.dashboard

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.RewriteLogEntry
import io.github.jh_mmm.biliaccelerator.core.StatsSnapshot
import io.github.jh_mmm.biliaccelerator.ui.MainActivity
import io.github.jh_mmm.biliaccelerator.ui.MainActivity.ActivationState
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorIconButton
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorPage
import io.github.jh_mmm.biliaccelerator.ui.components.StatCard
import io.github.jh_mmm.biliaccelerator.ui.components.acceleratorOverScrollVertical
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.acceleratorSemanticColors
import io.github.jh_mmm.biliaccelerator.ui.theme.isAcceleratorDarkTheme
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Report
import top.yukonga.miuix.kmp.icon.extended.Timer
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.miuixShape
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MaxDashboardContentWidth = 840.dp

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.getDefault(), "%.1f MB", mb)
    }
}

/**
 * 生成稳定且不依赖列表下标的 LazyColumn 条目 key，避免新日志插入头部时导致全部条目 key 变化与列表抖动。
 */
internal fun logItemKey(log: RewriteLogEntry): String {
    return log.id.takeIf { it.isNotBlank() }
        ?: "${log.timestamp}_${log.originalHost}_${log.targetHost}_${log.reason}"
}

internal fun resolveUposDisplayName(
    targetHost: String,
    uposEntries: List<String> = emptyList(),
    uposValues: List<String> = emptyList()
): String {
    val index = uposValues.indexOf(targetHost)
    if (index in uposEntries.indices) {
        return uposEntries[index]
            .substringBefore(" - ")
            .replace(Regex("""\s*[()（）]\s*"""), "")
            .trim()
    }
    return when (targetHost.lowercase().substringBefore(".")) {
        "upos-sz-mirrorcos" -> "腾讯云国内"
        "upos-sz-mirrorcoso1" -> "腾讯云国内o1"
        "upos-sz-mirrorali" -> "阿里云国内"
        "upos-sz-mirrorhw" -> "华为云国内"
        "upos-tf-all-hw" -> "华为云全国混流"
        "upos-tf-all-tx" -> "腾讯云全国混流"
        "upos-sz-mirrorcosov" -> "腾讯云海外"
        "upos-sz-mirroraliov" -> "阿里云海外"
        "upos-sz-mirrorhwov" -> "华为云海外"
        else -> targetHost.substringBefore(".").removePrefix("upos-")
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: ActivationState,
    snapshot: StatsSnapshot,
    config: AcceleratorConfig,
    onRefresh: () -> Unit,
    onManualRefreshFeedback: () -> Unit = {},
    onExportDiagnostic: () -> Unit = {},
    onLogClick: (RewriteLogEntry) -> Unit = {},
    uposEntries: List<String> = emptyList(),
    uposValues: List<String> = emptyList(),
    listState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 80.dp,
    bottomBarScrollConnection: NestedScrollConnection? = null
) {
    var showStatusDialog by rememberSaveable { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val refreshScope = rememberCoroutineScope()
    val refreshRotation = remember { Animatable(0f) }
    val reducedMotion = isReducedMotionEnabled()
    val view = LocalView.current

    fun triggerRefresh(fromButton: Boolean) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onRefresh()
        if (fromButton) {
            onManualRefreshFeedback()
        }
        refreshScope.launch {
            isRefreshing = true
            if (!reducedMotion && fromButton) {
                refreshRotation.snapTo(0f)
                refreshRotation.animateTo(360f, animationSpec = tween(420))
            } else {
                delay(280L)
            }
            isRefreshing = false
        }
    }

    StatusDetailDialog(
        show = showStatusDialog,
        state = state,
        snapshot = snapshot,
        onExportDiagnostic = onExportDiagnostic,
        onDismiss = { showStatusDialog = false }
    )

    val uiStyle = LocalUiStyle.current
    val ptrTexts = listOf(
        stringResource(R.string.ptr_pull_to_refresh),
        stringResource(R.string.ptr_release_to_refresh),
        stringResource(R.string.ptr_refreshing),
        stringResource(R.string.ptr_refresh_complete)
    )

    AcceleratorPage(
        title = stringResource(R.string.title_dashboard),
        actions = {
            AcceleratorIconButton(
                onClick = { triggerRefresh(fromButton = true) },
                modifier = if (uiStyle == UiStyle.MIUIX) Modifier.padding(end = 18.dp) else Modifier
            ) {
                if (uiStyle == UiStyle.MIUIX) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Regular.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = refreshRotation.value
                        }
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = refreshRotation.value
                        }
                    )
                }
            }
        }
    ) { pagePadding, pageScroll ->
        val isMiuix = uiStyle == UiStyle.MIUIX
        val dashboardList: @Composable (Modifier, Dp) -> Unit = { listModifier, topContentPadding ->
            LazyColumn(
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = listModifier
                    .fillMaxSize()
                    .acceleratorOverScrollVertical()
                    .then(
                        if (!isMiuix) {
                            Modifier.nestedScroll(pageScroll.nestedScrollConnection)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (bottomBarScrollConnection != null) {
                            Modifier.nestedScroll(bottomBarScrollConnection)
                        } else {
                            Modifier
                        }
                    ),
                contentPadding = PaddingValues(
                    start = if (isMiuix) 12.dp else 14.dp,
                    end = if (isMiuix) 12.dp else 14.dp,
                    top = topContentPadding,
                    bottom = bottomContentPadding
                ),
                verticalArrangement = if (isMiuix) Arrangement.Top else Arrangement.spacedBy(12.dp)
            ) {
                // 1. Runtime Status Card
                item(key = "runtime-status") {
                    RuntimeStatusCard(
                        state = state,
                        snapshot = snapshot,
                        onClick = { showStatusDialog = true },
                        modifier = Modifier
                            .widthIn(max = MaxDashboardContentWidth)
                            .then(if (isMiuix) Modifier.padding(bottom = 12.dp) else Modifier)
                    )
                }

                // 2. Metrics Grid (2x3 compact, 3x2 wide)
                item(key = "stats-grid") {
                    RuntimeStatsGrid(
                        snapshot = snapshot,
                        modifier = Modifier
                            .widthIn(max = MaxDashboardContentWidth)
                            .then(if (isMiuix) Modifier.padding(bottom = 12.dp) else Modifier)
                    )
                }

                // 3. Process Progress & Summary Card
                item(key = "runtime-details") {
                    RuntimeDetailsCard(
                        snapshot = snapshot,
                        config = config,
                        uposEntries = uposEntries,
                        uposValues = uposValues,
                        modifier = Modifier
                            .widthIn(max = MaxDashboardContentWidth)
                            .then(if (isMiuix) Modifier.padding(bottom = 12.dp) else Modifier)
                    )
                }

                // 4. Section Header for Logs
                item(key = "logs-header") {
                    SectionHeader(
                        title = stringResource(R.string.title_recent_logs),
                        count = snapshot.recentLogs.size,
                        modifier = Modifier.widthIn(max = MaxDashboardContentWidth)
                    )
                }

                // 5. Logs Stream or Empty Card
                if (snapshot.recentLogs.isEmpty()) {
                    item(key = "empty-logs") {
                        EmptyLogsCard(
                            modifier = Modifier.widthIn(max = MaxDashboardContentWidth)
                        )
                    }
                } else {
                    items(
                        items = snapshot.recentLogs,
                        key = { log -> logItemKey(log) }
                    ) { logItem ->
                        RewriteLogCard(
                            log = logItem,
                            onClick = { onLogClick(logItem) },
                            modifier = Modifier
                                .widthIn(max = MaxDashboardContentWidth)
                                .then(if (isMiuix) Modifier.padding(bottom = 12.dp) else Modifier)
                        )
                    }
                }
            }
        }

        if (isMiuix) {
            val pullToRefreshState = rememberPullToRefreshState()
            PullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = { triggerRefresh(fromButton = false) },
                pullToRefreshState = pullToRefreshState,
                contentPadding = pagePadding,
                topAppBarScrollBehavior = pageScroll.miuixScrollBehavior,
                refreshTexts = ptrTexts,
                modifier = Modifier.fillMaxSize()
            ) {
                dashboardList(Modifier, pagePadding.calculateTopPadding() + 8.dp)
            }
        } else {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { triggerRefresh(fromButton = false) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pagePadding)
            ) {
                dashboardList(Modifier, 10.dp)
            }
        }
    }
}

@Composable
private fun RuntimeStatusCard(
    state: ActivationState,
    snapshot: StatsSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAcceleratorDarkTheme()
    val semanticColors = acceleratorSemanticColors()
    val uiStyle = LocalUiStyle.current
    val clickLabel = stringResource(R.string.status_card_click_label)

    val badgeBgColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveBadgeBg
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatBadgeBg
        ActivationState.INACTIVE -> semanticColors.inactiveBadgeBg
    }

    val badgeTextColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveBadgeText
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatBadgeText
        ActivationState.INACTIVE -> semanticColors.inactiveBadgeText
    }

    val title = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> stringResource(R.string.status_title_effective)
        ActivationState.ACTIVE_HEARTBEAT -> stringResource(R.string.status_title_heartbeat)
        ActivationState.INACTIVE -> stringResource(R.string.status_title_inactive)
    }

    val now = System.currentTimeMillis()
    val hasRecentHeartbeat = snapshot.lastHeartbeatTimestamp > 0L &&
        (now - snapshot.lastHeartbeatTimestamp) in 0..MainActivity.DEFAULT_HEARTBEAT_THRESHOLD_MS

    val clientPkg = snapshot.clientPackage
    val summary = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> stringResource(R.string.status_summary_effective)
        ActivationState.ACTIVE_HEARTBEAT -> if (hasRecentHeartbeat && !clientPkg.isNullOrEmpty()) {
            stringResource(R.string.status_summary_heartbeat_ready, clientPkg)
        } else if (!clientPkg.isNullOrEmpty()) {
            stringResource(R.string.status_summary_heartbeat_waiting, clientPkg)
        } else {
            stringResource(R.string.status_summary_heartbeat_lsposed)
        }
        ActivationState.INACTIVE -> if (snapshot.hasQueriedScope && !snapshot.hasTargetScope) {
            stringResource(R.string.status_summary_inactive_no_scope)
        } else {
            stringResource(R.string.status_summary_inactive_generic)
        }
    }

    val reducedMotion = isReducedMotionEnabled()

    if (uiStyle == UiStyle.MIUIX) {
        val statusIcon = when (state) {
            ActivationState.ACTIVE_EFFECTIVE -> MiuixIcons.Heavy.Ok
            ActivationState.ACTIVE_HEARTBEAT -> MiuixIcons.Regular.Timer
            ActivationState.INACTIVE -> MiuixIcons.Regular.Report
        }
        val statusBadgeText = when (state) {
            ActivationState.ACTIVE_EFFECTIVE -> stringResource(R.string.status_badge_in_effect)
            ActivationState.ACTIVE_HEARTBEAT -> stringResource(R.string.status_badge_active)
            ActivationState.INACTIVE -> stringResource(R.string.status_badge_inactive)
        }
        val iconContainerShape = miuixShape(12.dp)
        val badgeShape = miuixShape(8.dp)

        MiuixCard(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .semantics {
                    onClick(label = clickLabel, action = null)
                },
            insideMargin = PaddingValues(16.dp),
            pressFeedbackType = if (reducedMotion) PressFeedbackType.None else PressFeedbackType.Sink
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconContainerShape)
                        .background(badgeBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    MiuixIcon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = badgeTextColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiuixText(
                            text = title,
                            style = MiuixTheme.textStyles.title4,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Spacer(Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .clip(badgeShape)
                                .background(badgeBgColor)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            MiuixText(
                                text = statusBadgeText,
                                style = MiuixTheme.textStyles.footnote2,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeTextColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    MiuixText(
                        text = summary,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            MiuixHorizontalDivider()
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiuixText(
                    text = stringResource(
                        R.string.status_card_meta_format,
                        snapshot.pcdnBlocked,
                        snapshot.avoidedHosts.size
                    ),
                    style = MiuixTheme.textStyles.footnote1.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MiuixText(
                        text = stringResource(R.string.status_card_diag_cta),
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeTextColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    MiuixIcon(
                        imageVector = MiuixIcons.Basic.ArrowRight,
                        contentDescription = null,
                        tint = badgeTextColor,
                        modifier = Modifier.size(width = 10.dp, height = 16.dp)
                    )
                }
            }
        }
        return
    }

    val cardShape = MaterialTheme.shapes.large
    val containerColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveContainer
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatContainer
        ActivationState.INACTIVE -> semanticColors.inactiveContainer
    }
    val onContainerColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveOnContainer
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatOnContainer
        ActivationState.INACTIVE -> semanticColors.inactiveOnContainer
    }
    val heroTitleColor = onContainerColor
    val heroSubtitleColor = onContainerColor.copy(alpha = 0.86f)
    val heroMetaColor = onContainerColor.copy(alpha = 0.78f)
    val watermarkColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveWatermark
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatWatermark
        ActivationState.INACTIVE -> semanticColors.inactiveWatermark
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                onClick(label = clickLabel, action = null)
            },
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
        ) {
            // Subtle decorative watermark positioned away from CTA label
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 42.dp, y = 38.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                Icon(
                    imageVector = when (state) {
                        ActivationState.ACTIVE_EFFECTIVE -> Icons.Rounded.CheckCircleOutline
                        ActivationState.ACTIVE_HEARTBEAT -> Icons.Outlined.Check
                        ActivationState.INACTIVE -> Icons.Default.Warning
                    },
                    contentDescription = null,
                    modifier = Modifier.size(128.dp),
                    tint = watermarkColor.copy(alpha = if (dark) 0.14f else 0.10f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = heroTitleColor,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeBgColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = when (state) {
                                ActivationState.ACTIVE_EFFECTIVE -> stringResource(R.string.status_badge_in_effect)
                                ActivationState.ACTIVE_HEARTBEAT -> stringResource(R.string.status_badge_active)
                                ActivationState.INACTIVE -> stringResource(R.string.status_badge_inactive)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = heroSubtitleColor
                )

                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.status_card_meta_format,
                            snapshot.pcdnBlocked,
                            snapshot.avoidedHosts.size
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = heroMetaColor,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.status_card_diag_cta),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeTextColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = badgeTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class StatMetricItem(
    val value: String,
    val label: String,
    val valueColor: Color
)

@Composable
private fun RuntimeStatsGrid(
    snapshot: StatsSnapshot,
    modifier: Modifier = Modifier
) {
    val semanticColors = acceleratorSemanticColors()
    val metrics = listOf(
        StatMetricItem(
            value = snapshot.totalRewrites.toString(),
            label = stringResource(R.string.stat_total_rewrites),
            valueColor = semanticColors.brandMetric
        ),
        StatMetricItem(
            value = snapshot.pcdnBlocked.toString(),
            label = stringResource(R.string.stat_pcdn_blocked),
            valueColor = semanticColors.pcdn
        ),
        StatMetricItem(
            value = snapshot.mcdnProxied.toString(),
            label = stringResource(R.string.stat_mcdn_proxied),
            valueColor = semanticColors.mcdn
        ),
        StatMetricItem(
            value = snapshot.avoidedHosts.size.toString(),
            label = stringResource(R.string.stat_avoided_hosts),
            valueColor = semanticColors.upos
        ),
        StatMetricItem(
            value = snapshot.btrTotalChunks.toString(),
            label = stringResource(R.string.stat_btr_chunks),
            valueColor = semanticColors.btr
        ),
        StatMetricItem(
            value = formatBytes(snapshot.btrTotalBytes),
            label = stringResource(R.string.stat_btr_bytes),
            valueColor = semanticColors.brandMetric
        )
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 560.dp) 3 else 2
        val rows = metrics.chunked(columns)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { metric ->
                        StatCard(
                            value = metric.value,
                            label = metric.label,
                            valueColor = metric.valueColor,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuntimeDetailsCard(
    snapshot: StatsSnapshot,
    config: AcceleratorConfig,
    uposEntries: List<String>,
    uposValues: List<String>,
    modifier: Modifier = Modifier
) {
    val uiStyle = LocalUiStyle.current
    val fontScale = LocalDensity.current.fontScale

    val lastHeartbeatFormatted = if (snapshot.lastHeartbeatTimestamp > 0L) {
        LocalDateTime.ofInstant(
            Instant.ofEpochMilli(snapshot.lastHeartbeatTimestamp),
            ZoneId.systemDefault()
        ).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    } else {
        stringResource(R.string.dashboard_heartbeat_waiting)
    }

    val uposName = resolveUposDisplayName(config.targetHost, uposEntries, uposValues)
    val enabledText = stringResource(R.string.state_enabled)
    val disabledText = stringResource(R.string.state_disabled)

    val detailsContent: @Composable () -> Unit = {
        Column(
            modifier = if (uiStyle == UiStyle.MIUIX) {
                Modifier.fillMaxWidth()
            } else {
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiStyle == UiStyle.MIUIX) {
                    MiuixText(
                        text = stringResource(R.string.dashboard_details_title),
                        style = MiuixTheme.textStyles.headline2,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    MiuixText(
                        text = stringResource(R.string.dashboard_heartbeat_format, lastHeartbeatFormatted),
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions
                    )
                } else {
                    Text(
                        text = stringResource(R.string.dashboard_details_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.dashboard_heartbeat_format, lastHeartbeatFormatted),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }

            // Reflow from 4 columns into 2x2 grid on narrow viewports or enlarged OS text scales.
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useTwoByTwo = maxWidth < 340.dp || fontScale >= 1.2f
                if (useTwoByTwo) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricColumn(
                                label = stringResource(R.string.dashboard_metric_total_requests),
                                value = snapshot.totalRequests.toString(),
                                isNumeric = true,
                                modifier = Modifier.weight(1f)
                            )
                            MetricColumn(
                                label = stringResource(R.string.dashboard_metric_preferred_upos),
                                value = uposName,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricColumn(
                                label = stringResource(R.string.dashboard_metric_pcdn_block),
                                value = if (config.blockPcdn) enabledText else disabledText,
                                modifier = Modifier.weight(1f)
                            )
                            MetricColumn(
                                label = stringResource(R.string.dashboard_metric_mcdn_proxy),
                                value = if (config.proxyMcdn) enabledText else disabledText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricColumn(
                            label = stringResource(R.string.dashboard_metric_total_requests),
                            value = snapshot.totalRequests.toString(),
                            isNumeric = true,
                            modifier = Modifier.weight(0.9f)
                        )
                        MetricColumn(
                            label = stringResource(R.string.dashboard_metric_preferred_upos),
                            value = uposName,
                            modifier = Modifier.weight(1.3f)
                        )
                        MetricColumn(
                            label = stringResource(R.string.dashboard_metric_pcdn_block),
                            value = if (config.blockPcdn) enabledText else disabledText,
                            modifier = Modifier.weight(0.9f)
                        )
                        MetricColumn(
                            label = stringResource(R.string.dashboard_metric_mcdn_proxy),
                            value = if (config.proxyMcdn) enabledText else disabledText,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }
    }

    if (uiStyle == UiStyle.MIUIX) {
        MiuixCard(
            modifier = modifier.fillMaxWidth(),
            insideMargin = PaddingValues(16.dp)
        ) {
            detailsContent()
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            detailsContent()
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (isMiuix) {
            val baseStyle = if (value.length > 6) {
                MiuixTheme.textStyles.body2
            } else {
                MiuixTheme.textStyles.body1
            }
            MiuixText(
                text = value,
                style = baseStyle.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = if (isNumeric) "tnum" else null
                ),
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            MiuixText(
                text = label,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            val baseStyle = if (value.length > 6) {
                MaterialTheme.typography.labelLarge
            } else {
                MaterialTheme.typography.titleMedium
            }
            Text(
                text = value,
                style = baseStyle.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFeatureSettings = if (isNumeric) "tnum" else null
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (isMiuix) 16.dp else 4.dp,
                end = if (isMiuix) 16.dp else 4.dp,
                top = if (isMiuix) 8.dp else 2.dp,
                bottom = if (isMiuix) 8.dp else 2.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isMiuix) {
            MiuixText(
                text = title,
                style = MiuixTheme.textStyles.subtitle,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.semantics { heading() }
            )
            MiuixText(
                text = stringResource(R.string.dashboard_logs_count_format, count),
                style = MiuixTheme.textStyles.footnote1.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MiuixTheme.colorScheme.onSurfaceVariantActions
            )
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.dashboard_logs_count_format, count),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

@Composable
private fun EmptyLogsCard(modifier: Modifier = Modifier) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val emptyContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isMiuix) {
                        Modifier
                    } else {
                        Modifier.padding(vertical = 32.dp, horizontal = 20.dp)
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isMiuix) {
                MiuixText(
                    text = stringResource(R.string.dashboard_empty_logs_title),
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                MiuixText(
                    text = stringResource(R.string.dashboard_empty_logs_subtitle),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = stringResource(R.string.dashboard_empty_logs_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.dashboard_empty_logs_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (isMiuix) {
        MiuixCard(
            modifier = modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 20.dp, vertical = 32.dp)
        ) {
            emptyContent()
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            emptyContent()
        }
    }
}

@Composable
private fun RewriteLogCard(
    log: RewriteLogEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAcceleratorDarkTheme()
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val reducedMotion = isReducedMotionEnabled()
    val semanticColors = acceleratorSemanticColors()
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    var copyResetJob by remember { mutableStateOf<Job?>(null) }
    val copyClickLabel = stringResource(R.string.log_click_copy_label)

    val (tagLabelRes, tagColor) = when {
        log.reason.contains("熔断") || log.reason.contains("failover") -> R.string.log_tag_btr_failover to semanticColors.btrFailover
        log.isBtr || log.reason.contains("BTR") -> R.string.log_tag_btr to semanticColors.btr
        log.reason.contains("moss") -> R.string.log_tag_moss to semanticColors.moss
        log.reason.contains("live") -> R.string.log_tag_live to semanticColors.sched
        log.reason.contains("akamai") -> R.string.log_tag_akamai to semanticColors.upos
        log.reason.contains("source") -> R.string.log_tag_sched to semanticColors.sched
        log.isPcdn -> R.string.log_tag_pcdn to semanticColors.pcdn
        log.isMcdn -> R.string.log_tag_mcdn to semanticColors.mcdn
        else -> R.string.log_tag_upos to semanticColors.upos
    }
    val tagLabel = stringResource(tagLabelRes)
    val badgeBgAlpha = if (dark) 0.16f else 0.10f
    val handleCardClick = {
        onClick()
        copyResetJob?.cancel()
        copied = true
        copyResetJob = scope.launch {
            delay(2000L)
            copied = false
        }
        Unit
    }
    if (isMiuix) {
        val tagShape = miuixShape(8.dp)
        MiuixCard(
            onClick = handleCardClick,
            modifier = modifier
                .fillMaxWidth()
                .semantics {
                    onClick(label = copyClickLabel, action = null)
                },
            insideMargin = PaddingValues(16.dp),
            pressFeedbackType = if (reducedMotion) PressFeedbackType.None else PressFeedbackType.Sink
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(tagShape)
                            .background(tagColor.copy(alpha = badgeBgAlpha))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        MiuixText(
                            text = tagLabel,
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.Bold,
                            color = tagColor
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiuixText(
                            text = log.timeFormatted,
                            style = MiuixTheme.textStyles.footnote1.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            }
                        ) {
                            MiuixIcon(
                                imageVector = if (copied) MiuixIcons.Basic.Check else MiuixIcons.Regular.Copy,
                                contentDescription = null,
                                tint = if (copied) semanticColors.upos else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(14.dp)
                            )
                            if (copied) {
                                MiuixText(
                                    text = stringResource(R.string.state_copied),
                                    style = MiuixTheme.textStyles.footnote2,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semanticColors.upos
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixText(
                        text = stringResource(R.string.log_origin_host_prefix),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    MiuixText(
                        text = log.originalHost,
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixText(
                        text = stringResource(R.string.log_target_host_prefix),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    MiuixText(
                        text = log.targetHost,
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                MiuixText(
                    text = stringResource(R.string.log_reason_format, log.reason),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
        return
    }

    Card(
        onClick = handleCardClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                onClick(label = copyClickLabel, action = null)
            },
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(tagColor.copy(alpha = badgeBgAlpha))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = tagLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tagColor
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = log.timeFormatted,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                        }
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            tint = if (copied) semanticColors.upos else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        if (copied) {
                            Text(
                                text = stringResource(R.string.state_copied),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.upos
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // Origin -> Target
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.log_origin_host_prefix),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = log.originalHost,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.log_target_host_prefix),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = log.targetHost,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(R.string.log_reason_format, log.reason),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
