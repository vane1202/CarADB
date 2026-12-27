package com.sky22333.skyadb.ui.performance

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.performance.CpuUsageSnapshot
import com.sky22333.skyadb.performance.MemorySnapshot
import com.sky22333.skyadb.performance.PerformanceComparison
import com.sky22333.skyadb.performance.ProcessEntry
import com.sky22333.skyadb.performance.ProcessSnapshot
import com.sky22333.skyadb.performance.StorageSnapshot
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import androidx.compose.ui.text.font.FontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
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
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = stringResource(R.string.perf_title),
            color = MiuixTheme.colorScheme.background,
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            actions = {
                if (uiState.snapshot != null) {
                    IconButton(onClick = onCopySummary, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = MiuixIcons.Copy,
                            contentDescription = stringResource(R.string.perf_copy_summary),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onSampleNow,
                    enabled = uiState.connected && !uiState.sampling,
                    modifier = Modifier.size(36.dp),
                ) {
                    if (uiState.sampling) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Refresh,
                            contentDescription = stringResource(R.string.perf_sample_now),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
        )

        if (!uiState.connected) {
            EmptyState(
                title = stringResource(R.string.perf_disconnected_title),
                message = stringResource(R.string.perf_disconnected_desc),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppDimens.ScreenPadding),
            )
            return@Column
        }

        val snapshot = uiState.snapshot
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppDimens.ScreenPadding,
                top = AppDimens.ScreenPadding,
                end = AppDimens.ScreenPadding,
                bottom = AppDimens.ScreenPadding + bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CarAdbCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val statusText = when {
                            uiState.isPausedInBackground -> stringResource(R.string.perf_polling_paused_bg)
                            uiState.isActivelyPolling -> stringResource(R.string.perf_polling_active, uiState.pollingIntervalSeconds)
                            else -> stringResource(R.string.perf_polling_paused_manual)
                        }
                        Text(
                            text = "${uiState.deviceName} · $statusText",
                            style = MiuixTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FlatButton(onClick = onTogglePolling, primary = !uiState.autoPollingEnabled) {
                                Text(
                                    stringResource(
                                        if (uiState.autoPollingEnabled) R.string.perf_pause_polling else R.string.perf_resume_polling,
                                    ),
                                )
                            }
                            FlatButton(onClick = onSampleNow, enabled = !uiState.sampling) {
                                Text(stringResource(R.string.perf_sample_now))
                            }
                            if (snapshot != null) {
                                FlatButton(onClick = onPinBaseline, primary = uiState.baseline == null) {
                                    Text(stringResource(R.string.perf_pin_baseline))
                                }
                            }
                            if (uiState.baseline != null) {
                                FlatButton(onClick = onClearBaseline) {
                                    Text(stringResource(R.string.perf_clear_baseline))
                                }
                            }
                        }
                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                        if (snapshot != null && snapshot.warnings.isNotEmpty()) {
                            Text(
                                text = snapshot.warnings.joinToString("；"),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            uiState.comparison?.let { cmp ->
                item {
                    ComparisonCard(comparison = cmp)
                }
            }

            snapshot?.cpu?.let { cpu ->
                item {
                    CpuCard(cpu = cpu)
                }
            }

            snapshot?.memory?.let { mem ->
                item {
                    MemoryCard(memory = mem)
                }
            }

            snapshot?.storage?.let { storage ->
                item {
                    StorageCard(storage = storage)
                }
            }

            snapshot?.processes?.let { proc ->
                item {
                    ProcessHeaderCard(processes = proc)
                }
                items(items = proc.topProcesses, key = { "${it.pid}-${it.name}" }) { entry ->
                    ProcessRowCard(entry = entry)
                }
            }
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
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(
                text = stringResource(R.string.perf_cpu_cores, cpu.coreCount?.toString() ?: stringResource(R.string.perf_not_provided)),
                style = MiuixTheme.textStyles.footnote1,
            )
            MetaLine(sampledAtMillis = cpu.sampledAtMillis, source = cpu.source)
        }
    }
}

@Composable
private fun MemoryCard(memory: MemorySnapshot) {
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
            )
            Text(
                text = stringResource(R.string.perf_mem_available, memory.availableKiB?.let(::formatMiB) ?: notProvided),
                style = MiuixTheme.textStyles.body2,
            )
            memory.freeKiB?.let { free ->
                Text(
                    text = stringResource(R.string.perf_mem_free, formatMiB(free)),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            MetaLine(sampledAtMillis = memory.sampledAtMillis, source = memory.source)
        }
    }
}

@Composable
private fun StorageCard(storage: StorageSnapshot) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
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
            )
            MetaLine(sampledAtMillis = storage.sampledAtMillis, source = storage.source)
        }
    }
}

@Composable
private fun ComparisonCard(comparison: PerformanceComparison) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(title = stringResource(R.string.perf_compare_title))
            Text(
                text = stringResource(
                    R.string.perf_compare_times,
                    formatClock(comparison.baseline.sampledAtMillis),
                    formatClock(comparison.current.sampledAtMillis),
                ),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            val cpuText = comparison.cpuDeltaPercent?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "--"
            val memText = comparison.availableMemoryDeltaKiB?.let { String.format(Locale.US, "%+d MB", it / 1024) } ?: "--"
            val procText = comparison.processCountDelta?.let { String.format(Locale.US, "%+d", it) } ?: "--"
            Text(stringResource(R.string.perf_compare_cpu, cpuText), style = MiuixTheme.textStyles.body2)
            Text(stringResource(R.string.perf_compare_mem, memText), style = MiuixTheme.textStyles.body2)
            Text(stringResource(R.string.perf_compare_proc, procText), style = MiuixTheme.textStyles.body2)

            if (comparison.topProcessChanges.isEmpty()) {
                Text(
                    text = stringResource(R.string.perf_compare_no_proc_diff),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                comparison.topProcessChanges.take(5).forEach { diff ->
                    val deltaMb = (diff.deltaRssKiB ?: 0L) / 1024.0
                    Text(
                        text = String.format(Locale.US, "• %s (PID %d): %+.1f MB", diff.name, diff.pid, deltaMb),
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProcessHeaderCard(processes: ProcessSnapshot) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeader(title = stringResource(R.string.perf_proc_title))
            Text(
                text = stringResource(R.string.perf_proc_count, processes.totalCount, processes.topProcesses.size),
                style = MiuixTheme.textStyles.body2,
            )
            MetaLine(sampledAtMillis = processes.sampledAtMillis, source = processes.source)
        }
    }
}

@Composable
private fun ProcessRowCard(entry: ProcessEntry) {
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = entry.name,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "PID ${entry.pid}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(
                text = formatMiB(entry.rssKiB),
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MetaLine(sampledAtMillis: Long, source: String) {
    Text(
        text = stringResource(R.string.perf_meta_format, formatClock(sampledAtMillis), source),
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
