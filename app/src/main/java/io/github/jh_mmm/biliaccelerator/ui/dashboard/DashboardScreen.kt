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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.IconButton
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
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorPage
import io.github.jh_mmm.biliaccelerator.ui.components.StatCard
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.acceleratorSemanticColors
import io.github.jh_mmm.biliaccelerator.ui.theme.cardCornerRadius
import io.github.jh_mmm.biliaccelerator.ui.theme.heroCornerRadius
import io.github.jh_mmm.biliaccelerator.ui.theme.isAcceleratorDarkTheme
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import io.github.jh_mmm.biliaccelerator.ui.theme.itemCornerRadius
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    var isPullRefreshing by remember { mutableStateOf(false) }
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
            if (fromButton) {
                if (!reducedMotion) {
                    refreshRotation.snapTo(0f)
                    refreshRotation.animateTo(360f, animationSpec = tween(420))
                }
            } else {
                isPullRefreshing = true
                delay(280L)
                isPullRefreshing = false
            }
        }
    }

    if (showStatusDialog) {
        StatusDetailDialog(
            state = state,
            snapshot = snapshot,
            onExportDiagnostic = onExportDiagnostic,
            onDismiss = { showStatusDialog = false }
        )
    }

    AcceleratorPage(
        title = stringResource(R.string.title_dashboard),
        actions = {
            IconButton(onClick = { triggerRefresh(fromButton = true) }) {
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
    ) { pagePadding, scrollBehavior ->
        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = { triggerRefresh(fromButton = false) },
            modifier = Modifier
                .fillMaxSize()
                .padding(pagePadding)
        ) {
            LazyColumn(
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .then(
                        if (bottomBarScrollConnection != null) {
                            Modifier.nestedScroll(bottomBarScrollConnection)
                        } else {
                            Modifier
                        }
                    ),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 10.dp,
                    bottom = bottomContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Runtime Status Card
                item(key = "runtime-status") {
                    RuntimeStatusCard(
                        state = state,
                        snapshot = snapshot,
                        onClick = { showStatusDialog = true },
                        modifier = Modifier.widthIn(max = MaxDashboardContentWidth)
                    )
                }

                // 2. Metrics Grid (2x3 compact, 3x2 wide)
                item(key = "stats-grid") {
                    RuntimeStatsGrid(
                        snapshot = snapshot,
                        modifier = Modifier.widthIn(max = MaxDashboardContentWidth)
                    )
                }

                // 3. Process Progress & Summary Card
                item(key = "runtime-details") {
                    RuntimeDetailsCard(
                        snapshot = snapshot,
                        config = config,
                        uposEntries = uposEntries,
                        uposValues = uposValues,
                        modifier = Modifier.widthIn(max = MaxDashboardContentWidth)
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
                            modifier = Modifier.widthIn(max = MaxDashboardContentWidth)
                        )
                    }
                }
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
    val cornerRadius = uiStyle.heroCornerRadius()
    val clickLabel = stringResource(R.string.status_card_click_label)

    val containerColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveContainer
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatContainer
        ActivationState.INACTIVE -> semanticColors.inactiveContainer
    }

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

    val watermarkColor = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveWatermark
        ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatWatermark
        ActivationState.INACTIVE -> semanticColors.inactiveWatermark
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

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                onClick(label = clickLabel, action = null)
            },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(cornerRadius))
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
                        color = semanticColors.heroTitle,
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
                    color = semanticColors.heroSubtitle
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
                            color = semanticColors.heroMeta,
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
    val cornerRadius = uiStyle.cardCornerRadius()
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

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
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

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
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

@Composable
private fun EmptyLogsCard(modifier: Modifier = Modifier) {
    val uiStyle = LocalUiStyle.current
    val cornerRadius = uiStyle.cardCornerRadius()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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

@Composable
private fun RewriteLogCard(
    log: RewriteLogEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isAcceleratorDarkTheme()
    val uiStyle = LocalUiStyle.current
    val semanticColors = acceleratorSemanticColors()
    val cornerRadius = uiStyle.itemCornerRadius()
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

    Card(
        onClick = {
            onClick()
            copyResetJob?.cancel()
            copied = true
            copyResetJob = scope.launch {
                delay(2000L)
                copied = false
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                onClick(label = copyClickLabel, action = null)
            },
        shape = RoundedCornerShape(cornerRadius),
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
                        .clip(RoundedCornerShape(6.dp))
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
