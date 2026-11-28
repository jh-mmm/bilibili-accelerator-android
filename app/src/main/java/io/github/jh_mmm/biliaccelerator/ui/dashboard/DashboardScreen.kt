package io.github.jh_mmm.biliaccelerator.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import io.github.jh_mmm.biliaccelerator.ui.theme.itemCornerRadius
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    onExportDiagnostic: () -> Unit = {},
    onLogClick: (RewriteLogEntry) -> Unit = {},
    uposEntries: List<String> = emptyList(),
    uposValues: List<String> = emptyList(),
    bottomContentPadding: Dp = 80.dp,
    bottomBarScrollConnection: NestedScrollConnection? = null
) {
    var showStatusDialog by rememberSaveable { mutableStateOf(false) }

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
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "刷新",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) { pagePadding, scrollBehavior ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pagePadding)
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
                    onClick = { showStatusDialog = true }
                )
            }

            // 2. Metrics Grid (2x3)
            item(key = "stats-grid") {
                RuntimeStatsGrid(snapshot = snapshot)
            }

            // 3. Process Progress & Summary Card
            item(key = "runtime-details") {
                RuntimeDetailsCard(
                    snapshot = snapshot,
                    config = config,
                    uposEntries = uposEntries,
                    uposValues = uposValues
                )
            }

            // 4. Section Header for Logs
            item(key = "logs-header") {
                SectionHeader(
                    title = stringResource(R.string.title_recent_logs),
                    count = snapshot.recentLogs.size
                )
            }

            // 5. Logs Stream or Empty Card
            if (snapshot.recentLogs.isEmpty()) {
                item(key = "empty-logs") {
                    EmptyLogsCard()
                }
            } else {
                items(
                    items = snapshot.recentLogs,
                    key = { log -> logItemKey(log) }
                ) { logItem ->
                    RewriteLogCard(
                        log = logItem,
                        onClick = { onLogClick(logItem) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RuntimeStatusCard(
    state: ActivationState,
    snapshot: StatsSnapshot,
    onClick: () -> Unit
) {
    val dark = isAcceleratorDarkTheme()
    val semanticColors = acceleratorSemanticColors()
    val uiStyle = LocalUiStyle.current
    val cornerRadius = uiStyle.heroCornerRadius()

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
        ActivationState.ACTIVE_EFFECTIVE -> "运行正常"
        ActivationState.ACTIVE_HEARTBEAT -> "等待拦截"
        ActivationState.INACTIVE -> "模块未激活"
    }

    val now = System.currentTimeMillis()
    val hasRecentHeartbeat = snapshot.lastHeartbeatTimestamp > 0L &&
        (now - snapshot.lastHeartbeatTimestamp) in 0..MainActivity.DEFAULT_HEARTBEAT_THRESHOLD_MS

    val summary = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> "视频流原生加速与 PCDN 过滤已生效"
        ActivationState.ACTIVE_HEARTBEAT -> if (hasRecentHeartbeat && !snapshot.clientPackage.isNullOrEmpty()) {
            "已连接 ${snapshot.clientPackage} · 播放视频即可加速"
        } else if (!snapshot.clientPackage.isNullOrEmpty()) {
            "已连接 ${snapshot.clientPackage} · 处于等待拦截状态"
        } else {
            "LSPosed 模块就绪 · 处于等待拦截状态"
        }
        ActivationState.INACTIVE -> if (snapshot.hasQueriedScope && !snapshot.hasTargetScope) {
            "模块已连接 · 但作用域未勾选哔哩哔哩"
        } else {
            "未检测到框架激活或通信，点击查看排查指引"
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                role = Role.Button,
                onClickLabel = "查看模块状态与诊断详情",
                onClick = onClick
            ),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(cornerRadius))
        ) {
            // Background decorative watermark icon
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 35.dp, y = 30.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                Icon(
                    imageVector = when (state) {
                        ActivationState.ACTIVE_EFFECTIVE -> Icons.Rounded.CheckCircleOutline
                        ActivationState.ACTIVE_HEARTBEAT -> Icons.Outlined.Check
                        ActivationState.INACTIVE -> Icons.Default.Warning
                    },
                    contentDescription = null,
                    modifier = Modifier.size(150.dp),
                    tint = watermarkColor.copy(alpha = if (dark) 0.18f else 0.14f)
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
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = semanticColors.heroTitle
                    )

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
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = summary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = semanticColors.heroSubtitle,
                    lineHeight = 18.sp
                )

                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "已拦截 ${snapshot.pcdnBlocked} 次 PCDN · 已规避 ${snapshot.avoidedHosts.size} 个慢速节点",
                        style = LocalTextStyle.current.copy(
                            fontSize = 12.sp,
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
                            text = "诊断详情",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeTextColor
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

@Composable
private fun RuntimeStatsGrid(snapshot: StatsSnapshot) {
    val semanticColors = acceleratorSemanticColors()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                value = snapshot.totalRewrites.toString(),
                label = "总重定向次数",
                valueColor = semanticColors.brandMetric,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                value = snapshot.pcdnBlocked.toString(),
                label = "PCDN 拦截次数",
                valueColor = semanticColors.pcdn,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                value = snapshot.mcdnProxied.toString(),
                label = "MCDN 代理次数",
                valueColor = semanticColors.mcdn,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                value = snapshot.avoidedHosts.size.toString(),
                label = "已规避慢速节点",
                valueColor = semanticColors.upos,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                value = snapshot.btrTotalChunks.toString(),
                label = "BTR 并发分片",
                valueColor = semanticColors.btr,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                value = formatBytes(snapshot.btrTotalBytes),
                label = "BTR 并发流量",
                valueColor = semanticColors.brandMetric,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RuntimeDetailsCard(
    snapshot: StatsSnapshot,
    config: AcceleratorConfig,
    uposEntries: List<String>,
    uposValues: List<String>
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
        "等待建立"
    }

    val uposName = resolveUposDisplayName(config.targetHost, uposEntries, uposValues)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                    text = "调度处理概览",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "心跳: $lastHeartbeatFormatted",
                    style = LocalTextStyle.current.copy(
                        fontSize = 12.sp,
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
                                label = "总请求数",
                                value = snapshot.totalRequests.toString(),
                                isNumeric = true,
                                modifier = Modifier.weight(1f)
                            )
                            MetricColumn(
                                label = "首选 UPOS",
                                value = uposName,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricColumn(
                                label = "PCDN 拦截",
                                value = if (config.blockPcdn) "已开启" else "已关闭",
                                modifier = Modifier.weight(1f)
                            )
                            MetricColumn(
                                label = "MCDN 代理",
                                value = if (config.proxyMcdn) "已开启" else "已关闭",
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
                            label = "总请求数",
                            value = snapshot.totalRequests.toString(),
                            isNumeric = true,
                            modifier = Modifier.weight(0.9f)
                        )
                        MetricColumn(
                            label = "首选 UPOS",
                            value = uposName,
                            modifier = Modifier.weight(1.3f)
                        )
                        MetricColumn(
                            label = "PCDN 拦截",
                            value = if (config.blockPcdn) "已开启" else "已关闭",
                            modifier = Modifier.weight(0.9f)
                        )
                        MetricColumn(
                            label = "MCDN 代理",
                            value = if (config.proxyMcdn) "已开启" else "已关闭",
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
        Text(
            text = value,
            style = LocalTextStyle.current.copy(
                fontSize = if (value.length > 6) 13.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontFeatureSettings = if (isNumeric) "tnum" else null
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = "$count 条",
            style = LocalTextStyle.current.copy(
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun EmptyLogsCard() {
    val uiStyle = LocalUiStyle.current
    val cornerRadius = uiStyle.cardCornerRadius()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "暂无加速拦截日志",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "在哔哩哔哩中播放视频后将实时在此处展示重写记录",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RewriteLogCard(
    log: RewriteLogEntry,
    onClick: () -> Unit
) {
    val uiStyle = LocalUiStyle.current
    val semanticColors = acceleratorSemanticColors()
    val cornerRadius = uiStyle.itemCornerRadius()
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    var copyResetJob by remember { mutableStateOf<Job?>(null) }

    val (tagLabel, tagColor) = when {
        log.reason.contains("熔断") || log.reason.contains("failover") -> "BTR 熔断" to semanticColors.btrFailover
        log.isBtr || log.reason.contains("BTR") -> "BTR 并发" to semanticColors.btr
        log.reason.contains("moss") -> "Moss 优化" to semanticColors.moss
        log.reason.contains("live") -> "直播优化" to semanticColors.sched
        log.reason.contains("akamai") -> "Akamai" to semanticColors.upos
        log.reason.contains("source") -> "线路调度" to semanticColors.sched
        log.isPcdn -> "PCDN 阻断" to semanticColors.pcdn
        log.isMcdn -> "MCDN 代理" to semanticColors.mcdn
        else -> "UPOS 重定向" to semanticColors.upos
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                role = Role.Button,
                onClickLabel = "复制拦截日志详情",
                onClick = {
                    onClick()
                    copyResetJob?.cancel()
                    copied = true
                    copyResetJob = scope.launch {
                        delay(2000L)
                        copied = false
                    }
                }
            ),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                        .background(tagColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = tagLabel,
                        fontSize = 11.sp,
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
                        style = LocalTextStyle.current.copy(
                            fontSize = 11.sp,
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
                                text = "已复制",
                                fontSize = 11.sp,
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
                    text = "原域名: ",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = log.originalHost,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "重定向: ",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = log.targetHost,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "触发策略: ${log.reason}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
