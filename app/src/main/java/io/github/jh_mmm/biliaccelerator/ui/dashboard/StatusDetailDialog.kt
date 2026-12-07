package io.github.jh_mmm.biliaccelerator.ui.dashboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.core.BiliAcceleratorCore
import io.github.jh_mmm.biliaccelerator.core.StatsManager
import io.github.jh_mmm.biliaccelerator.core.StatsSnapshot
import io.github.jh_mmm.biliaccelerator.hook.HookStatusTracker
import io.github.jh_mmm.biliaccelerator.provider.XposedServiceProvider
import io.github.jh_mmm.biliaccelerator.ui.MainActivity
import io.github.jh_mmm.biliaccelerator.ui.MainActivity.ActivationState
import io.github.jh_mmm.biliaccelerator.ui.theme.acceleratorSemanticColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.extra.WindowDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Report
import top.yukonga.miuix.kmp.icon.extended.Timer
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

private fun restartApplicationProcess(context: Context) {
    val launchComponent = context.packageManager
        .getLaunchIntentForPackage(context.packageName)
        ?.component
    if (launchComponent != null) {
        val restartIntent = Intent.makeRestartActivityTask(launchComponent)
        runCatching { context.startActivity(restartIntent) }
        Runtime.getRuntime().exit(0)
    } else {
        (context as? Activity)?.finishAffinity()
        Process.killProcess(Process.myPid())
    }
}

private data class StatusDialogDisplayData(
    val state: ActivationState,
    val statusDescription: String,
    val frameworkSummary: String,
    val hookReport: String,
    val needsRestartAction: Boolean
)

private fun buildStatusDialogDisplayData(
    context: Context,
    state: ActivationState,
    snapshot: StatsSnapshot
): StatusDialogDisplayData {
    val hookReport = HookStatusTracker.formatReport(
        snapshot.hookStatus.ifEmpty { HookStatusTracker.getSnapshot() }
    )
    val isServiceBound = XposedServiceProvider.isServiceBound
    val isSelfInjected = MainActivity.isModuleActive() ||
        StatsManager.isFrameworkSelfInjected ||
        snapshot.isFrameworkActivated

    val now = System.currentTimeMillis()
    val hasRecentHeartbeat = snapshot.lastHeartbeatTimestamp > 0L &&
        (now - snapshot.lastHeartbeatTimestamp) in 0..MainActivity.DEFAULT_HEARTBEAT_THRESHOLD_MS

    val lastHbDesc = if (snapshot.lastHeartbeatTimestamp > 0L) {
        val formatted = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(snapshot.lastHeartbeatTimestamp),
            ZoneId.systemDefault()
        ).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        if (hasRecentHeartbeat) {
            context.getString(R.string.diag_hb_active_format, formatted)
        } else {
            context.getString(R.string.diag_hb_offline_format, formatted)
        }
    } else {
        context.getString(R.string.diag_hb_none)
    }

    val needsRestartAction = state == ActivationState.INACTIVE && !isServiceBound
    val clientPkg = snapshot.clientPackage
    val versionFallback = context.getString(R.string.diag_version_ready)
    val defaultClientName = context.getString(R.string.diag_default_client_name)

    val statusDescription = when (state) {
        ActivationState.ACTIVE_EFFECTIVE -> context.getString(
            R.string.diag_desc_effective_format,
            snapshot.totalRewrites
        )
        ActivationState.ACTIVE_HEARTBEAT -> {
            val clientName = if (!clientPkg.isNullOrEmpty()) {
                "$clientPkg (v${snapshot.clientVersion ?: versionFallback})"
            } else if (snapshot.hasTargetScope) {
                snapshot.frameworkScope
                    .filter { BiliAcceleratorCore.isTargetPackage(it) }
                    .joinToString(", ")
            } else {
                defaultClientName
            }
            context.getString(R.string.diag_desc_heartbeat_format, clientName)
        }
        ActivationState.INACTIVE -> {
            if (isServiceBound && snapshot.hasQueriedScope && !snapshot.hasTargetScope) {
                val scopeListDesc = if (snapshot.frameworkScope.isEmpty()) {
                    context.getString(R.string.diag_scope_empty_hint)
                } else {
                    context.getString(
                        R.string.diag_scope_checked_hint_format,
                        snapshot.frameworkScope.joinToString(", ")
                    )
                }
                context.getString(R.string.diag_inactive_no_scope_guide_format, scopeListDesc)
            } else {
                context.getString(R.string.diag_inactive_not_bound_guide)
            }
        }
    }

    val frameworkDesc = when {
        isSelfInjected -> context.getString(R.string.diag_fw_self_injected)
        isServiceBound -> context.getString(R.string.diag_fw_service_bound)
        hasRecentHeartbeat && !clientPkg.isNullOrEmpty() -> context.getString(
            R.string.diag_fw_heartbeat_format,
            clientPkg
        )
        snapshot.lastHeartbeatTimestamp > 0L -> context.getString(
            R.string.diag_fw_offline_format,
            lastHbDesc
        )
        else -> context.getString(R.string.diag_fw_disconnected)
    }
    val scopeDesc = if (snapshot.hasQueriedScope) {
        if (snapshot.frameworkScope.isEmpty()) {
            context.getString(R.string.diag_scope_none)
        } else {
            snapshot.frameworkScope.joinToString(", ")
        }
    } else {
        context.getString(R.string.diag_scope_pending)
    }
    val serviceBoundText = if (isServiceBound) {
        context.getString(R.string.diag_service_bound)
    } else {
        context.getString(R.string.diag_service_unbound)
    }
    val frameworkSummary = context.getString(
        R.string.diag_framework_summary_format,
        frameworkDesc,
        serviceBoundText,
        scopeDesc,
        lastHbDesc
    )

    return StatusDialogDisplayData(
        state = state,
        statusDescription = statusDescription,
        frameworkSummary = frameworkSummary,
        hookReport = hookReport,
        needsRestartAction = needsRestartAction
    )
}

