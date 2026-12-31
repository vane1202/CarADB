package com.sky22333.skyadb.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back

/**
 * Opaque dark status-bar spacer pinned above scrollable dark-hero screens.
 * Guarantees light status bar icons stay readable at every scroll offset and prevents
 * scrolled cards or text from entering the status bar / display cutout region.
 */
@Composable
fun HalcyonStatusBarSpacer(
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.heroTop)
            .windowInsetsPadding(WindowInsets.statusBars),
    )
}

@Composable
fun HalcyonCurvedHeroBackdrop(
    modifier: Modifier = Modifier,
    height: Dp = 216.dp,
) {
    val colors = CarAdbTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(
                RoundedCornerShape(
                    bottomStart = AppDimens.HeroBottomRadius,
                    bottomEnd = AppDimens.HeroBottomRadius,
                ),
            )
            .background(Brush.verticalGradient(listOf(colors.heroTop, colors.heroBottom)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.10f),
                        radius = size.width * 0.78f,
                    ),
                )
            },
    )
}

/**
 * Compact pinned dark top bar for list, detail, and tool screens.
 * Owns status bar insets once at the top of the screen so scrollable content stays below safe area.
 */
@Composable
fun HalcyonCompactTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBackClick: (() -> Unit)? = null,
    backTestTag: String? = null,
    leading: (@Composable () -> Unit)? = null,
    status: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = CarAdbTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(colors.heroTop, colors.heroBottom)))
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (onBackClick != null) {
            HalcyonHeroIconButton(
                onClick = onBackClick,
                modifier = if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier,
            ) {
                Icon(
                    imageVector = MiuixIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.onHero,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else if (leading != null) {
            Box(modifier = Modifier.padding(start = 6.dp)) {
                leading()
            }
        } else {
            Spacer(modifier = Modifier.size(4.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    color = colors.onHero,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (status != null) {
                    status()
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.onHeroSecondary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (actions != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = actions,
            )
        }
    }
}

/**
 * Icon button on dark hero / top bars.
 * Visual badge stays compact (36 dp) while the touch target is strictly >= 48 × 48 dp.
 */
@Composable
fun HalcyonHeroIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(shape)
                .background(Color.White.copy(alpha = if (enabled) 0.10f else 0.04f))
                .border(1.dp, Color.White.copy(alpha = if (enabled) 0.16f else 0.08f), shape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
fun HalcyonHeroFrostedPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PillRadius)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.05f))
                .border(1.dp, Color.White.copy(alpha = if (enabled) 0.20f else 0.10f), shape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = colors.onHero.copy(alpha = if (enabled) 1f else 0.5f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HalcyonStatusPill(
    text: String,
    foregroundColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(AppDimens.PillRadius)
    Row(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, foregroundColor.copy(alpha = 0.30f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(foregroundColor),
        )
        Text(
            text = text,
            color = foregroundColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun HalcyonRecessedPanel(
    title: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PanelRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceSunk)
            .border(BorderStroke(1.dp, colors.border), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            val panelMaxWidth = maxWidth
            val fontScale = LocalDensity.current.fontScale
            val stackHeader = !meta.isNullOrBlank() && (panelMaxWidth < 340.dp || (fontScale > 1.15f && panelMaxWidth < 400.dp))
            if (stackHeader) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        color = colors.text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = meta,
                        color = colors.text3,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = title,
                        color = colors.text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!meta.isNullOrBlank()) {
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = meta,
                            color = colors.text3,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = panelMaxWidth * 0.45f),
                        )
                    }
                }
            }
        }
        content()
    }
}

/**
 * Pill action button with visual compact height and >= 48 dp touch target.
 */
@Composable
fun HalcyonPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PillRadius)
    val bg = when {
        !enabled && primary -> colors.brand.copy(alpha = 0.35f)
        !enabled -> colors.surface2
        primary -> colors.brand
        danger -> colors.dangerContainer
        else -> colors.surface
    }
    val fg = when {
        !enabled && primary -> colors.onBrand.copy(alpha = 0.7f)
        !enabled -> colors.text3
        primary -> colors.onBrand
        danger -> colors.danger
        else -> colors.text
    }
    val borderColor = when {
        primary -> Color.Transparent
        danger -> colors.danger.copy(alpha = 0.35f)
        else -> colors.border
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(bg)
            .then(
                if (!primary) Modifier.border(BorderStroke(1.dp, borderColor), shape) else Modifier,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Shared conic/arc metric ring used by DeviceScreen and PerformanceScreen.
 * Metric meaning, units, and fraction are supplied by the caller.
 */
@Composable
fun HalcyonMetricRing(
    title: String,
    primaryText: String,
    secondaryText: String,
    fraction: Float?,
    modifier: Modifier = Modifier,
    dashedTrack: Boolean = false,
    accentPrimaryText: Boolean = false,
    ringSize: Dp = 50.dp,
) {
    val colors = CarAdbTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(ringSize)) {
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
                    pathEffect = if (dashedTrack) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null,
                ),
            )
            if (fraction != null && fraction > 0f) {
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction.coerceIn(0f, 1f),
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
                color = if (accentPrimaryText) colors.accentText else colors.text2,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (accentPrimaryText) FontWeight.Bold else FontWeight.Medium,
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

/**
 * Filter chip with non-color selected indicator and >= 48 dp touch target height.
 */
@Composable
fun HalcyonFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PillRadius)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(if (selected) colors.accentContainer else colors.surface2)
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) colors.accent else colors.border,
                    shape = shape,
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) {
                Text(
                    text = "✓",
                    color = colors.accentText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = label,
                color = if (selected) colors.accentText else colors.text2,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HalcyonEditorialTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.CardRadius)
    Column(
        modifier = modifier
            .heightIn(min = 100.dp)
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(13.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (accent) colors.accentContainer else colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) colors.accentText else colors.text,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = colors.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = colors.text2,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "↗",
                color = colors.text3,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
