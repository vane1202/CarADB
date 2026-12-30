package com.sky22333.skyadb.ui.performance

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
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
    onSampleNow: () -> Unit,
    onTogglePolling: () -> Unit,
    onPinBaseline: () -> Unit,
    onClearBaseline: () -> Unit,
    onCopySummary: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val snapshot = uiState.snapshot

    val statusText = when {
        !uiState.connected -> stringResource(R.string.perf_disconnected_title)
        uiState.isPausedInBackground -> stringResource(R.string.perf_polling_paused_bg)
        uiState.isActivelyPolling -> stringResource(R.string.perf_polling_active, uiState.pollingIntervalSeconds)
        else -> stringResource(R.string.perf_polling_paused_manual)
    }

    val (pillFg, pillBg) = when {
        !uiState.connected -> colors.onHeroSecondary to Color(0x249FB0C4)
        uiState.isActivelyPolling -> Color(0xFF4AE8BC) to Color(0x2A00C896)
        else -> Color(0xFFF6C85F) to Color(0x2AF2B636)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Curved Dark Halcyon Hero + Overlapping Control & Core Metrics Panel
        item(key = "perf_hero_and_controls") {
            Box(modifier = Modifier.fillMaxWidth()) {
                HalcyonCurvedHeroBackdrop(height = 248.dp)

                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                    text = stringResource(R.string.perf_title),
                                    color = colors.onHeroSecondary,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (uiState.connected) uiState.deviceName else stringResource(R.string.perf_title),
                                color = colors.onHero,
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (uiState.connected) {
                                    "CPU · 内存 · 存储 · Top 进程实时只读探针"
                                } else {
                                    stringResource(R.string.perf_disconnected_desc)
                                },
                                color = colors.onHeroSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    HalcyonRecessedPanel(
                        title = "实时遥测与采样控制",
                        meta = if (uiState.connected) "R0 只读" else "未连接",
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        if (!uiState.connected) {
                            CarAdbCard {
                                EmptyState(
                                    title = stringResource(R.string.perf_disconnected_title),
                                    message = stringResource(R.string.perf_disconnected_desc),
                                )
                            }
                        } else {
                            // Control + Dual Conic Rings Card
                            val cardShape = RoundedCornerShape(AppDimens.CardRadius)
                            val insetShape = RoundedCornerShape(AppDimens.ControlRadius)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(colors.surface)
                                    .border(BorderStroke(1.dp, colors.border), cardShape),
                            ) {
                                // Inset Control Tile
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
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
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

                                // Dual Rings Row (CPU Load + Memory Usage)
                                if (snapshot != null && (snapshot.cpu != null || snapshot.memory != null)) {
                                    val cpuFrac = snapshot.cpu?.usagePercent?.let { (it / 100.0).toFloat().coerceIn(0f, 1f) }
                                    val cpuMain = snapshot.cpu?.usagePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--"
                                    val cpuSub = snapshot.cpu?.coreCount?.let { "$it 核" } ?: "--"

                                    val memTotal = snapshot.memory?.totalKiB
                                    val memUsed = snapshot.memory?.usedKiB
                                    val memFrac = if (memTotal != null && memTotal > 0L && memUsed != null) {
                                        (memUsed.toDouble() / memTotal.toDouble()).toFloat().coerceIn(0f, 1f)
                                    } else null
                                    val memMain = snapshot.memory?.availableKiB?.let { "${formatMiB(it)} 可用" } ?: "--"
                                    val memSub = memTotal?.let { "${formatMiB(it)} 总计" } ?: "--"

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        PerfRingMetric(
                                            title = stringResource(R.string.perf_cpu_title),
                                            primaryText = cpuMain,
                                            secondaryText = cpuSub,
                                            fraction = cpuFrac,
                                            dashed = false,
                                            modifier = Modifier.weight(1f),
                                        )
                                        PerfRingMetric(
                                            title = stringResource(R.string.perf_mem_title),
                                            primaryText = memMain,
                                            secondaryText = memSub,
                                            fraction = memFrac,
                                            dashed = true,
                                            modifier = Modifier.weight(1f),
                                        )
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
            // 2. Detailed Hardware Telemetry Panel (CPU / Memory / Storage)
            item(key = "perf_hardware_cards") {
                HalcyonRecessedPanel(
                    title = "硬件子系统明细",
                    meta = "CPU · 内存 · 存储",
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    snapshot.cpu?.let { CpuCard(cpu = it) }
                    snapshot.memory?.let { MemoryCard(memory = it) }
                    snapshot.storage?.let { StorageCard(storage = it) }
                }
            }

            // 3. Top Processes Panel
            snapshot.processes?.let { proc ->
                item(key = "perf_processes") {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.perf_proc_title),
                        meta = "${proc.totalCount} 进程 · Top ${proc.topProcesses.size}",
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        ProcessListCard(processes = proc)
                    }
                }
            }
        }
    }
}

@Composable
private fun PerfRingMetric(
    title: String,
    primaryText: String,
    secondaryText: String,
    fraction: Float?,
    dashed: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(50.dp)) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = colors.border,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(
                    width = strokePx,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null,
                ),
            )
            if (fraction != null && fraction > 0f) {
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = primaryText,
                color = colors.accentText,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = secondaryText,
                color = colors.text3,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                text = stringResource(R.string.perf_mem_total, memory.totalKiB?.let(::formatMiB) ?: notProvided),
                style = MiuixTheme.textStyles.body2,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = stringResource(R.string.perf_mem_available, memory.availableKiB?.let(::formatMiB) ?: notProvided),
                style = MiuixTheme.textStyles.body2,
                fontFamily = FontFamily.Monospace,
            )
            memory.freeKiB?.let { free ->
                Text(
                    text = stringResource(R.string.perf_mem_free, formatMiB(free)),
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
            LinearProgressIndicator(
                progress = (storage.usedKiB.toDouble() / storage.totalKiB.toDouble()).toFloat().coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(
                    R.string.perf_storage_detail,
                    formatMiB(storage.usedKiB),
                    formatMiB(storage.totalKiB),
                    formatMiB(storage.availableKiB),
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
            val cpuText = comparison.cpuDeltaPercent?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "--"
            val memText = comparison.availableMemoryDeltaKiB?.let { String.format(Locale.US, "%+d MB", it / 1024) } ?: "--"
            val procText = comparison.processCountDelta?.let { String.format(Locale.US, "%+d", it) } ?: "--"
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
                        maxLines = 1,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
                maxLines = 1,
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
            text = formatMiB(entry.rssKiB),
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

private fun formatMiB(kib: Long): String {
    val mib = kib / 1024.0
    return if (mib >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mib / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mib)
    }
}

private fun formatClock(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
}
