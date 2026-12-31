package com.sky22333.skyadb.ui.performance

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.performance.CpuUsageSnapshot
import com.sky22333.skyadb.performance.MemorySnapshot
import com.sky22333.skyadb.performance.PerformanceComparison
import com.sky22333.skyadb.performance.ProcessEntry
import com.sky22333.skyadb.performance.ProcessSnapshot
import com.sky22333.skyadb.performance.StorageSnapshot
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.CarAdbRiskBadge
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.HalcyonCurvedHeroBackdrop
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonMetricRing
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusBarSpacer
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.device.DeviceConsoleMetrics
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PerformanceScreen(
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    viewModel: PerformanceViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val copiedToast = stringResource(R.string.perf_copied_summary)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setScreenActive(true)
                Lifecycle.Event.ON_STOP -> viewModel.setScreenActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setScreenActive(false)
        }
    }

    PerformanceContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onBackClick = onBackClick,
        onGoConnectClick = onGoConnectClick,
        onSampleNow = viewModel::sampleNow,
        onTogglePolling = viewModel::toggleAutoPolling,
        onPinBaseline = viewModel::pinBaseline,
        onClearBaseline = viewModel::clearBaseline,
        onCopySummary = {
            val text = viewModel.buildSummaryText() ?: return@PerformanceContent
            coroutineScope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("caradb-performance", text)))
                Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PerformanceContent(
    bottomPadding: Dp = 0.dp,
    uiState: PerformanceUiState,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    onSampleNow: () -> Unit,
    onTogglePolling: () -> Unit,
    onPinBaseline: () -> Unit,
    onClearBaseline: () -> Unit,
    onCopySummary: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val snapshot = uiState.snapshot

    val statusText = when {
        !uiState.connected -> stringResource(R.string.perf_offline_meta)
        !uiState.errorMessage.isNullOrBlank() && snapshot != null ->
            stringResource(R.string.perf_failed_last_sample, formatClock(snapshot.sampledAtMillis))
        uiState.isPausedInBackground -> stringResource(R.string.perf_polling_paused_bg)
        uiState.isActivelyPolling -> stringResource(R.string.perf_polling_active, uiState.pollingIntervalSeconds)
        snapshot != null -> stringResource(R.string.perf_paused_last_sample, formatClock(snapshot.sampledAtMillis))
        else -> stringResource(R.string.perf_polling_paused_manual)
    }

    val (pillFg, pillBg) = when {
        !uiState.connected -> colors.onHeroSecondary to Color(0x249FB0C4)
        !uiState.errorMessage.isNullOrBlank() -> Color(0xFFFF7A7A) to Color(0x2AD93B3B)
        uiState.isActivelyPolling -> Color(0xFF4AE8BC) to Color(0x2A00C896)
        else -> Color(0xFFF6C85F) to Color(0x2AF2B636)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        HalcyonStatusBarSpacer()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Curved Dark Halcyon Hero + Overlapping Control & Core Metrics Panel
            item(key = "perf_hero_and_controls") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HalcyonCurvedHeroBackdrop(height = if (uiState.connected) 196.dp else 164.dp)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    HalcyonHeroIconButton(onClick = onBackClick) {
                                        Icon(
                                            imageVector = MiuixIcons.Back,
                                            contentDescription = stringResource(R.string.action_back),
                                            tint = colors.onHero,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = if (uiState.connected) uiState.deviceName else stringResource(R.string.perf_title),
                                        color = colors.onHero,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (snapshot != null) {
                                        HalcyonHeroIconButton(onClick = onCopySummary) {
                                            Icon(
                                                imageVector = MiuixIcons.Copy,
                                                contentDescription = stringResource(R.string.perf_copy_summary),
                                                tint = colors.onHero,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                    HalcyonHeroIconButton(
                                        enabled = uiState.connected && !uiState.sampling,
                                        onClick = onSampleNow,
                                    ) {
                                        if (uiState.sampling) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = MiuixIcons.Refresh,
                                                contentDescription = stringResource(R.string.perf_sample_now),
                                                tint = colors.onHero.copy(alpha = if (uiState.connected) 1f else 0.4f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HalcyonStatusPill(
                                    text = statusText,
                                    foregroundColor = pillFg,
                                    backgroundColor = pillBg,
                                )
                                if (snapshot != null) {
                                    Text(
                                        text = formatClock(snapshot.sampledAtMillis),
                                        color = colors.onHeroSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }

                            if (uiState.connected) {
                                Text(
                                    text = stringResource(R.string.perf_hero_connected_desc),
                                    color = colors.onHeroSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (!uiState.connected) {
                            // Single merged, width-constrained offline prompt with Go to Connect action
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                HalcyonRecessedPanel(
                                    title = stringResource(R.string.perf_panel_telemetry),
                                    meta = stringResource(R.string.perf_offline_meta),
                                    modifier = Modifier.widthIn(max = 520.dp),
                                ) {
                                    CarAdbCard {
                                        EmptyState(
                                            title = stringResource(R.string.perf_disconnected_title),
                                            message = stringResource(R.string.perf_disconnected_desc),
                                            actionLabel = stringResource(R.string.halcyon_go_connect),
                                            onAction = onGoConnectClick,
                                            actionTestTag = "perf_offline_go_connect",
                                        )
                                    }
                                }
                            }
                        } else {
                            HalcyonRecessedPanel(
                                title = stringResource(R.string.perf_panel_telemetry),
                                meta = stringResource(R.string.halcyon_ro_badge),
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                val cardShape = RoundedCornerShape(AppDimens.CardRadius)
                                val insetShape = RoundedCornerShape(AppDimens.ControlRadius)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(cardShape)
                                        .background(colors.surface)
                                        .border(BorderStroke(1.dp, colors.border), cardShape),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                            .clip(insetShape)
                                            .background(Brush.verticalGradient(listOf(colors.insetTileTop, colors.insetTileBottom)))
                                            .border(BorderStroke(1.dp, colors.border), insetShape)
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = statusText,
                                                color = colors.text,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            CarAdbRiskBadge(level = CommandRisk.R0)
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            HalcyonPillButton(
                                                text = stringResource(
                                                    if (uiState.autoPollingEnabled) R.string.perf_pause_polling else R.string.perf_resume_polling,
                                                ),
                                                onClick = onTogglePolling,
                                                primary = !uiState.autoPollingEnabled,
                                            )
                                            HalcyonPillButton(
                                                text = stringResource(R.string.perf_sample_now),
                                                onClick = onSampleNow,
                                                enabled = !uiState.sampling,
                                            )
                                            if (snapshot != null) {
                                                HalcyonPillButton(
                                                    text = stringResource(R.string.perf_pin_baseline),
                                                    onClick = onPinBaseline,
                                                    primary = uiState.baseline == null,
                                                )
                                            }
                                            if (uiState.baseline != null) {
                                                HalcyonPillButton(
                                                    text = stringResource(R.string.perf_clear_baseline),
                                                    onClick = onClearBaseline,
                                                    danger = true,
                                                )
                                            }
                                        }

                                        if (!uiState.errorMessage.isNullOrBlank()) {
                                            Text(
                                                text = uiState.errorMessage,
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = colors.danger,
                                            )
                                        }
                                        if (snapshot != null && snapshot.warnings.isNotEmpty()) {
                                            Text(
                                                text = snapshot.warnings.joinToString("；"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = colors.warning,
                                            )
                                        }
                                    }

                                    // Shared Conic Rings (CPU + Memory + /data Storage)
                                    if (snapshot != null) {
                                        val cpuSummary = remember(snapshot.cpu) { DeviceConsoleMetrics.cpuRing(snapshot.cpu) }
                                        val memSummary = remember(snapshot.memory) { DeviceConsoleMetrics.performanceMemoryRing(snapshot.memory) }
                                        val storageSummary = remember(snapshot.storage) { DeviceConsoleMetrics.performanceStorageRing(snapshot.storage) }

                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
                                        ) {
                                            val threeAcross = maxWidth >= 600.dp
                                            val cpuTitle = stringResource(R.string.perf_cpu_title)
                                            val cpuPrimary = cpuSummary.usageLabel ?: "—"
                                            val cpuSecondary = cpuSummary.coreCount?.let {
                                                stringResource(R.string.home_cores_fmt, it)
                                            } ?: "—"

                                            val memTitle = stringResource(R.string.perf_mem_title)
                                            val memPrimary = memSummary.usedLabel?.let {
                                                stringResource(R.string.perf_mem_used_fmt, it)
                                            } ?: "—"
                                            val memSecondary = memSummary.availableLabel?.let {
                                                stringResource(R.string.perf_mem_avail_fmt, it)
                                            } ?: (memSummary.totalLabel?.let { stringResource(R.string.perf_mem_total_fmt, it) } ?: "—")

                                            val dataTitle = stringResource(R.string.perf_storage_title)
                                            val dataPrimary = storageSummary.usedLabel?.let {
                                                stringResource(R.string.perf_mem_used_fmt, it)
                                            } ?: "—"
                                            val dataSecondary = storageSummary.availableLabel?.let {
                                                stringResource(R.string.perf_mem_avail_fmt, it)
                                            } ?: "—"

                                            if (threeAcross) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    HalcyonMetricRing(
                                                        title = cpuTitle,
                                                        primaryText = cpuPrimary,
                                                        secondaryText = cpuSecondary,
                                                        fraction = cpuSummary.usedFraction,
                                                        dashedTrack = false,
                                                        accentPrimaryText = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    HalcyonMetricRing(
                                                        title = memTitle,
                                                        primaryText = memPrimary,
                                                        secondaryText = memSecondary,
                                                        fraction = memSummary.usedFraction,
                                                        dashedTrack = true,
                                                        accentPrimaryText = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    HalcyonMetricRing(
                                                        title = dataTitle,
                                                        primaryText = dataPrimary,
                                                        secondaryText = dataSecondary,
                                                        fraction = storageSummary.usedFraction,
                                                        dashedTrack = false,
                                                        accentPrimaryText = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            } else {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    ) {
                                                        HalcyonMetricRing(
                                                            title = cpuTitle,
                                                            primaryText = cpuPrimary,
                                                            secondaryText = cpuSecondary,
                                                            fraction = cpuSummary.usedFraction,
                                                            dashedTrack = false,
                                                            accentPrimaryText = true,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        HalcyonMetricRing(
                                                            title = memTitle,
                                                            primaryText = memPrimary,
                                                            secondaryText = memSecondary,
                                                            fraction = memSummary.usedFraction,
                                                            dashedTrack = true,
                                                            accentPrimaryText = true,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                    HalcyonMetricRing(
                                                        title = dataTitle,
                                                        primaryText = dataPrimary,
                                                        secondaryText = dataSecondary,
                                                        fraction = storageSummary.usedFraction,
                                                        dashedTrack = false,
                                                        accentPrimaryText = true,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                uiState.comparison?.let { cmp ->
                                    ComparisonCard(comparison = cmp)
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.connected && snapshot != null) {
                item(key = "perf_subsystems_and_processes") {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    ) {
                        val wide = maxWidth >= 840.dp && snapshot.processes != null
                        if (wide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                HalcyonRecessedPanel(
                                    title = stringResource(R.string.perf_panel_hardware),
                                    meta = stringResource(R.string.perf_panel_hardware_meta),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    HardwareSubsystemCards(snapshot = snapshot)
                                }
                                val proc = snapshot.processes
                                HalcyonRecessedPanel(
                                    title = stringResource(R.string.perf_proc_title),
                                    meta = stringResource(R.string.perf_proc_meta, proc.totalCount, proc.topProcesses.size),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    ProcessListCard(processes = proc)
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                HalcyonRecessedPanel(
                                    title = stringResource(R.string.perf_panel_hardware),
                                    meta = stringResource(R.string.perf_panel_hardware_meta),
                                ) {
                                    HardwareSubsystemCards(snapshot = snapshot)
                                }
                                snapshot.processes?.let { proc ->
                                    HalcyonRecessedPanel(
                                        title = stringResource(R.string.perf_proc_title),
                                        meta = stringResource(R.string.perf_proc_meta, proc.totalCount, proc.topProcesses.size),
                                    ) {
                                        ProcessListCard(processes = proc)
                                    }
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
private fun HardwareSubsystemCards(snapshot: com.sky22333.skyadb.performance.PerformanceSnapshot) {
    if (snapshot.cpu != null) {
        CpuCard(cpu = snapshot.cpu)
    } else {
        MissingMetricCard(
            title = stringResource(R.string.perf_cpu_title),
            reason = stringResource(R.string.perf_metric_missing_cpu),
        )
    }
    if (snapshot.memory != null) {
        MemoryCard(memory = snapshot.memory)
    } else {
        MissingMetricCard(
            title = stringResource(R.string.perf_mem_title),
            reason = stringResource(R.string.perf_metric_missing_mem),
        )
    }
    if (snapshot.storage != null) {
        StorageCard(storage = snapshot.storage)
    } else {
        MissingMetricCard(
            title = stringResource(R.string.perf_storage_title),
            reason = stringResource(R.string.perf_metric_missing_storage),
        )
    }
}

@Composable
private fun MissingMetricCard(title: String, reason: String) {
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeader(title = title)
            Text(
                text = reason,
                style = MiuixTheme.textStyles.footnote1,
                color = CarAdbTheme.colors.text2,
            )
        }
    }
}

@Composable
private fun CpuCard(cpu: CpuUsageSnapshot) {
    val dsColors = CarAdbTheme.colors
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.perf_cpu_title))
            if (cpu.usagePercent != null) {
                Text(
                    text = String.format(Locale.US, "%.1f%%", cpu.usagePercent),
                    color = dsColors.accentText,
                    fontFamily = FontFamily.Monospace,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                )
                LinearProgressIndicator(
                    progress = (cpu.usagePercent / 100.0).toFloat().coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = stringResource(R.string.perf_cpu_waiting),
                    style = MiuixTheme.textStyles.body2,
                    color = dsColors.text2,
                )
            }
            Text(
                text = stringResource(R.string.perf_cpu_cores, cpu.coreCount?.toString() ?: stringResource(R.string.perf_not_provided)),
                style = MiuixTheme.textStyles.footnote1,
                fontFamily = FontFamily.Monospace,
                color = dsColors.text2,
            )
            MetaLine(sampledAtMillis = cpu.sampledAtMillis, source = cpu.source)
        }
    }
}

@Composable
private fun MemoryCard(memory: MemorySnapshot) {
    val colors = CarAdbTheme.colors
    val notProvided = stringResource(R.string.perf_not_provided)
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.perf_mem_title))
            val total = memory.totalKiB
            val used = memory.usedKiB
            if (total != null && total > 0L && used != null) {
                LinearProgressIndicator(
                    progress = (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = stringResource(R.string.perf_mem_total, memory.totalKiB?.let(DeviceConsoleMetrics::formatMiBOrGiB) ?: notProvided),
                style = MiuixTheme.textStyles.body2,
                fontFamily = FontFamily.Monospace,
            )
            if (used != null) {
                Text(
                    text = stringResource(R.string.perf_mem_used_fmt, DeviceConsoleMetrics.formatMiBOrGiB(used)),
                    style = MiuixTheme.textStyles.body2,
                    fontFamily = FontFamily.Monospace,
                    color = colors.accentText,
                )
            }
            Text(
                text = stringResource(R.string.perf_mem_available, memory.availableKiB?.let(DeviceConsoleMetrics::formatMiBOrGiB) ?: notProvided),
                style = MiuixTheme.textStyles.body2,
                fontFamily = FontFamily.Monospace,
            )
            memory.freeKiB?.let { free ->
                Text(
                    text = stringResource(R.string.perf_mem_free, DeviceConsoleMetrics.formatMiBOrGiB(free)),
                    style = MiuixTheme.textStyles.footnote1,
                    fontFamily = FontFamily.Monospace,
                    color = colors.text2,
                )
            }
            MetaLine(sampledAtMillis = memory.sampledAtMillis, source = memory.source)
        }
    }
}

@Composable
private fun StorageCard(storage: StorageSnapshot) {
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.perf_storage_title))
            if (storage.totalKiB > 0L) {
                LinearProgressIndicator(
                    progress = (storage.usedKiB.toDouble() / storage.totalKiB.toDouble()).toFloat().coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = stringResource(
                    R.string.perf_storage_detail,
                    DeviceConsoleMetrics.formatMiBOrGiB(storage.usedKiB),
                    DeviceConsoleMetrics.formatMiBOrGiB(storage.totalKiB),
                    DeviceConsoleMetrics.formatMiBOrGiB(storage.availableKiB),
                ),
                style = MiuixTheme.textStyles.body2,
                fontFamily = FontFamily.Monospace,
            )
            MetaLine(sampledAtMillis = storage.sampledAtMillis, source = storage.source)
        }
    }
}

@Composable
private fun ComparisonCard(comparison: PerformanceComparison) {
    val colors = CarAdbTheme.colors
    CarAdbCard(borderColor = colors.accent.copy(alpha = 0.45f)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.perf_compare_title))
            Text(
                text = stringResource(
                    R.string.perf_compare_times,
                    formatClock(comparison.baseline.sampledAtMillis),
                    formatClock(comparison.current.sampledAtMillis),
                ),
                style = MiuixTheme.textStyles.footnote1,
                fontFamily = FontFamily.Monospace,
                color = colors.text2,
            )
            val cpuText = comparison.cpuDeltaPercent?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "—"
            val memText = comparison.availableMemoryDeltaKiB?.let { String.format(Locale.US, "%+d MB", it / 1024) } ?: "—"
            val procText = comparison.processCountDelta?.let { String.format(Locale.US, "%+d", it) } ?: "—"
            Text(stringResource(R.string.perf_compare_cpu, cpuText), style = MiuixTheme.textStyles.body2, fontFamily = FontFamily.Monospace)
            Text(stringResource(R.string.perf_compare_mem, memText), style = MiuixTheme.textStyles.body2, fontFamily = FontFamily.Monospace)
            Text(stringResource(R.string.perf_compare_proc, procText), style = MiuixTheme.textStyles.body2, fontFamily = FontFamily.Monospace)

            if (comparison.topProcessChanges.isEmpty()) {
                Text(
                    text = stringResource(R.string.perf_compare_no_proc_diff),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.text2,
                )
            } else {
                comparison.topProcessChanges.take(5).forEach { diff ->
                    val deltaMb = (diff.deltaRssKiB ?: 0L) / 1024.0
                    Text(
                        text = String.format(Locale.US, "• %s (PID %d): %+.1f MB", diff.name, diff.pid, deltaMb),
                        style = MiuixTheme.textStyles.footnote1,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProcessListCard(processes: ProcessSnapshot) {
    val colors = CarAdbTheme.colors
    CarAdbCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.perf_proc_count, processes.totalCount, processes.topProcesses.size),
                style = MiuixTheme.textStyles.body2,
                color = colors.text2,
            )
            MetaLine(sampledAtMillis = processes.sampledAtMillis, source = processes.source)
            if (processes.topProcesses.isNotEmpty()) {
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                processes.topProcesses.forEachIndexed { idx, entry ->
                    ProcessRow(entry = entry)
                    if (idx < processes.topProcesses.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessRow(entry: ProcessEntry) {
    val colors = CarAdbTheme.colors
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedToast = stringResource(R.string.device_console_spec_copied, "PID ${entry.pid}", entry.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("process", "${entry.name} (PID ${entry.pid})")))
                    Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                }
            }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = entry.name,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "PID ${entry.pid}",
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                color = colors.text3,
            )
        }
        Text(
            text = DeviceConsoleMetrics.formatMiBOrGiB(entry.rssKiB),
            fontSize = 12.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = colors.text,
        )
    }
}

@Composable
private fun MetaLine(sampledAtMillis: Long, source: String) {
    Text(
        text = stringResource(R.string.perf_meta_format, formatClock(sampledAtMillis), source),
        style = MiuixTheme.textStyles.footnote1,
        fontFamily = FontFamily.Monospace,
        color = CarAdbTheme.colors.text3,
    )
}

private fun formatClock(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}
