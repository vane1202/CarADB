package com.sky22333.skyadb.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class CommandExecutionVisualState {
    SUCCESS,
    RUNNING,
    DENIED,
    TIMEOUT,
    PENDING,
}

@Composable
fun CarAdbCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.CardRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, borderColor ?: colors.border), shape)
            .padding(AppDimens.ScreenPadding),
        content = content,
    )
}

@Composable
fun CarAdbLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    primaryColor: Color = CarAdbTheme.colors.brand,
    accentColor: Color = CarAdbTheme.colors.accent,
) {
    Canvas(modifier = modifier.size(size)) {
        val k = this.size.minDimension / 512f
        val cx = 236f * k
        val cy = 256f * k
        val r = 150f * k
        drawArc(
            color = primaryColor,
            startAngle = 38f,
            sweepAngle = 284f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 62f * k, cap = StrokeCap.Round),
        )
        drawLine(
            color = accentColor,
            start = Offset(cx, cy),
            end = Offset(404f * k, cy),
            strokeWidth = 32f * k,
            cap = StrokeCap.Round,
        )
        drawCircle(color = primaryColor, radius = 42f * k, center = Offset(cx, cy))
        drawCircle(color = accentColor, radius = 38f * k, center = Offset(410f * k, cy))
    }
}

@Composable
fun CarAdbRiskBadge(
    level: CommandRisk,
    modifier: Modifier = Modifier,
    labelOverride: String? = null,
) {
    val colors = CarAdbTheme.colors
    val (fg, bg, defaultLabel) = when (level) {
        CommandRisk.R0 -> Triple(colors.info, colors.infoContainer, "R0 · 只读")
        CommandRisk.R1 -> Triple(colors.success, colors.successContainer, "R1 · 低风险")
        CommandRisk.R2 -> Triple(colors.warning, colors.warningContainer, "R2 · 系统写入")
        CommandRisk.R3 -> Triple(colors.danger, colors.dangerContainer, "R3 · 高危")
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppDimens.PillRadius))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = labelOverride ?: defaultLabel,
            color = fg,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun CarAdbStatusBadge(
    state: CommandExecutionVisualState,
    modifier: Modifier = Modifier,
    labelOverride: String? = null,
) {
    val colors = CarAdbTheme.colors
    val (fg, bg, defaultLabel) = when (state) {
        CommandExecutionVisualState.SUCCESS -> Triple(colors.success, colors.successContainer, "执行成功")
        CommandExecutionVisualState.RUNNING -> Triple(colors.info, colors.infoContainer, "运行中")
        CommandExecutionVisualState.DENIED -> Triple(colors.danger, colors.dangerContainer, "权限不足")
        CommandExecutionVisualState.TIMEOUT -> Triple(colors.warning, colors.warningContainer, "执行超时")
        CommandExecutionVisualState.PENDING -> Triple(colors.warning, colors.warningContainer, "待确认")
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppDimens.PillRadius))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = labelOverride ?: defaultLabel,
            color = fg,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun CarAdbCommandBlock(
    command: String,
    riskLevel: CommandRisk,
    executionState: CommandExecutionVisualState,
    modifier: Modifier = Modifier,
    durationMs: Long? = null,
    outputLines: List<String> = emptyList(),
    isErrorOutput: Boolean = false,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.ControlRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.code)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$",
                color = colors.accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            Text(
                text = command,
                color = colors.codeText,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarAdbRiskBadge(level = riskLevel)
                CarAdbStatusBadge(state = executionState)
            }
            if (durationMs != null) {
                Text(
                    text = "$durationMs ms",
                    color = colors.text3,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }
        }
        if (outputLines.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E2E44))
                    .padding(top = 1.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                outputLines.forEach { line ->
                    Text(
                        text = line,
                        color = if (isErrorOutput) colors.danger else colors.text2,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
