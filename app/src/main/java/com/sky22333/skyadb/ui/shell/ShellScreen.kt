package com.sky22333.skyadb.ui.shell

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ai.AiDiagnosticRouter
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.CarAdbCommandBlock
import com.sky22333.skyadb.ui.components.CarAdbRiskBadge
import com.sky22333.skyadb.ui.components.CommandExecutionVisualState
import com.sky22333.skyadb.ui.components.HalcyonCompactTopBar
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ShellScreen(
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    viewModel: ShellViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipLabel = stringResource(R.string.shell_output_title)
    val copied = stringResource(R.string.command_result_copied)
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    ShellContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onBackClick = onBackClick,
        onGoConnectClick = onGoConnectClick,
        onCommandChanged = viewModel::onCommandChanged,
        onExecuteClick = {
            focus.clearFocus()
            keyboard?.hide()
            viewModel.onExecuteClick()
        },
        onHistoryCommandClick = viewModel::onHistoryCommandClick,
        onRefreshSummary = viewModel::refreshSummary,
        onReboot = {
            focus.clearFocus()
            keyboard?.hide()
            viewModel.onQuickCommand(it)
        },
        onCopy = { text ->
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(clipLabel, text)))
                Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
            }
        },
    )
}

@Composable
internal fun ShellContent(
    bottomPadding: Dp = 0.dp,
    uiState: ShellUiState,
    onBackClick: () -> Unit,
    onGoConnectClick: () -> Unit = {},
    onCommandChanged: (String) -> Unit,
    onExecuteClick: () -> Unit,
    onHistoryCommandClick: (String) -> Unit,
    onRefreshSummary: () -> Unit = {},
    onReboot: (String) -> Unit = {},
    onCopy: (String) -> Unit = {},
) {
    val colors = CarAdbTheme.colors
    val (pillText, pillFg, pillBg) = when {
        !uiState.connected -> Triple(
            stringResource(R.string.shell_status_offline),
            colors.onHeroSecondary,
            Color(0x249FB0C4),
        )
        uiState.fastboot -> Triple(
            stringResource(R.string.shell_status_fastboot),
            Color(0xFFF6C85F),
            Color(0x2AF2B636),
        )
        else -> Triple(
            stringResource(R.string.shell_status_adb),
            Color(0xFF4AE8BC),
            Color(0x2A00C896),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
            .testTag("shell_screen_root"),
    ) {
        HalcyonCompactTopBar(
            title = stringResource(if (uiState.fastboot) R.string.fastboot_console_title else R.string.shell_title),
            onBackClick = onBackClick,
            status = {
                HalcyonStatusPill(
                    text = pillText,
                    foregroundColor = pillFg,
                    backgroundColor = pillBg,
                )
            },
            actions = {
                if (uiState.output.isNotBlank()) {
                    HalcyonHeroIconButton(
                        onClick = { onCopy(uiState.output) },
                        modifier = Modifier.testTag("shell_top_copy_btn"),
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Copy,
                            contentDescription = stringResource(R.string.command_copy_result),
                            tint = colors.onHero,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            },
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val isWide = maxWidth >= 840.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 16.dp,
                            top = 12.dp,
                            end = 16.dp,
                            bottom = 12.dp + bottomPadding,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!uiState.connected) {
                            item(key = "shell_offline_wide") {
                                ShellOfflineBanner(onGoConnectClick = onGoConnectClick)
                            }
                        }
                        if (uiState.fastboot) {
                            item(key = "shell_fastboot_wide") {
                                HalcyonRecessedPanel(
                                    title = stringResource(R.string.fastboot_summary_title),
                                ) {
                                    CarAdbCard {
                                        FastbootControls(uiState, onRefreshSummary, onReboot, onCopy)
                                    }
                                }
                            }
                        }
                        item(key = "shell_input_wide") {
                            HalcyonRecessedPanel(title = stringResource(R.string.shell_command_input_title)) {
                                CarAdbCard {
                                    ShellCommandSection(
                                        uiState = uiState,
                                        onCommandChanged = onCommandChanged,
                                        onExecuteClick = onExecuteClick,
                                    )
                                }
                            }
                        }
                        item(key = "shell_history_wide") {
                            HalcyonRecessedPanel(title = stringResource(R.string.shell_history_title)) {
                                CarAdbCard {
                                    ShellHistorySection(
                                        history = uiState.history,
                                        onHistoryCommandClick = onHistoryCommandClick,
                                        showHeader = false,
                                    )
                                }
                            }
                        }
                    }

                    HalcyonRecessedPanel(
                        title = stringResource(R.string.shell_output_title),
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight(),
                    ) {
                        CarAdbCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            ShellOutputSection(
                                command = uiState.command,
                                output = uiState.output,
                                status = uiState.operationStatus,
                                onCopy = { onCopy(uiState.output) },
                                expandedHeight = true,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = 12.dp,
                        end = 12.dp,
                        bottom = AppDimens.ScreenPadding + bottomPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!uiState.connected) {
                        item(key = "shell_offline") {
                            ShellOfflineBanner(onGoConnectClick = onGoConnectClick)
                        }
                    }
                    if (uiState.fastboot) {
                        item(key = "shell_fastboot") {
                            HalcyonRecessedPanel(title = stringResource(R.string.fastboot_summary_title)) {
                                CarAdbCard {
                                    FastbootControls(uiState, onRefreshSummary, onReboot, onCopy)
                                }
                            }
                        }
                    }
                    item(key = "shell_command") {
                        HalcyonRecessedPanel(title = stringResource(R.string.shell_command_input_title)) {
                            CarAdbCard {
                                ShellCommandSection(
                                    uiState = uiState,
                                    onCommandChanged = onCommandChanged,
                                    onExecuteClick = onExecuteClick,
                                )
                            }
                        }
                    }
                    item(key = "shell_output") {
                        HalcyonRecessedPanel(title = stringResource(R.string.shell_output_title)) {
                            CarAdbCard {
                                ShellOutputSection(
                                    command = uiState.command,
                                    output = uiState.output,
                                    status = uiState.operationStatus,
                                    onCopy = { onCopy(uiState.output) },
                                    expandedHeight = false,
                                )
                            }
                        }
                    }
                    item(key = "shell_history") {
                        HalcyonRecessedPanel(title = stringResource(R.string.shell_history_title)) {
                            CarAdbCard {
                                ShellHistorySection(
                                    history = uiState.history,
                                    showHeader = false,
                                    onHistoryCommandClick = onHistoryCommandClick,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShellOfflineBanner(onGoConnectClick: () -> Unit) {
    val colors = CarAdbTheme.colors
    CarAdbCard(borderColor = colors.warning.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.shell_offline_notice),
                style = MiuixTheme.textStyles.footnote1,
                color = colors.text2,
                modifier = Modifier.weight(1f),
            )
            HalcyonPillButton(
                text = stringResource(R.string.halcyon_go_connect),
                onClick = onGoConnectClick,
                primary = true,
                modifier = Modifier.testTag("shell_offline_go_connect"),
            )
        }
    }
}

@Composable
private fun ShellCommandSection(
    uiState: ShellUiState,
    onCommandChanged: (String) -> Unit,
    onExecuteClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val risk = if (uiState.command.isNotBlank()) {
        AiDiagnosticRouter.classifyShellRisk(uiState.command).risk
    } else null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppDimens.CompactGap),
    ) {
        if (risk != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                CarAdbRiskBadge(level = risk)
            }
        }
        TextField(
            value = uiState.command,
            enabled = uiState.operationStatus !is OperationStatus.Running && !uiState.summaryLoading,
            onValueChange = onCommandChanged,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shell_command_input"),
            label = stringResource(if (uiState.fastboot) R.string.fastboot_console_title else R.string.shell_command_label),
            minLines = 1,
            maxLines = 4,
        )
        if (uiState.command.isBlank()) {
            Text(
                stringResource(if (uiState.fastboot) R.string.fastboot_command_placeholder else R.string.shell_command_placeholder),
                style = MiuixTheme.textStyles.footnote1,
                color = colors.text2,
            )
        }
        Text(
            stringResource(if (uiState.fastboot) R.string.fastboot_command_input_hint else R.string.adb_command_input_hint),
            style = MiuixTheme.textStyles.footnote1,
            color = colors.text3,
        )
        ShellStatusMessage(status = uiState.operationStatus)
        HalcyonPillButton(
            text = stringResource(R.string.action_execute),
            onClick = onExecuteClick,
            primary = true,
            enabled = uiState.executeEnabled && !uiState.summaryLoading && uiState.operationStatus !is OperationStatus.Running,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shell_execute_btn"),
        )
    }
}

@Composable
private fun ShellOutputSection(
    command: String,
    output: String,
    status: OperationStatus,
    onCopy: () -> Unit,
    expandedHeight: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (output.isBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.shell_no_output),
                    color = CarAdbTheme.colors.text2,
                    style = MiuixTheme.textStyles.footnote1,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onCopy,
                    enabled = false,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("shell_copy_btn"),
                ) {
                    Icon(
                        MiuixIcons.Copy,
                        stringResource(R.string.command_copy_result),
                    )
                }
            }
        } else {
            val risk = AiDiagnosticRouter.classifyShellRisk(command.ifBlank { "shell" }).risk
            val visualState = when (status) {
                is OperationStatus.Running -> CommandExecutionVisualState.RUNNING
                is OperationStatus.Failed -> if (status.text.contains("超时", ignoreCase = true) || status.text.contains("timeout", ignoreCase = true)) {
                    CommandExecutionVisualState.TIMEOUT
                } else {
                    CommandExecutionVisualState.DENIED
                }
                else -> CommandExecutionVisualState.SUCCESS
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(
                    onClick = onCopy,
                    enabled = true,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("shell_copy_btn"),
                ) {
                    Icon(
                        MiuixIcons.Copy,
                        stringResource(R.string.command_copy_result),
                    )
                }
            }
            SelectionContainer {
                CarAdbCommandBlock(
                    command = command.ifBlank { "adb shell" },
                    riskLevel = risk,
                    executionState = visualState,
                    outputLines = output.lines(),
                    isErrorOutput = status is OperationStatus.Failed,
                    modifier = Modifier
                        .testTag("shell_output_block")
                        .then(if (expandedHeight) Modifier.fillMaxWidth() else Modifier.heightIn(max = 360.dp))
                        .verticalScroll(rememberScrollState()),
                )
            }
        }
    }
}