@Composable
fun StatusDetailDialog(
    show: Boolean,
    state: ActivationState,
    snapshot: StatsSnapshot,
    onExportDiagnostic: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semanticColors = acceleratorSemanticColors()
    val scope = rememberCoroutineScope()
    var copiedReport by remember { mutableStateOf(false) }
    var copyResetJob by remember { mutableStateOf<Job?>(null) }

    // Lazily format diagnostic strings only while visible (retaining last data for exit animation)
    var cachedDisplayData by remember { mutableStateOf<StatusDialogDisplayData?>(null) }
    if (show) {
        cachedDisplayData = remember(state, snapshot) {
            buildStatusDialogDisplayData(context, state, snapshot)
        }
    }

    LaunchedEffect(show) {
        if (!show) {
            copyResetJob?.cancel()
            copiedReport = false
        }
    }

    val triggerCopy: () -> Unit = {
        onExportDiagnostic()
        copyResetJob?.cancel()
        copiedReport = true
        copyResetJob = scope.launch {
            delay(2000L)
            copiedReport = false
        }
    }

    WindowDialog(
        show = show,
        title = stringResource(R.string.title_status_detail),
        onDismissRequest = onDismiss
    ) {
        val displayData = cachedDisplayData ?: return@WindowDialog
        val statusColor = when (displayData.state) {
            ActivationState.ACTIVE_EFFECTIVE -> semanticColors.activeEffectiveBadgeText
            ActivationState.ACTIVE_HEARTBEAT -> semanticColors.activeHeartbeatBadgeText
            ActivationState.INACTIVE -> semanticColors.inactiveBadgeText
        }
        val miuixStatusIcon = when (displayData.state) {
            ActivationState.ACTIVE_EFFECTIVE -> MiuixIcons.Heavy.Ok
            ActivationState.ACTIVE_HEARTBEAT -> MiuixIcons.Regular.Timer
            ActivationState.INACTIVE -> MiuixIcons.Regular.Report
        }
        val copyButtonText = if (copiedReport) {
            stringResource(R.string.btn_copy_diag_done)
        } else {
            stringResource(R.string.btn_export_diag)
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiuixIcon(
                        imageVector = miuixStatusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    MiuixText(
                        text = when (displayData.state) {
                            ActivationState.ACTIVE_EFFECTIVE -> stringResource(R.string.diag_status_effective)
                            ActivationState.ACTIVE_HEARTBEAT -> stringResource(R.string.diag_status_heartbeat)
                            ActivationState.INACTIVE -> stringResource(R.string.diag_status_inactive)
                        },
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }

                Spacer(Modifier.height(6.dp))
                MiuixText(
                    text = displayData.statusDescription,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )

                Spacer(Modifier.height(12.dp))
                MiuixHorizontalDivider()
                Spacer(Modifier.height(12.dp))

                MiuixText(
                    text = stringResource(R.string.diag_section_framework),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                MiuixText(
                    text = displayData.frameworkSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )

                Spacer(Modifier.height(12.dp))
                MiuixHorizontalDivider()
                Spacer(Modifier.height(12.dp))

                MiuixText(
                    text = stringResource(R.string.diag_section_hook),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                MiuixText(
                    text = displayData.hookReport,
                    style = MiuixTheme.textStyles.footnote1.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            Spacer(Modifier.height(16.dp))

            if (displayData.needsRestartAction) {
                MiuixTextButton(
                    text = copyButtonText,
                    onClick = triggerCopy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                        }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiuixTextButton(
                        text = stringResource(R.string.dialog_close),
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                    MiuixTextButton(
                        text = stringResource(R.string.btn_restart_app_connect),
                        onClick = { restartApplicationProcess(context) },
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiuixTextButton(
                        text = copyButtonText,
                        onClick = triggerCopy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics {
                                liveRegion = LiveRegionMode.Polite
                            }
                    )
                    MiuixTextButton(
                        text = stringResource(R.string.dialog_ok),
                        onClick = onDismiss,
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }
            }
        }
    }
}