@Composable
internal fun ShellHistorySection(
    history: List<String>,
    showHeader: Boolean = true,
    onHistoryCommandClick: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showHeader) {
            SectionHeader(title = stringResource(R.string.shell_history_title))
        }
        if (history.isEmpty()) {
            Text(
                stringResource(R.string.shell_no_history),
                color = colors.text2,
                style = MiuixTheme.textStyles.footnote1,
            )
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                history.forEach { command ->
                    val shape = RoundedCornerShape(AppDimens.ControlRadius)
                    Surface(
                        onClick = { onHistoryCommandClick(command) },
                        shape = shape,
                        color = colors.surface2,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .border(BorderStroke(1.dp, colors.border), shape),
                    ) {
                        Text(
                            text = command,
                            fontFamily = FontFamily.Monospace,
                            style = MiuixTheme.textStyles.footnote1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShellStatusMessage(status: OperationStatus) {
    when (status) {
        OperationStatus.Idle -> Unit
        is OperationStatus.Running ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(text = status.text, color = CarAdbTheme.colors.text2)
            }
        is OperationStatus.Success ->
            Text(text = status.text, color = CarAdbTheme.colors.accentText)
        is OperationStatus.Failed ->
            Text(
                text =
                    stringResource(
                        R.string.device_status_error_format,
                        status.text,
                        status.suggestion,
                    ),
                color = MiuixTheme.colorScheme.error,
            )
    }
}

@Preview(name = "Shell Empty", showBackground = true, widthDp = 390)
@Composable
private fun ShellContentEmptyPreview() {
    AdbManagerTheme {
        ShellContent(
            uiState = ShellUiState(),
            onBackClick = {},
            onCommandChanged = {},
            onExecuteClick = {},
            onHistoryCommandClick = {},
        )
    }
}

@Preview(name = "Shell Output", showBackground = true, widthDp = 390)
@Composable
private fun ShellContentOutputPreview() {
    AdbManagerTheme {
        ShellContent(
            uiState = ShellUiState(
                connected = true,
                command = "getprop ro.product.model",
                output = "Android TV",
                history = listOf("getprop ro.product.model", "wm size", "dumpsys battery"),
                operationStatus = OperationStatus.Success("Command finished (exit 0)"),
                executeEnabled = true,
            ),
            onBackClick = {},
            onCommandChanged = {},
            onExecuteClick = {},
            onHistoryCommandClick = {},
        )
    }
}
